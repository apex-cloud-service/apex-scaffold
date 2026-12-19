package com.apex.scaffold.application.service;

import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.domain.model.entity.SystemMessageEntity;
import com.apex.scaffold.domain.repository.SystemMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 站内信应用服务。
 *
 * <p>编排当前用户站内信收件箱查询、未读数统计与已读标记用例，协议层仅负责解析请求与包装响应。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see SystemMessageRepository
 */
@Service
@RequiredArgsConstructor
public class SystemMessageApplicationService {

    /** 站内信领域仓储。 */
    private final SystemMessageRepository systemMessageRepository;

    /**
     * 分页查询指定用户的站内信收件箱。
     *
     * @param userId 当前登录用户主键
     * @param page 页码（从 1 开始）
     * @param size 每页大小
     * @param unreadOnly 是否仅返回未读消息
     * @return 分页结果
     */
    public Mono<PageResponse<SystemMessageEntity>> pageByUser(Long userId, int page, int size, boolean unreadOnly) {
        return systemMessageRepository.pageByUser(userId, page, size, unreadOnly);
    }

    /**
     * 统计指定用户的未读站内信数量。
     *
     * @param userId 当前登录用户主键
     * @return 未读数量
     */
    public Mono<Long> countUnread(Long userId) {
        return systemMessageRepository.countUnread(userId);
    }

    /**
     * 将指定用户的单条站内信标记为已读。
     *
     * @param userId 当前登录用户主键
     * @param messageId 消息主键
     * @return 本次是否由未读转为已读
     */
    public Mono<Boolean> markRead(Long userId, Long messageId) {
        return systemMessageRepository.markRead(userId, messageId);
    }

    /**
     * 将指定用户的全部未读站内信标记为已读。
     *
     * @param userId 当前登录用户主键
     * @return 本次实际标记数量
     */
    public Mono<Long> markAllRead(Long userId) {
        return systemMessageRepository.markAllRead(userId);
    }
}
