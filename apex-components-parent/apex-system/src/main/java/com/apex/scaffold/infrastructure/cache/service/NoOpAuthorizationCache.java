package com.apex.scaffold.infrastructure.cache.service;

import com.apex.scaffold.domain.gateway.AuthorizationCache;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * 授权缓存的降级实现（{@code apex.features.cache=false} 档位）。
 *
 * <p>真实实现 {@link AuthorizationCacheAdapter} 依赖 {@code MultiLevelCacheService}，
 * 而该服务在关闭缓存时不装配；但 {@code UnifiedAuthorizationService} 以构造器强依赖
 * {@link AuthorizationCache}，缺 Bean 会导致基础档启动失败。
 *
 * <p>本实现语义等同「无缓存」：读恒为空（授权查询回落到实时查询），写视为成功，
 * 只影响性能，不改变授权判定结果。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Component
@ConditionalOnProperty(prefix = "apex.features", name = "cache", havingValue = "false", matchIfMissing = false)
public class NoOpAuthorizationCache implements AuthorizationCache {

    /**
     * 读授权缓存：无缓存时恒为空，调用方回落实时查询。
     *
     * @param key  缓存键（忽略）
     * @param type 目标类型
     * @param <T>  值类型
     * @return 空 Mono
     */
    @Override
    public <T> Mono<T> get(String key, Class<T> type) {
        return Mono.empty();
    }

    /**
     * 写授权缓存：无缓存时视为成功（不落库）。
     *
     * @param key   缓存键（忽略）
     * @param value 缓存值（忽略）
     * @param ttl   过期时间（忽略）
     * @param <T>   值类型
     * @return 恒为 {@code true} 的 Mono
     */
    @Override
    public <T> Mono<Boolean> set(String key, T value, Duration ttl) {
        return Mono.just(Boolean.TRUE);
    }
}
