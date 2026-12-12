package com.apex.scaffold.office.application;

import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.office.context.TrustedTenant;
import com.apex.scaffold.office.domain.OfficePlatform;
import com.apex.scaffold.office.domain.OfficeRepository;
import com.apex.scaffold.office.domain.message.*;
import com.apex.scaffold.office.domain.port.MessagePort;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 办公平台消息发送应用服务
 *
 * <p>提供消息发送的业务编排，协调领域层和基础设施层完成消息发送流程。
 * 支持飞书、钉钉、企业微信三大平台的消息发送。
 *
 * <p>主要职责：
 * <ul>
 *   <li>协调消息创建和验证</li>
 *   <li>根据平台路由到对应的客户端</li>
 *   <li>处理消息发送结果和状态更新</li>
 *   <li>提供消息发送的事务边界</li>
 * </ul>
 *
 * <p>本服务依赖 {@link MessagePort} 端口接口而非具体实现，
 * 符合依赖倒置原则和端口-适配器架构模式。
 *
 * @author Apex Team
 * @since 1.3.0
 */
@Slf4j
@Service
public class OfficeMessageService {

    private static final String STATUS_FAILED = "FAILED";
    private static final int MAX_RETRY_COUNT = 3;

    private final OfficeMessageRepository messageRepository;
    private final OfficeRepository officeRepository;
    private final Map<OfficePlatform, MessagePort> strategies;

    /**
     * 按端口声明的平台注册策略；未知平台和重复注册在装配阶段失败。
     *
     * @param messageRepository 站内信仓储
     * @param officeRepository 平台应用配置仓储，用于解析消息记录的应用主键
     * @param ports 站内信端口列表，按平台注册策略
     */
    public OfficeMessageService(
            OfficeMessageRepository messageRepository, OfficeRepository officeRepository, List<MessagePort> ports) {
        this.messageRepository = messageRepository;
        this.officeRepository = officeRepository;
        Map<OfficePlatform, MessagePort> registry = new EnumMap<>(OfficePlatform.class);
        for (MessagePort port : ports) {
            String type = port.getPlatformType();
            OfficePlatform platform;
            try {
                platform = OfficePlatform.valueOf(type.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException | NullPointerException error) {
                throw new IllegalArgumentException("不支持的平台：" + type, error);
            }
            if (registry.putIfAbsent(platform, port) != null) {
                throw new IllegalArgumentException("重复的平台策略：" + platform);
            }
        }
        this.strategies = Map.copyOf(registry);
    }

    /** 发送与撤回共享同一个平台选择入口。 */
    private MessagePort strategy(OfficePlatform platform) {
        MessagePort port = strategies.get(platform);
        if (port == null) {
            throw new IllegalArgumentException("不支持的平台：" + platform);
        }
        return port;
    }

    /**
     * 发送消息
     *
     * <p>完整的消息发送流程：
     * <ol>
     *   <li>验证消息有效性</li>
     *   <li>按可信上下文绑定租户并保存消息记录（PENDING 状态）</li>
     *   <li>根据平台调用对应客户端发送</li>
     *   <li>更新消息状态（SUCCESS/FAILED）</li>
     * </ol>
     *
     * @param platform 办公平台
     * @param target 消息目标
     * @param content 消息内容
     * @return 消息ID
     */
    public Mono<Long> sendMessage(OfficePlatform platform, MessageTarget target, MessageContent content) {
        log.info("开始发送消息，平台：{}，目标类型：{}", platform, target.getTargetType());

        OfficeMessage message = OfficeMessage.builder()
                .platform(platform)
                .messageType(content.getType())
                .target(target)
                .content(content)
                .sendStatus("PENDING")
                .retryCount(0)
                .createdAt(LocalDateTime.now())
                .build();

        // 验证消息
        if (!message.canSend()) {
            return Mono.error(new IllegalArgumentException("消息验证失败，请检查必填字段"));
        }

        // 记录归属取可信上下文：先绑定租户、解析本租户的平台应用主键再落库，
        // 仓储只接受归属一致的实体；表上 app_id 非空，解析不到时明确失败而不是写空。
        return TrustedTenant.requireCurrent()
                .flatMap(tenantCode -> officeRepository
                        .findApp(tenantCode, platform)
                        .switchIfEmpty(Mono.error(
                                new BusinessException(ResultCode.BUSINESS_ERROR, "当前租户未配置平台应用，无法发送消息: " + platform)))
                        .flatMap(app -> {
                            message.setTenantCode(tenantCode);
                            message.setAppId(app.getId());
                            return messageRepository.save(message);
                        }))
                .flatMap(savedMessage -> {
                    log.info("消息记录已保存，ID：{}", savedMessage.getId());

                    // 根据平台发送消息
                    return sendToPlatform(platform, target, content)
                            .flatMap(platformMessageId -> {
                                // 标记发送成功
                                savedMessage.markAsSent(platformMessageId);
                                return messageRepository.updateStatus(savedMessage);
                            })
                            .onErrorResume(error -> {
                                // 标记发送失败
                                log.error("消息发送失败，ID：{}，原因：{}", savedMessage.getId(), error.getMessage());
                                savedMessage.markAsFailed(error.getMessage());
                                return messageRepository.updateStatus(savedMessage);
                            })
                            .thenReturn(savedMessage.getId());
                });
    }

    /**
     * 根据平台路由到对应的客户端发送消息
     *
     * @param platform 办公平台
     * @param target 消息目标
     * @param content 消息内容
     * @return 平台消息ID
     */
    private Mono<String> sendToPlatform(OfficePlatform platform, MessageTarget target, MessageContent content) {
        return Mono.defer(() -> strategy(platform).sendMessage(target, content));
    }

    /**
     * 查询消息状态
     *
     * @param messageId 消息ID
     * @return 消息实体
     */
    public Mono<OfficeMessage> getMessageStatus(Long messageId) {
        log.info("查询消息状态，ID：{}", messageId);
        return messageRepository.findById(messageId);
    }

    /**
     * 重新发送失败的消息
     *
     * @param messageId 消息ID
     * @return 是否重新发送成功
     */
    public Mono<Boolean> resendMessage(Long messageId) {
        log.info("重新发送消息，ID：{}", messageId);

        return messageRepository.findById(messageId).flatMap(message -> {
            if (!STATUS_FAILED.equals(message.getSendStatus())) {
                return Mono.error(new IllegalStateException("只能重新发送失败的消息"));
            }
            if (message.getRetryCount() != null && message.getRetryCount() >= MAX_RETRY_COUNT) {
                return Mono.error(new IllegalStateException("消息重试次数已达上限"));
            }

            // 重置状态为 PENDING
            message.setSendStatus("PENDING");

            // 重新发送
            return sendToPlatform(message.getPlatform(), message.getTarget(), message.getContent())
                    .flatMap(platformMessageId -> {
                        message.markAsSent(platformMessageId);
                        return messageRepository.updateStatus(message).thenReturn(true);
                    })
                    .onErrorResume(error -> {
                        message.markAsFailed(error.getMessage());
                        return messageRepository.updateStatus(message).thenReturn(false);
                    });
        });
    }

    /**
     * 撤回消息
     *
     * <p>只能撤回发送成功且已获得平台消息ID的消息。撤回成功后消息状态更新为 RECALLED。
     *
     * @param messageId 消息ID
     * @return 是否撤回成功
     */
    public Mono<Boolean> recallMessage(Long messageId) {
        log.info("撤回消息，ID：{}", messageId);

        return messageRepository.findById(messageId).flatMap(message -> {
            if (!message.canRecall()) {
                return Mono.error(new IllegalStateException("消息状态不支持撤回"));
            }

            return recallOnPlatform(message.getPlatform(), message.getPlatformMessageId())
                    .flatMap(recalled -> {
                        message.markAsRecalled();
                        return messageRepository.updateStatus(message).thenReturn(recalled);
                    });
        });
    }

    /**
     * 根据平台路由到对应的客户端撤回消息
     *
     * @param platform 办公平台
     * @param platformMessageId 平台消息ID
     * @return 撤回是否成功
     */
    private Mono<Boolean> recallOnPlatform(OfficePlatform platform, String platformMessageId) {
        return Mono.defer(() -> strategy(platform).recallMessage(platformMessageId));
    }
}
