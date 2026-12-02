package com.apex.scaffold.infrastructure.cache.service;

import com.apex.scaffold.domain.service.CacheService;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 缓存服务的降级实现（{@code apex.features.cache=false} 档位）。
 *
 * <p>基础档不提供多级业务缓存，但 {@code UserMessageListener} 等组件以构造器强依赖
 * {@link CacheService}；只关闭真实实现会让应用因缺少 Bean 启动失败。此处提供
 * 「永不命中」的空实现：读恒为空、写恒成功、批量为空列表，语义等同无缓存，
 * 调用方按既有空值分支继续查库，不改变业务正确性。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Service
@ConditionalOnProperty(prefix = "apex.features", name = "cache", havingValue = "false", matchIfMissing = false)
public class NoOpCacheServiceImpl implements CacheService {

    /**
     * 读缓存：无缓存时恒为空。
     *
     * @param key   缓存键（忽略）
     * @param clazz 目标类型
     * @param <T>   值类型
     * @return 空 Mono
     */
    @Override
    public <T> Mono<T> get(String key, Class<T> clazz) {
        return Mono.empty();
    }

    /**
     * 写缓存：无缓存时视为成功（不落库）。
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

    /**
     * 删除缓存：无缓存时恒为 0 条。
     *
     * @param keys 缓存键（忽略）
     * @return 恒为 {@code 0} 的 Mono
     */
    @Override
    public Mono<Long> delete(String... keys) {
        return Mono.just(0L);
    }

    /**
     * 批量读缓存：无缓存时恒为空列表。
     *
     * @param keys  缓存键（忽略）
     * @param clazz 目标类型
     * @param <T>   值类型
     * @return 空列表的 Mono
     */
    @Override
    public <T> Mono<List<T>> getBatch(List<String> keys, Class<T> clazz) {
        return Mono.just(List.of());
    }

    /**
     * 批量写缓存：无缓存时视为成功（不落库）。
     *
     * @param keyValueMap 键值对（忽略）
     * @param ttl         过期时间（忽略）
     * @param <T>         值类型
     * @return 恒为 {@code true} 的 Mono
     */
    @Override
    public <T> Mono<Boolean> setBatch(Map<String, T> keyValueMap, Duration ttl) {
        return Mono.just(Boolean.TRUE);
    }
}
