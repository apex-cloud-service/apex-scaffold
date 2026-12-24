package com.apex.scaffold.interfaces.handler;

import com.apex.scaffold.application.service.PermissionService;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.result.Result;
import com.apex.scaffold.common.result.ResultCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * 平台权限内部校验 Handler（跨域聚合迁移）。
 *
 * <p>承载 {@code GET /internal/v1/permissions/check}：供跨域聚合服务在执行
 * {@code system:monitor:view} 等平台权限校验时查询本租户 RBAC 权限结果。
 * 集群内服务直连，不经网关；租户由内部签名固定的 {@code X-Internal-Tenant}
 * 绑定到 Reactor Context，与 {@link PermissionService} 的租户套餐交集口径一致。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Tag(name = "内部契约-平台权限", description = "供集群内聚合服务校验平台权限码；集群内直连，不经网关")
public class InternalPermissionHandler {

    /** 权限码最大长度。 */
    private static final int MAX_PERMISSION_CODE_LENGTH = 128;

    private final PermissionService permissionService;

    /**
     * 校验指定用户在可信租户内是否拥有目标权限码。
     *
     * @param request 当前请求（查询参数 {@code userId}、{@code permissionCode}）
     * @return {@code Result<Boolean>}；参数非法 400，缺少可信租户上下文或查询失败 500
     */
    @Operation(
            operationId = "internalPermissionCheck",
            summary = "校验平台权限码（内部）",
            description = "集群内服务直连接口，不经网关。按内部签名固定的租户校验用户是否拥有指定权限码；" + "有效权限为角色权限与租户套餐范围的交集，无租户上下文时拒绝")
    @Parameter(
            name = "userId",
            in = ParameterIn.QUERY,
            required = true,
            description = "用户 ID（正整数）",
            schema = @Schema(type = "integer", format = "int64"))
    @Parameter(
            name = "permissionCode",
            in = ParameterIn.QUERY,
            required = true,
            description = "权限码（长度上限 128）",
            schema = @Schema(type = "string"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Result 封装的校验结果（data=true 表示拥有该权限）",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = Boolean.class))),
        @ApiResponse(responseCode = "400", description = "userId 或 permissionCode 缺失/非法"),
        @ApiResponse(responseCode = "500", description = "缺少可信租户上下文或权限校验失败")
    })
    public Mono<ServerResponse> check(ServerRequest request) {
        Long userId = parseUserId(request.queryParam("userId").orElse(null));
        String permissionCode =
                request.queryParam("permissionCode").map(String::trim).orElse(null);
        if (userId == null
                || permissionCode == null
                || permissionCode.isBlank()
                || permissionCode.length() > MAX_PERMISSION_CODE_LENGTH) {
            return ServerResponse.badRequest().bodyValue(Result.error(ResultCode.PARAM_ERROR));
        }
        return Mono.deferContextual(context -> {
                    String tenantId = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, null);
                    if (tenantId == null || tenantId.isBlank()) {
                        return Mono.error(new IllegalStateException("缺少可信租户上下文"));
                    }
                    return TenantContext.withTenant(permissionService.hasPermission(userId, permissionCode))
                            .contextWrite(TenantContext.withTenant(tenantId));
                })
                .flatMap(allowed -> ServerResponse.ok().bodyValue(Result.success(allowed)))
                .onErrorResume(error -> {
                    log.error("平台权限内部校验失败: userId={}, permissionCode={}", userId, permissionCode, error);
                    return ServerResponse.status(500).bodyValue(Result.error(ResultCode.ERROR));
                });
    }

    /**
     * 解析用户 ID。
     *
     * @param raw 原始字符串
     * @return 正整数用户 ID；非法时返回 {@code null}
     */
    private Long parseUserId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long value = Long.parseLong(raw.trim());
            return value > 0 ? value : null;
        } catch (NumberFormatException error) {
            return null;
        }
    }
}
