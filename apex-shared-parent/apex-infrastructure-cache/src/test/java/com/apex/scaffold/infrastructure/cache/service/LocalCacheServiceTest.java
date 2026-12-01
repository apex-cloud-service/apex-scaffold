package com.apex.scaffold.infrastructure.cache.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.caffeine.CaffeineCacheManager;

/**
 * 使用真实 Caffeine 验证本地缓存生命周期。
 *
 * @author Apex Team
 * @since 1.3.0
 */
class LocalCacheServiceTest {

    @Test
    void readsIgnoreExpiredEntryAndBatchReplacementUsesDefaultLifetime() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        LocalCacheService service = new LocalCacheService(fixedProvider(manager), new ObjectMapper());

        assertThat(service.set("key", "expired", Duration.ofSeconds(-1)).block())
                .isTrue();
        assertThat(service.set("other", "fresh", null).block()).isTrue();
        assertThat(service.get("key", String.class).block()).isNull();
        assertThat(service.getBatch(List.of("key", "other"), String.class).block())
                .containsExactly("fresh");

        assertThat(service.set("replace", "expired", Duration.ofSeconds(-1)).block())
                .isTrue();
        assertThat(service.setBatch(Map.of("replace", "replacement")).block()).isTrue();
        assertThat(service.get("replace", String.class).block()).isEqualTo("replacement");
    }

    @Test
    void singleWriteReplacesExpiryAndDeleteAndClearRemoveEntries() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setAsyncCacheMode(true);
        LocalCacheService service = new LocalCacheService(fixedProvider(manager), new ObjectMapper());

        assertThat(service.set("key", 1, Duration.ofSeconds(-1)).block()).isTrue();
        assertThat(service.set("key", 2, Duration.ofMinutes(1)).block()).isTrue();
        assertThat(service.get("key", Integer.class).block()).isEqualTo(2);
        assertThat(service.delete("key").block()).isEqualTo(1L);
        assertThat(service.get("key", Integer.class).block()).isNull();
        assertThat(service.set("other", 3, Duration.ofMinutes(1)).block()).isTrue();
        service.clear().block();
        assertThat(service.get("other", Integer.class).block()).isNull();
    }

    @Test
    void customTtlEntriesCountTowardNativeCacheCapacity() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setCaffeine(Caffeine.newBuilder().maximumSize(1).executor(Runnable::run));
        LocalCacheService service = new LocalCacheService(fixedProvider(manager), new ObjectMapper());

        assertThat(service.set("first", "value", Duration.ofMinutes(1)).block()).isTrue();
        assertThat(service.set("second", "value", Duration.ofMinutes(1)).block())
                .isTrue();
        CaffeineCache cache = (CaffeineCache) manager.getCache("localCache");
        assertThat(cache).isNotNull();
        cache.getNativeCache().cleanUp();
        assertThat(cache.getNativeCache().estimatedSize()).isEqualTo(1);
        assertThat(service.getBatch(List.of("first", "second"), String.class).block())
                .containsExactly("value");
    }

    /**
     * 测试辅助：把固定 Caffeine 管理器包装为 ObjectProvider。
     *
     * <p>生产代码使用构造器注入 {@code ObjectProvider<CaffeineCacheManager>}，
     * 以便缓存能力关闭时仍可装配（BE-074）；测试直接持有可用实例，
     * 故在此包装，避免生产代码为测试额外保留兼容构造器。
     *
     * @param manager 固定返回的管理器
     * @return 始终返回该实例的 provider
     */
    private static org.springframework.beans.factory.ObjectProvider<CaffeineCacheManager> fixedProvider(
            CaffeineCacheManager manager) {
        return new org.springframework.beans.factory.ObjectProvider<>() {
            @Override
            public CaffeineCacheManager getObject() {
                return manager;
            }

            @Override
            public CaffeineCacheManager getObject(Object... args) {
                return manager;
            }

            @Override
            public CaffeineCacheManager getIfAvailable() {
                return manager;
            }

            @Override
            public CaffeineCacheManager getIfUnique() {
                return manager;
            }
        };
    }
}
