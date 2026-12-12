package com.apex.scaffold.officeservice.interfaces.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Mono;

/**
 * 从 WebFlux Security 装配的认证上下文读取办公服务已验证身份。
 *
 * @author Apex Team
 * @since 1.3.2
 */
public final class OfficeRequestIdentity {
    private OfficeRequestIdentity() {}

    /**
     * 读取当前已认证的办公用户，不使用请求字段或裸 Principal 回退。
     *
     * @return 有效的用户与租户；上下文缺失、未认证或主体不可用时为空
     */
    public static Mono<AuthenticatedUser> current() {
        return ReactiveSecurityContextHolder.getContext()
                .flatMap(context -> Mono.justOrEmpty(context.getAuthentication()))
                .filter(Authentication::isAuthenticated)
                .flatMap(authentication -> Mono.justOrEmpty(authentication.getPrincipal()))
                .ofType(AuthenticatedUser.class)
                .filter(user -> user.userId() != null
                        && user.userId() > 0
                        && user.tenantId() != null
                        && !user.tenantId().isBlank());
    }
}
