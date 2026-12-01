package com.apex.scaffold.infrastructure.cache.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.domain.gateway.AuthorizationCache;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * 授权缓存降级装配回归（{@code apex.features.cache=false}）。
 *
 * <p>{@code UnifiedAuthorizationService} 以构造器强依赖 {@link AuthorizationCache}，
 * 真实实现 {@link AuthorizationCacheAdapter} 依赖 {@code MultiLevelCacheService}
 * （关闭缓存时不装配）。本测试锁定：关闭缓存后仍必须有可用 Bean，且语义为「不命中」。</p>
 *
 * @author Apex Team
 * @since 1.3.2
 */
@DisplayName("授权缓存降级装配（features.cache=false）")
class NoOpAuthorizationCacheTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of())
            .withBean(NoOpAuthorizationCache.class);

    @Test
    @DisplayName("关闭缓存时授权缓存读空、写成功")
    void noOpAuthorizationCacheNeverHits() {
        runner.withPropertyValues("apex.features.cache=false").run(context -> {
            AuthorizationCache cache = context.getBean(AuthorizationCache.class);
            assertThat(cache).isInstanceOf(NoOpAuthorizationCache.class);
            assertThat(cache.get("k", String.class).block(Duration.ofSeconds(2)))
                    .isNull();
            assertThat(cache.set("k", "v", Duration.ofMinutes(5)).block(Duration.ofSeconds(2)))
                    .isTrue();
        });
    }

    @Test
    @DisplayName("真实适配器与降级实现的条件互斥")
    void guardConditionsAreMutuallyExclusive() {
        // 真实适配器（依赖 MultiLevelCacheService）与降级实现条件互斥
        var adapter = AuthorizationCacheAdapter.class.getAnnotation(ConditionalOnProperty.class);
        var noOp = NoOpAuthorizationCache.class.getAnnotation(ConditionalOnProperty.class);

        assertThat(adapter).isNotNull();
        assertThat(adapter.havingValue()).isEqualTo("true");
        assertThat(adapter.matchIfMissing()).isTrue();

        assertThat(noOp).isNotNull();
        assertThat(noOp.havingValue()).isEqualTo("false");
        assertThat(noOp.matchIfMissing()).isFalse();
    }
}
