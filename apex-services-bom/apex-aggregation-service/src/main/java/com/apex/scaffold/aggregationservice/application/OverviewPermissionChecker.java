package com.apex.scaffold.aggregationservice.application;

import com.apex.scaffold.aggregationservice.config.OverviewProperties;
import com.apex.scaffold.aggregationservice.interfaces.security.AuthenticatedUser;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.internal.InternalAuthExchangeFilter;
import com.apex.scaffold.common.internal.InternalAuthProperties;
import com.apex.scaffold.common.internal.InternalServiceSigner;
import com.apex.scaffold.common.result.Result;
import com.apex.scaffold.common.result.ResultCode;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

/**
 * 平台权限校验客户端（跨域聚合迁移）。
 *
 * <p>概览聚合从 system 迁入聚合服务后，权限码 {@code system:monitor:view} 仍以
 * system 的 RBAC（角色权限 ∩ 租户套餐范围）为准：本客户端以内部签名调用
 * {@code GET /internal/v1/permissions/check}，租户取自当前认证上下文并经
 * {@link InternalAuthExchangeFilter} 转换为 {@code X-Internal-Tenant} 参与签名。
 *
 * <p>未配置内部签名密钥、下游不可达、响应非成功信封或超时一律拒绝（fail-closed），
 * 不降级放行，也不缓存校验结果。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Slf4j
@Service
public class OverviewPermissionChecker {

    /** 概览接口所需平台权限码。 */
    public static final String MONITOR_VIEW_PERMISSION = "system:monitor:view";

    private final OverviewProperties properties;

    private final WebClient webClient;

    /**
     * 构造权限校验客户端。
     *
     * @param properties 概览配置（含平台权限校验基址与超时）
     * @param webClientBuilder Boot 管理的客户端构建器
     * @param internalAuthProperties 内部认证配置
     * @param internalServiceSigner 内部签名器
     */
    public OverviewPermissionChecker(
            OverviewProperties properties,
            WebClient.Builder webClientBuilder,
            InternalAuthProperties internalAuthProperties,
            InternalServiceSigner internalServiceSigner) {
        this.properties = properties;
        this.webClient = InternalAuthExchangeFilter.apply(
                        webClientBuilder, internalAuthProperties, internalServiceSigner)
                .build();
    }

    /**
     * 校验当前用户拥有指定平台权限码，未通过时发出 403 业务异常。
     *
     * <p>完成语义：拥有权限时完成；否则以 {@link ResultCode#FORBIDDEN} 错误终止。
     * @param user 已通过 JWT 验签的认证用户
     * @param permissionCode 权限码
     */
    public Mono<Void> requirePermission(AuthenticatedUser user, String permissionCode) {
        return allowed(user, permissionCode)
                .flatMap(granted -> granted ? Mono.empty() : Mono.error(new BusinessException(ResultCode.FORBIDDEN)));
    }

    /**
     * 查询用户是否拥有指定权限码；任何下游异常均判定为无权限。
     *
     * @param user 认证用户
     * @param permissionCode 权限码
     * @return 是否放行
     */
    private Mono<Boolean> allowed(AuthenticatedUser user, String permissionCode) {
        if (user == null
                || user.userId() == null
                || user.userId() <= 0
                || user.tenantId() == null
                || user.tenantId().isBlank()
                || permissionCode == null
                || permissionCode.isBlank()) {
            return Mono.just(false);
        }
        String base = properties.getPermissionBaseUrl();
        if (base == null || base.isBlank()) {
            log.warn("平台权限校验基址未配置，按拒绝处理");
            return Mono.just(false);
        }
        String url = UriComponentsBuilder.fromHttpUrl(stripTrailingSlash(base))
                .path("/internal/v1/permissions/check")
                .queryParam("userId", user.userId())
                .queryParam("permissionCode", permissionCode)
                .build()
                .toUriString();
        return webClient
                .get()
                .uri(url)
                .header(InternalServiceSigner.HEADER_TENANT, user.tenantId())
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Result<Boolean>>() {})
                .map(result -> Integer.valueOf(ResultCode.SUCCESS.getCode()).equals(result.getCode())
                        && Boolean.TRUE.equals(result.getData()))
                .timeout(Duration.ofMillis(properties.getPermissionTimeoutMillis()))
                .defaultIfEmpty(false)
                .onErrorResume(error -> {
                    log.warn("平台权限校验失败，按拒绝处理: userId={}, error={}", user.userId(), error.toString());
                    return Mono.just(false);
                });
    }

    /**
     * 去除基址尾部斜杠。
     *
     * @param base 原始基址
     * @return 规范化基址
     */
    private static String stripTrailingSlash(String base) {
        return base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }
}
