package com.apex.scaffold.aggregationservice.interfaces;

import com.apex.scaffold.aggregationservice.application.OverviewFacadeService;
import com.apex.scaffold.aggregationservice.application.OverviewPermissionChecker;
import com.apex.scaffold.aggregationservice.application.dto.OverviewResponse;
import com.apex.scaffold.aggregationservice.interfaces.security.AuthenticatedUser;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.Result;
import com.apex.scaffold.common.result.ResultCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * 业务端跨域只读聚合 Handler（方案 D5 对外口径，跨域聚合迁移后归属聚合服务）。
 *
 * <p>承载 {@code GET /api/v2/overview}：与内部端点 {@code /internal/v1/overview}
 * 共用 {@link OverviewFacadeService}，差异在于
 * <ul>
 *   <li>租户取自可信租户上下文（不接受查询参数覆盖，避免跨租户读取）；</li>
 *   <li>经网关暴露给管理后台，受 {@code system:monitor:view} 权限码控制
 *       （经 {@link OverviewPermissionChecker} 调用 system 内部权限校验）；</li>
 *   <li>数据源自身不可达时按 DEGRADED 返回部分结果，不整体失败。</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Tag(name = "业务端-跨域概览", description = "业务端跨域只读聚合概览；租户取自可信上下文，任一数据源不可达按 DEGRADED 降级")
public class PlatformOverviewHandler {

    private final OverviewFacadeService overviewFacadeService;

    private final OverviewPermissionChecker permissionChecker;

    /**
     * 查询当前租户的跨域概览聚合
     *
     * <p>从 Reactor Context 读取可信租户，缺失时返回错误；先校验 {@code system:monitor:view}
     * 权限（无权限 403、未认证 401），再透传 Authorization 头调用聚合门面并行聚合
     * 文件、工作流与集成统计，任一数据源不可达时该源以 DEGRADED 降级，整体仍返回 200。
     *
     * @param request 当前请求（无参数；租户来自可信上下文）
     * @return 聚合响应（{@code Result<OverviewResponse>}）
     */
    @Operation(
            operationId = "platformOverview",
            summary = "查询当前租户跨域概览",
            description =
                    "按当前可信租户上下文聚合文件/工作流/集成统计；不接受查询参数覆盖租户，" + "任一数据源不可达时该源按 DEGRADED 降级（部分可用）；需 system:monitor:view 权限")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Result 封装的聚合响应（降级源以 DEGRADED 呈现）",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = OverviewResponse.class))),
        @ApiResponse(responseCode = "401", description = "未认证"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 system:monitor:view 权限"),
        @ApiResponse(responseCode = "500", description = "缺少可信租户上下文或聚合失败")
    })
    public Mono<ServerResponse> overview(ServerRequest request) {
        return Mono.deferContextual(context -> {
                    String tenantId = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, null);
                    if (tenantId == null || tenantId.isBlank()) {
                        return Mono.error(new IllegalStateException("缺少可信租户上下文"));
                    }
                    String authorization = request.headers().firstHeader(HttpHeaders.AUTHORIZATION);
                    return currentUser()
                            .flatMap(user -> permissionChecker.requirePermission(
                                    user, OverviewPermissionChecker.MONITOR_VIEW_PERMISSION))
                            .then(Mono.defer(() -> overviewFacadeService.getOverview(tenantId, authorization)));
                })
                .flatMap(response -> ServerResponse.ok().bodyValue(Result.success(response)))
                .onErrorResume(error -> {
                    if (error instanceof BusinessException businessException) {
                        if (Integer.valueOf(ResultCode.FORBIDDEN.getCode()).equals(businessException.getCode())) {
                            return ServerResponse.status(HttpStatus.FORBIDDEN)
                                    .bodyValue(Result.error(ResultCode.FORBIDDEN));
                        }
                        if (Integer.valueOf(ResultCode.UNAUTHORIZED.getCode()).equals(businessException.getCode())) {
                            return ServerResponse.status(HttpStatus.UNAUTHORIZED)
                                    .bodyValue(Result.error(ResultCode.UNAUTHORIZED));
                        }
                    }
                    log.error("业务端聚合概览查询失败", error);
                    return ServerResponse.status(500).bodyValue(Result.error(ResultCode.ERROR.getMsg()));
                });
    }

    /**
     * 从安全上下文读取已验签的认证用户。
     *
     * @return 认证用户；未认证时以 401 业务异常终止
     */
    private Mono<AuthenticatedUser> currentUser() {
        return ReactiveSecurityContextHolder.getContext()
                .mapNotNull(org.springframework.security.core.context.SecurityContext::getAuthentication)
                .filter(Authentication::isAuthenticated)
                .map(Authentication::getPrincipal)
                .ofType(AuthenticatedUser.class)
                .filter(user -> user.userId() != null && user.userId() > 0)
                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.UNAUTHORIZED)));
    }
}
