package com.apex.scaffold.infrastructure.cache.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.domain.service.CacheConsistencyPort;
import com.apex.scaffold.domain.service.CacheService;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * {@code apex.features.cache=false} 档位的降级装配回归。
 *
 * <p>基础档不提供多级业务缓存，但多个服务以构造器强依赖 {@link CacheService} 与
 * {@link CacheConsistencyPort}。本测试锁定两点：关闭缓存开关后仍必须有可用 Bean
 * （否则应用启动失败），且降级语义为「永不命中 / 写入视为成功 / 删除返回 0」。</p>
 *
 * <p>使用 {@link ApplicationContextRunner} 只装配两个条件 Bean，不启动完整上下文，
 * 避免依赖 Redis 等外部设施。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@DisplayName("缓存降级装配（features.cache=false）")
class CacheDisabledFallbackTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of())
            .withBean(NoOpCacheServiceImpl.class)
            .withBean(NoOpCacheConsistencyService.class);

    @Test
    @DisplayName("关闭缓存时提供 no-op 实现且语义为不命中")
    void providesNoOpBeansWhenCacheDisabled() {
        runner.withPropertyValues("apex.features.cache=false").run(context -> {
            assertThat(context).hasSingleBean(CacheService.class);
            assertThat(context).hasSingleBean(CacheConsistencyPort.class);

            CacheService cache = context.getBean(CacheService.class);
            CacheConsistencyPort consistency = context.getBean(CacheConsistencyPort.class);
            assertThat(cache).isInstanceOf(NoOpCacheServiceImpl.class);
            assertThat(consistency).isInstanceOf(NoOpCacheConsistencyService.class);

            assertThat(cache.get("k", String.class).block(Duration.ofSeconds(2)))
                    .isNull();
            assertThat(cache.set("k", "v", Duration.ofMinutes(1)).block(Duration.ofSeconds(2)))
                    .isTrue();
            assertThat(cache.delete("k").block(Duration.ofSeconds(2))).isZero();
            assertThat(cache.getBatch(List.of("k"), String.class).block(Duration.ofSeconds(2)))
                    .isEmpty();
            assertThat(cache.setBatch(Map.of("k", "v"), Duration.ofMinutes(1)).block(Duration.ofSeconds(2)))
                    .isTrue();
            assertThat(consistency.evict("name", "k").block(Duration.ofSeconds(2)))
                    .isTrue();
        });
    }

    @Test
    @DisplayName("no-op 实现带 cache=false 条件，真实实现带 cache=true 条件，二者互斥")
    void fallbackIsGuardedByTheSameSwitch() {
        var noOpCache = NoOpCacheServiceImpl.class.getAnnotation(ConditionalOnProperty.class);
        var noOpConsistency = NoOpCacheConsistencyService.class.getAnnotation(ConditionalOnProperty.class);
        var realCache = CacheServiceImpl.class.getAnnotation(ConditionalOnProperty.class);

        assertThat(noOpCache).isNotNull();
        assertThat(noOpCache.havingValue()).isEqualTo("false");
        assertThat(noOpCache.matchIfMissing()).isFalse();
        assertThat(noOpConsistency).isNotNull();
        assertThat(noOpConsistency.havingValue()).isEqualTo("false");
        assertThat(realCache).isNotNull();
        assertThat(realCache.havingValue()).isEqualTo("true");
        assertThat(realCache.matchIfMissing()).isTrue();
    }
}
