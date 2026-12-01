package com.apex.scaffold.infrastructure.cache.service;

import com.apex.scaffold.domain.service.CacheConsistencyPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 缓存一致性端口的降级实现（{@code apex.features.cache=false} 档位）。
 *
 * <p>基础档不提供多级业务缓存，但 {@code UserService}、{@code ProfileService} 等服务
 * 仍以构造器强依赖 {@link CacheConsistencyPort}。若只按条件关闭真实实现而不提供替身，
 * 应用会因缺少 Bean 启动失败。此处提供空实现：驱逐请求视为已处理（无缓存可失效），
 * 与「没有缓存」的语义一致，不改变业务返回值。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "apex.features", name = "cache", havingValue = "false", matchIfMissing = false)
public class NoOpCacheConsistencyService implements CacheConsistencyPort {

    /**
     * 空驱逐：无缓存时直接返回成功。
     *
     * @param cacheName 缓存名称（忽略）
     * @param key       缓存键（忽略）
     * @return 恒为 {@code true} 的 Mono
     */
    @Override
    public Mono<Boolean> evict(String cacheName, String key) {
        return Mono.just(Boolean.TRUE);
    }
}
