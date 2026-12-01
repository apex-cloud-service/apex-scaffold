package com.apex.scaffold.interfaces.router;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apex.scaffold.application.service.OAuth2ClientManagementService;
import com.apex.scaffold.interfaces.handler.AuthConfigHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * 认证配置路由开关边界测试。
 *
 * <p>system V92 收敛删除 {@code oauth2_registered_client} 后，只有 OAuth2 客户端别名端点
 * 需要随 {@code apex.features.system-oauth2-endpoints} 下线；JWT、会话、安全策略、权限码、
 * 登录日志等认证配置端点必须继续无条件注册，否则认证配置页整体不可用。
 *
 * @author Apex Team
 * @since 1.3.2
 */
@DisplayName("认证配置路由开关边界")
class AuthConfigRouterTest {

    private final AuthConfigHandler handler = new AuthConfigHandler(
            mock(com.apex.scaffold.application.service.SysJwtConfigService.class),
            mock(com.apex.scaffold.application.service.SysSessionConfigService.class),
            mock(com.apex.scaffold.application.service.SysSecurityPolicyService.class),
            mock(com.apex.scaffold.application.service.PermissionSyncService.class),
            mock(OAuth2ClientManagementService.class),
            mock(com.apex.scaffold.application.service.OnlineUserQueryService.class),
            mock(com.apex.scaffold.application.service.LoginLogService.class),
            mock(com.apex.scaffold.application.service.PermissionService.class),
            mock(com.apex.scaffold.interfaces.util.MessageUtils.class),
            mock(jakarta.validation.Validator.class));

    @Test
    @DisplayName("认证配置主路由始终包含 jwt/session/security/permissions，且不含已退役的 oauth2 别名")
    void mainRoutesKeepNonOAuth2EndpointsAndDropRetiredAlias() {
        RouterFunction<ServerResponse> routes = new AuthConfigRouter().authConfigRoutes(handler);
        String definition = routes.toString();

        assertThat(definition)
                .contains(
                        "/admin-api/v1/auth/config/jwt",
                        "/admin-api/v1/auth/config/session",
                        "/admin-api/v1/auth/config/security",
                        "/admin-api/v1/auth/config/permissions")
                .doesNotContain("/admin-api/v1/auth/config/oauth2/clients");
    }

    @Test
    @DisplayName("OAuth2 别名由独立 Bean 提供，且带默认关闭的特性开关")
    void legacyAliasIsSeparateAndGuarded() throws Exception {
        RouterFunction<ServerResponse> alias = new AuthConfigRouter().legacyOauth2ClientAliasRoutes(handler);
        assertThat(alias.toString()).contains("/admin-api/v1/auth/config/oauth2/clients");

        var method = AuthConfigRouter.class.getMethod("legacyOauth2ClientAliasRoutes", AuthConfigHandler.class);
        var guard = method.getAnnotation(org.springframework.boot.autoconfigure.condition.ConditionalOnProperty.class);
        assertThat(guard).isNotNull();
        assertThat(guard.name()).containsExactly("system-oauth2-endpoints");
        assertThat(guard.havingValue()).isEqualTo("true");
        assertThat(guard.matchIfMissing()).isFalse();
    }
}
