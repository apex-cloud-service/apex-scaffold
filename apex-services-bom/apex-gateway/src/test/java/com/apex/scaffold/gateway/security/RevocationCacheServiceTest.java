package com.apex.scaffold.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link RevocationCacheService} 撤销缓存单元测试（统一认证收口 A3）。
 *
 * <p>覆盖 {@code Result} 封装解析、增量入缓存与游标单调推进、空批与非法响应容错、禁用态。
 *
 * @author Apex Team
 * @version 1.3.1
 * @since 1.3.1
 */
@DisplayName("RevocationCacheService 网关撤销缓存测试")
class RevocationCacheServiceTest {

    private RevocationProperties enabledProperties() {
        RevocationProperties properties = new RevocationProperties();
        properties.setEnabled(true);
        properties.setUrl("http://auth.internal/internal/v1/tokens/revocations");
        return properties;
    }

    @Test
    @DisplayName("撤销增量入缓存并按 jti 命中，游标单调推进")
    void recordsRevocationsAndAdvancesCursor() {
        RevocationCacheService service = new RevocationCacheService(enabledProperties());
        service.consume("""
                {"code":0,"data":{"revocations":[
                  {"jti":"jti-a","revokedAt":1000},
                  {"jti":"jti-b","revokedAt":2000}],
                  "cursor":2000}}""");

        assertThat(service.isRevoked("jti-a")).isTrue();
        assertThat(service.isRevoked("jti-b")).isTrue();
        assertThat(service.isRevoked("jti-c")).isFalse();
        assertThat(service.isRevoked(null)).isFalse();
        assertThat(service.size()).isEqualTo(2);

        // 后批游标更小/相同时不回退
        service.consume("{\"code\":0,\"data\":{\"revocations\":[],\"cursor\":1500}}");
        assertThat(service.isRevoked("jti-a")).isTrue();
    }

    @Test
    @DisplayName("空批与非法响应容错，不破坏既有缓存")
    void toleratesEmptyAndMalformedResponses() {
        RevocationCacheService service = new RevocationCacheService(enabledProperties());
        service.consume(
                "{\"code\":0,\"data\":{\"revocations\":[{\"jti\":\"jti-a\",\"revokedAt\":1000}],\"cursor\":1000}}");
        service.consume("{\"code\":0,\"data\":{\"revocations\":[]}}");
        service.consume("not-json");
        service.consume("{\"code\":0}");
        assertThat(service.isRevoked("jti-a")).isTrue();
        assertThat(service.size()).isEqualTo(1);
    }

    @Test
    @DisplayName("未启用时 isRevoked 语义仍可用但不拉取")
    void disabledState() {
        RevocationCacheService service = new RevocationCacheService(new RevocationProperties());
        assertThat(service.enabled()).isFalse();
        service.consume("{\"code\":0,\"data\":{\"revocations\":[{\"jti\":\"jti-x\",\"revokedAt\":1}],\"cursor\":1}}");
        // consume 为纯缓存操作，禁用态仅影响拉取调度
        assertThat(service.isRevoked("jti-x")).isTrue();
    }

    @Test
    @DisplayName("撤销记录保留期默认覆盖访问令牌生命周期，而非仅 2 个拉取间隔")
    void defaultRetentionCoversAccessTokenLifetime() {
        RevocationProperties properties = enabledProperties();
        RevocationCacheService service = new RevocationCacheService(properties);
        service.consume(
                "{\"code\":0,\"data\":{\"revocations\":[{\"jti\":\"jti-long\",\"revokedAt\":1000}],\"cursor\":1000}}");

        assertThat(properties.getRetentionSeconds()).isEqualTo(7200);
        assertThat(service.retentionMillisForTest()).isEqualTo(7200_000L);
        assertThat(service.isRevoked("jti-long")).isTrue();
    }

    @Test
    @DisplayName("保留期不短于 2 个拉取间隔，配置过小时被抬升")
    void retentionNeverBelowPullWindow() {
        RevocationProperties properties = enabledProperties();
        properties.setPullIntervalSeconds(600);
        properties.setRetentionSeconds(1);

        RevocationCacheService service = new RevocationCacheService(properties);

        assertThat(service.retentionMillisForTest()).isEqualTo(1_200_000L);
    }

    @Test
    @DisplayName("复合游标按 (撤销时间, 主键) 推进：同秒批次不倒退、不跳批")
    void advancesCompositeCursorWithinTheSameSecond() {
        RevocationCacheService service = new RevocationCacheService(enabledProperties());

        service.consume("""
                {"code":0,"data":{"revocations":[
                  {"id":101,"jti":"jti-1","revokedAt":5000},
                  {"id":102,"jti":"jti-2","revokedAt":5000},
                  {"id":103,"jti":"jti-3","revokedAt":5000}],
                  "cursor":5000,"cursorId":103}}""");
        assertThat(service.cursorForTest()).isEqualTo(new RevocationCacheService.CursorSnapshot(5000, 103));

        // 第二批仍是同一秒：时间不变，主键继续推进。
        service.consume("""
                {"code":0,"data":{"revocations":[
                  {"id":104,"jti":"jti-4","revokedAt":5000},
                  {"id":105,"jti":"jti-5","revokedAt":5000}],
                  "cursor":5000,"cursorId":105}}""");
        assertThat(service.cursorForTest()).isEqualTo(new RevocationCacheService.CursorSnapshot(5000, 105));
        assertThat(service.isRevoked("jti-5")).isTrue();

        // 时间前进时主键重置；时间落后的响应不回退游标。
        service.consume("{\"code\":0,\"data\":{\"revocations\":[{\"id\":200,\"jti\":\"jti-6\",\"revokedAt\":6000}],"
                + "\"cursor\":6000,\"cursorId\":200}}");
        assertThat(service.cursorForTest()).isEqualTo(new RevocationCacheService.CursorSnapshot(6000, 200));
        service.consume("{\"code\":0,\"data\":{\"revocations\":[],\"cursor\":5500,\"cursorId\":999}}");
        assertThat(service.cursorForTest()).isEqualTo(new RevocationCacheService.CursorSnapshot(6000, 200));
    }

    @Test
    @DisplayName("旧认证中心响应没有 cursorId 时按 0 处理，退化为时间游标")
    void toleratesLegacyFeedWithoutCursorId() {
        RevocationCacheService service = new RevocationCacheService(enabledProperties());

        service.consume("{\"code\":0,\"data\":{\"revocations\":[{\"jti\":\"jti-legacy\",\"revokedAt\":3000}],"
                + "\"cursor\":3000}}");

        assertThat(service.isRevoked("jti-legacy")).isTrue();
        assertThat(service.cursorForTest()).isEqualTo(new RevocationCacheService.CursorSnapshot(3000, 0));
    }

    @Test
    @DisplayName("拉取 URI 同时携带 since 与 sinceId，游标推进后两者同步变化")
    void pullUriCarriesCompositeCursor() {
        RevocationProperties properties = enabledProperties();
        RevocationCacheService service = new RevocationCacheService(properties);

        // 首批（启动后游标为回看起点）：sinceId 从 0 开始。
        assertThat(service.buildPullUri())
                .startsWith(properties.getUrl() + "?since=")
                .contains("&sinceId=0&limit=500");

        service.consume("""
                {"code":0,"data":{"revocations":[
                  {"id":101,"jti":"jti-1","revokedAt":5000},
                  {"id":102,"jti":"jti-2","revokedAt":5000}],
                  "cursor":5000,"cursorId":102}}""");

        // 同一秒的第二批：时间不变，sinceId 推进到 102。
        assertThat(service.buildPullUri()).isEqualTo(properties.getUrl() + "?since=5000&sinceId=102&limit=500");

        service.consume("{\"code\":0,\"data\":{\"revocations\":[{\"id\":200,\"jti\":\"jti-3\",\"revokedAt\":6000}],"
                + "\"cursor\":6000,\"cursorId\":200}}");
        assertThat(service.buildPullUri()).isEqualTo(properties.getUrl() + "?since=6000&sinceId=200&limit=500");
    }

    @Test
    @DisplayName("已含查询串的地址用 & 连接游标参数")
    void pullUriUsesAmpersandWhenUrlHasQuery() {
        RevocationProperties properties = enabledProperties();
        properties.setUrl("http://auth.internal/internal/v1/tokens/revocations?tenant=default");
        RevocationCacheService service = new RevocationCacheService(properties);

        assertThat(service.buildPullUri())
                .startsWith(properties.getUrl() + "&since=")
                .contains("&sinceId=0&limit=500");
    }
}
