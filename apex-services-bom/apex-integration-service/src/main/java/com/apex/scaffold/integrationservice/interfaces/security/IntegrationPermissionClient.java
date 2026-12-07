package com.apex.scaffold.integrationservice.interfaces.security;

import com.apex.scaffold.common.result.Result;
import com.apex.scaffold.common.result.ResultCode;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * 使用服务配置的同租户 reader 凭据查询受保护授权端点，不转发客户端身份头或令牌。
 *
 * <p>仅信任与已认证用户的 userId、tenantId 完全匹配的成功快照，不根据角色名称推断权限。
 * 未确认共享身份命名空间、配置无效、远程失败或快照不完整时均拒绝访问，不缓存或降级放行。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Component
@Slf4j
public class IntegrationPermissionClient {

    private static final int MAX_SNAPSHOT_BYTES = 256 * 1024;

    private static final Duration MAX_TIMEOUT = Duration.ofSeconds(30);

    /** 出站诊断用：把已配置 token 的长度透传到 exchange 过滤器，便于区分「未带 token」与「token 被替换」。 */
    private static final String DIAG_TOKEN_LENGTH = "apex.authz.diag.tokenLength";

    /**
     * 出站诊断开关（系统属性 {@code -Dapex.authz.diag.egress=true}，或环境变量
     * {@code APEX_AUTHZ_DIAG_EGRESS=true}）。
     *
     * <p>默认<b>关闭</b>：该过滤器每次请求都会打一条 INFO，长期挂在生产链路上会污染日志。
     * 仅在排查「同一 token 手工请求正常、本类请求异常」这类问题时临时打开。</p>
     *
     * <p>注意：静态字段不受 Spring relaxed binding 影响，故此处显式回退读取环境变量，
     * 避免文档承诺与实现不符（R5 S2）。</p>
     */
    private static final boolean DIAG_EGRESS_ENABLED = Boolean.parseBoolean(System.getProperty(
            "apex.authz.diag.egress", System.getenv().getOrDefault("APEX_AUTHZ_DIAG_EGRESS", "false")));

    private final IntegrationPermissionProperties properties;

    private final WebClient client;

    /**
     * 使用 Boot 管理的客户端构建器及连接资源，限制授权快照的内存解码大小。
     *
     * <p>当 {@code -Dapex.authz.diag.egress=true} 时额外挂一个只读诊断过滤器：记录实际出站请求的 URI、
     * {@code Authorization} 头<b>长度</b>（不记录内容）与配置中 token 长度。用于定位「同一 token
     * 手工请求 200、本类 WebClient 请求 401」这类差异——是没带上头、被其它过滤器覆盖，还是读到了旧值。
     * 默认关闭，避免每请求一条 INFO 污染生产日志。</p>
     *
     * @param properties 本地授权配置及按租户配置的 reader 凭据
     * @param builder Boot 管理的客户端构建器
     */
    public IntegrationPermissionClient(IntegrationPermissionProperties properties, WebClient.Builder builder) {
        this.properties = properties;
        WebClient.Builder scoped = builder.clone()
                .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(MAX_SNAPSHOT_BYTES));
        if (DIAG_EGRESS_ENABLED) {
            scoped = scoped.filter((request, next) -> {
                String authorization = request.headers().getFirst("Authorization");
                Object configured = request.attributes().get(DIAG_TOKEN_LENGTH);
                log.info(
                        "授权快照出站请求: uri={} method={} authHeaderPresent={} authHeaderLength={} configuredTokenLength={}",
                        request.url(),
                        request.method(),
                        authorization != null,
                        authorization == null ? -1 : authorization.length(),
                        configured == null ? -1 : configured);
                return next.exchange(request);
            });
        }
        this.client = scoped.build();
    }

    /**
     * 在订阅时查询并核对用户、租户和业务响应码，返回不可修改的精确权限码列表。
     *
     * @param user 从已验证认证上下文取得的用户
     * @return 成功时发出权限列表；任何查询或校验失败均发出 {@link AccessDeniedException}
     */
    public Mono<List<String>> permissions(AuthenticatedUser user) {
        return Mono.defer(() -> {
                    URI base = URI.create(properties.getBaseUrl() == null ? "" : properties.getBaseUrl());
                    String token = properties.getReaderTokens().get(user.tenantId());
                    Duration timeout = properties.getTimeout();
                    if (!properties.isSharedUserNamespace()
                            || !"https".equalsIgnoreCase(base.getScheme())
                            || base.getHost() == null
                            || base.getUserInfo() != null
                            || base.getQuery() != null
                            || base.getFragment() != null
                            || user.userId() == null
                            || user.userId() <= 0
                            || user.tenantId() == null
                            || user.tenantId().isBlank()
                            || token == null
                            || token.isBlank()
                            || timeout == null
                            || timeout.isNegative()
                            || timeout.isZero()
                            || timeout.compareTo(MAX_TIMEOUT) > 0) {
                        return Mono.<List<String>>error(denied());
                    }
                    return client.get()
                            .uri(base.toString().replaceAll("/+$", "") + "/auth/v1/authorization/users/"
                                    + user.userId())
                            .headers(headers -> headers.setBearerAuth(token))
                            .attribute(DIAG_TOKEN_LENGTH, token.length())
                            .retrieve()
                            .bodyToMono(new ParameterizedTypeReference<Result<Snapshot>>() {})
                            .filter(result -> Integer.valueOf(ResultCode.SUCCESS.getCode())
                                    .equals(result.getCode()))
                            .mapNotNull(Result::getData)
                            .filter(data -> user.userId().equals(data.userId())
                                    && user.tenantId().equals(data.tenantId())
                                    && data.permissions() != null
                                    && data.permissions().stream().allMatch(code -> code != null && !code.isBlank()))
                            .map(data -> List.copyOf(data.permissions()))
                            .switchIfEmpty(Mono.error(denied()))
                            .timeout(timeout);
                })
                .doOnError(error -> {
                    // 只记录错误类型与租户/用户标识，不记录 reader 凭据、响应正文或堆栈细节。
                    // 此前 onErrorMap 把超时、401、快照不匹配等全部吞成 AccessDeniedException 且无任何日志，
                    // 导致对外只有一个无业务码 403，无法区分「token 过期」「快照 userId 不匹配」「客户端超时」，
                    // 排障成本极高（见前端执行记录与 BE-092）。
                    //
                    // 预期内的拒绝（鉴权/快照校验不通过，最终都会转成 AccessDeniedException）只按 debug 记录，
                    // 避免与真实故障（超时、连接失败）同级别刷 WARN。
                    if (error instanceof AccessDeniedException) {
                        log.debug(
                                "授权快照校验未通过（预期内拒绝）: tenant={} userId={}",
                                user.tenantId(),
                                user.userId());
                        return;
                    }
                    log.warn(
                            "授权快照查询失败，统一拒绝访问: tenant={} userId={} error={}",
                            user.tenantId(),
                            user.userId(),
                            error.getClass().getSimpleName());
                })
                .onErrorMap(error -> denied());
    }

    /**
     * 创建不包含远程响应、身份标识或凭据的统一拒绝异常。
     *
     * @return 由响应式错误边界处理的访问拒绝异常
     */
    private static AccessDeniedException denied() {
        return new AccessDeniedException("Forbidden");
    }

    /**
     * 授权中心返回的最小权限快照，仅在身份和全部权限码校验通过后用于授权。
     *
     * @param tenantId 快照所属租户
     * @param userId 快照所属用户
     * @param permissions 精确权限码列表
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Snapshot(String tenantId, Long userId, List<String> permissions) {}
}
