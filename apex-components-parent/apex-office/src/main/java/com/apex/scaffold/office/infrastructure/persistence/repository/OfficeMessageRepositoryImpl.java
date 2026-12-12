package com.apex.scaffold.office.infrastructure.persistence.repository;

import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.office.context.TrustedTenant;
import com.apex.scaffold.office.domain.message.OfficeMessage;
import com.apex.scaffold.office.domain.message.OfficeMessageRepository;
import com.apex.scaffold.office.infrastructure.persistence.converter.OfficeMessageConverter;
import com.apex.scaffold.office.infrastructure.persistence.mapper.OfficeMessageMapper;
import com.apex.scaffold.office.infrastructure.persistence.po.OfficeMessagePO;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import java.time.LocalDateTime;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/**
 * 办公平台消息仓储实现
 *
 * <p>使用MyBatis-Plus实现消息的持久化操作，所有阻塞I/O操作通过专用调度器隔离。
 * 办公库没有租户 SQL 插件，所有访问都显式使用 Reactor Context 中的可信租户编码限定
 * {@code tenant_code}；历史数值列 {@code tenant_id} 仅为兼容读取，不参与查询与隔离。
 * 实体的租户编码必须与当前可信租户一致，否则拒绝且不写入。
 *
 * @author Apex Team
 * @since 1.3.0
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class OfficeMessageRepositoryImpl implements OfficeMessageRepository {

    private final OfficeMessageMapper mapper;
    private final OfficeMessageConverter converter;
    private final BlockingIoSchedulers blockingIoSchedulers;

    @Override
    public Mono<OfficeMessage> save(OfficeMessage message) {
        return scoped(tenantCode -> {
                    requireOwned(tenantCode, message);
                    OfficeMessagePO po = converter.toPO(message);
                    // 新写入只带字符串租户编码；历史数值列保持为空。
                    po.setTenantCode(tenantCode);
                    po.setTenantId(null);
                    mapper.insert(po);
                    // 插入后回读库生成的版本号：updateStatus 以 version 做 CAS，
                    // 不回填会让首次状态更新恒不命中（历史缺陷，见 BE-108）。
                    if (po.getVersion() == null) {
                        OfficeMessagePO stored = mapper.selectById(po.getId());
                        if (stored != null) {
                            po.setVersion(stored.getVersion());
                            po.setCreatedAt(stored.getCreatedAt());
                            po.setUpdatedAt(stored.getUpdatedAt());
                        }
                    }
                    return converter.toEntity(po);
                })
                .doOnSuccess(saved -> log.debug("消息已保存，ID：{}", saved.getId()));
    }

    @Override
    public Mono<OfficeMessage> findById(Long id) {
        return scoped(tenantCode -> {
                    QueryWrapper<OfficeMessagePO> wrapper = new QueryWrapper<>();
                    wrapper.eq("tenant_code", tenantCode).eq("id", id).last("LIMIT 1");
                    OfficeMessagePO po = mapper.selectOne(wrapper);
                    return po != null ? converter.toEntity(po) : null;
                })
                .doOnSuccess(found -> {
                    if (found != null) {
                        log.debug("查询消息成功，ID：{}", id);
                    }
                });
    }

    @Override
    public Mono<OfficeMessage> findByPlatformMessageId(String platformMessageId) {
        return scoped(tenantCode -> {
                    QueryWrapper<OfficeMessagePO> wrapper = new QueryWrapper<>();
                    wrapper.eq("tenant_code", tenantCode)
                            .eq("platform_message_id", platformMessageId)
                            .last("LIMIT 1");
                    OfficeMessagePO po = mapper.selectOne(wrapper);
                    return po != null ? converter.toEntity(po) : null;
                })
                .doOnSuccess(found -> {
                    if (found != null) {
                        log.debug("根据平台消息ID查询成功：{}", platformMessageId);
                    }
                });
    }

    @Override
    public Mono<OfficeMessage> updateStatus(OfficeMessage message) {
        return scoped(tenantCode -> {
                    requireOwned(tenantCode, message);
                    OfficeMessagePO po = converter.toPO(message);
                    UpdateWrapper<OfficeMessagePO> update = new UpdateWrapper<>();
                    update.eq("tenant_code", tenantCode)
                            .eq("id", po.getId())
                            .eq("version", po.getVersion())
                            .set("send_status", po.getStatus())
                            .set("platform_message_id", po.getPlatformMessageId())
                            .set("failure_reason", po.getResultMessage())
                            .set("retry_count", po.getRetryCount())
                            .set("sent_at", po.getSentAt())
                            .set("updated_at", LocalDateTime.now())
                            .setSql("version = version + 1");
                    if (mapper.update(null, update) == 0) {
                        throw new IllegalStateException("消息状态更新冲突");
                    }
                    po.setVersion(po.getVersion() + 1);
                    return converter.toEntity(po);
                })
                .doOnSuccess(updated -> log.debug("消息状态已更新，ID：{}", updated.getId()));
    }

    private <T> Mono<T> scoped(Function<String, T> operation) {
        return TrustedTenant.requireCurrent()
                .flatMap(tenantCode ->
                        Mono.fromCallable(() -> operation.apply(tenantCode)).subscribeOn(blockingIoSchedulers.jdbc()));
    }

    private static void requireOwned(String tenantCode, OfficeMessage message) {
        if (message == null || !tenantCode.equals(message.getTenantCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
