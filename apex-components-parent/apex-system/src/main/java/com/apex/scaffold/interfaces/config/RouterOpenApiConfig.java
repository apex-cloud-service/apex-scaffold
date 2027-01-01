package com.apex.scaffold.interfaces.config;

import com.apex.scaffold.application.dto.AccountDeletionRequest;
import com.apex.scaffold.application.dto.LoginRequest;
import com.apex.scaffold.application.dto.LoginResponse;
import com.apex.scaffold.application.dto.MobileValidateResponse;
import com.apex.scaffold.application.dto.PageRequest;
import com.apex.scaffold.application.dto.PageResponse;
import com.apex.scaffold.application.dto.PermissionDTO;
import com.apex.scaffold.application.dto.PermissionRequest;
import com.apex.scaffold.application.dto.RefreshTokenRequest;
import com.apex.scaffold.application.dto.RegisterRequest;
import com.apex.scaffold.application.dto.RoleDTO;
import com.apex.scaffold.application.dto.RoleRequest;
import com.apex.scaffold.application.dto.SendSmsRequest;
import com.apex.scaffold.application.dto.UserDTO;
import com.apex.scaffold.application.dto.WechatBindPhoneRequest;
import com.apex.scaffold.application.dto.WxPhoneRequest;
import com.apex.scaffold.interfaces.handler.AuthHandler;
import com.apex.scaffold.interfaces.handler.AuthorizationHandler;
import com.apex.scaffold.interfaces.handler.HealthHandler;
import com.apex.scaffold.interfaces.handler.UserHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springdoc.core.annotations.RouterOperation;
import org.springdoc.core.annotations.RouterOperations;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * 函数式端点 OpenAPI 配置（认证、授权、用户与健康检查）
 *
 * <p>用于让 SpringDoc 正确识别 RouterFunction 注册的接口并生成 Swagger 文档。
 * 除精确声明的登录前公开接口外，业务接口统一声明 Bearer JWT 认证要求。
 *
 * <h2>设计说明</h2>
 * <p>SpringDoc 要求 {@code @RouterOperations} 注解必须放在 {@code @Bean} 方法上才能被识别。
 * 为避免方法过长（P3C 规范 MethodTooLongRule），将路由按模块分组到多个 @Bean 方法中。
 * 后台管理系统文档位于 {@link AdminRouterOpenApiConfig}，其余系统与通用能力文档位于
 * {@link SystemRouterOpenApiConfig}。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Configuration
public class RouterOpenApiConfig {

    /**
     * 认证模块在线接口文档。
     *
     * @return 认证路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/api/v1/auth/login",
                method = RequestMethod.POST,
                beanClass = AuthHandler.class,
                beanMethod = "login",
                operation =
                        @Operation(
                                operationId = "authLogin",
                                summary = "用户登录",
                                description = "统一认证入口，支持微信授权码、手机号短信验证码和手机号一键登录。",
                                security = {},
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema = @Schema(implementation = LoginRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        LoginResponse.class))))),
        @RouterOperation(
                path = "/api/v1/auth/refresh",
                method = RequestMethod.POST,
                beanClass = AuthHandler.class,
                beanMethod = "refresh",
                operation =
                        @Operation(
                                operationId = "authRefresh",
                                summary = "刷新Token",
                                security = {},
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        RefreshTokenRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        LoginResponse.class))))),
        @RouterOperation(
                path = "/api/v1/auth/logout",
                method = RequestMethod.POST,
                beanClass = AuthHandler.class,
                beanMethod = "logout",
                operation =
                        @Operation(operationId = "authLogout", summary = "退出登录", description = "使当前Token失效，清除用户登录态")),
        @RouterOperation(
                path = "/api/v1/auth/register",
                method = RequestMethod.POST,
                beanClass = AuthHandler.class,
                beanMethod = "register",
                operation =
                        @Operation(
                                operationId = "authRegister",
                                summary = "用户注册",
                                description = "使用登录或微信绑定流程签发的一次性票据完成注册",
                                security = {},
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        RegisterRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        LoginResponse.class))))),
        @RouterOperation(
                path = "/api/v1/auth/wechat/bind-phone",
                method = RequestMethod.POST,
                beanClass = AuthHandler.class,
                beanMethod = "bindWechatPhone",
                operation =
                        @Operation(
                                operationId = "bindWechatPhone",
                                summary = "微信绑定手机号",
                                description = "微信未绑定账号时验证手机号，已注册则绑定登录，未注册则返回注册票据",
                                security = {},
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        WechatBindPhoneRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        LoginResponse.class))))),
        @RouterOperation(
                path = "/api/v1/auth/sms/code",
                method = RequestMethod.POST,
                beanClass = AuthHandler.class,
                beanMethod = "sendSmsCode",
                operation =
                        @Operation(
                                operationId = "sendSmsCode",
                                summary = "发送短信验证码",
                                security = {},
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        SendSmsRequest.class))))),
        @RouterOperation(
                path = "/api/v1/auth/cl/sms/code",
                method = RequestMethod.POST,
                beanClass = AuthHandler.class,
                beanMethod = "sendClSmsCode",
                operation =
                        @Operation(
                                operationId = "sendClSmsCode",
                                summary = "发送创蓝短信验证码",
                                security = {},
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        SendSmsRequest.class))))),
        @RouterOperation(
                path = "/api/v1/auth/cl/validate-mobile",
                method = RequestMethod.POST,
                beanClass = AuthHandler.class,
                beanMethod = "validateMobile",
                operation =
                        @Operation(
                                operationId = "validateMobile",
                                summary = "本机号校验",
                                description = "调用创蓝闪验本机号校验API，校验当前流量卡的手机号与传入的手机号码是否一致",
                                security = {},
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        MobileValidateResponse
                                                                                                .class))))),
        @RouterOperation(
                path = "/api/v1/auth/wx/phone",
                method = RequestMethod.POST,
                beanClass = AuthHandler.class,
                beanMethod = "bindPhone",
                operation =
                        @Operation(
                                operationId = "bindPhone",
                                summary = "绑定微信手机号",
                                description = "获取并绑定用户微信手机号",
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        WxPhoneRequest.class))))),
        @RouterOperation(
                path = "/api/v1/auth/wechat/mp/authorize",
                method = RequestMethod.GET,
                beanClass = AuthHandler.class,
                beanMethod = "mpAuthorize",
                operation =
                        @Operation(
                                operationId = "mpAuthorize",
                                summary = "公众号网页授权跳转",
                                description = "生成微信公众号网页授权URL并302重定向；签发一次性OAuth state防CSRF。"
                                        + "授权后微信回跳 redirectUri 并携带 code/state，客户端以 loginType=WX_OAUTH 提交登录。",
                                security = {},
                                responses = @ApiResponse(responseCode = "302", description = "重定向到微信授权页")))
    })
    /**
     * 构建登录认证接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 登录认证接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> authRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_auth_placeholder");
    }

    /**
     * 授权（角色与权限）模块在线接口文档。
     *
     * @return 授权路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/api/v1/auth/roles/my",
                method = RequestMethod.GET,
                beanClass = AuthorizationHandler.class,
                beanMethod = "getMyRoles",
                operation =
                        @Operation(
                                operationId = "getMyRoles",
                                summary = "获取当前用户角色",
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content = @Content(schema = @Schema(implementation = RoleDTO.class))))),
        @RouterOperation(
                path = "/api/v1/auth/permissions/my",
                method = RequestMethod.GET,
                beanClass = AuthorizationHandler.class,
                beanMethod = "getMyPermissions",
                operation =
                        @Operation(
                                operationId = "getMyPermissions",
                                summary = "获取当前用户权限",
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        PermissionDTO.class))))),
        @RouterOperation(
                path = "/api/v1/auth/roles",
                method = RequestMethod.GET,
                beanClass = AuthorizationHandler.class,
                beanMethod = "getAllRoles",
                operation =
                        @Operation(
                                operationId = "getAllRoles",
                                summary = "获取所有角色",
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content = @Content(schema = @Schema(implementation = RoleDTO.class))))),
        @RouterOperation(
                path = "/api/v1/auth/permissions",
                method = RequestMethod.GET,
                beanClass = AuthorizationHandler.class,
                beanMethod = "getAllPermissions",
                operation =
                        @Operation(
                                operationId = "getAllPermissions",
                                summary = "获取所有权限",
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        PermissionDTO.class))))),
        @RouterOperation(
                path = "/api/v1/auth/roles",
                method = RequestMethod.POST,
                beanClass = AuthorizationHandler.class,
                beanMethod = "createRole",
                operation =
                        @Operation(
                                operationId = "createRole",
                                summary = "创建角色",
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema = @Schema(implementation = RoleRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content = @Content(schema = @Schema(implementation = RoleDTO.class))))),
        @RouterOperation(
                path = "/api/v1/auth/roles/update",
                method = RequestMethod.POST,
                beanClass = AuthorizationHandler.class,
                beanMethod = "updateRole",
                operation =
                        @Operation(
                                operationId = "updateRole",
                                summary = "更新角色",
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema = @Schema(implementation = RoleRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content = @Content(schema = @Schema(implementation = RoleDTO.class))))),
        @RouterOperation(
                path = "/api/v1/auth/roles/{id}",
                method = RequestMethod.DELETE,
                beanClass = AuthorizationHandler.class,
                beanMethod = "deleteRole",
                operation = @Operation(operationId = "deleteRole", summary = "删除角色")),
        @RouterOperation(
                path = "/api/v1/auth/permissions",
                method = RequestMethod.POST,
                beanClass = AuthorizationHandler.class,
                beanMethod = "createPermission",
                operation =
                        @Operation(
                                operationId = "createPermission",
                                summary = "创建权限",
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        PermissionRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        PermissionDTO.class))))),
        @RouterOperation(
                path = "/api/v1/auth/permissions/update",
                method = RequestMethod.POST,
                beanClass = AuthorizationHandler.class,
                beanMethod = "updatePermission",
                operation =
                        @Operation(
                                operationId = "updatePermission",
                                summary = "更新权限",
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        PermissionRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        PermissionDTO.class))))),
        @RouterOperation(
                path = "/api/v1/auth/permissions/{id}",
                method = RequestMethod.DELETE,
                beanClass = AuthorizationHandler.class,
                beanMethod = "deletePermission",
                operation = @Operation(operationId = "deletePermission", summary = "删除权限")),
        @RouterOperation(
                path = "/api/v1/auth/users/{userId}/roles/{roleId}",
                method = RequestMethod.POST,
                beanClass = AuthorizationHandler.class,
                beanMethod = "assignRoleToUser",
                operation = @Operation(operationId = "assignRoleToUser", summary = "为用户分配角色")),
        @RouterOperation(
                path = "/api/v1/auth/users/{userId}/roles/{roleId}",
                method = RequestMethod.DELETE,
                beanClass = AuthorizationHandler.class,
                beanMethod = "removeRoleFromUser",
                operation = @Operation(operationId = "removeRoleFromUser", summary = "移除用户角色"))
    })
    /**
     * 构建授权（角色与权限）接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 授权接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> authorizationRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_authorization_placeholder");
    }

    /**
     * 用户模块在线接口文档。
     *
     * @return 用户路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/api/v1/user/info",
                method = RequestMethod.GET,
                beanClass = UserHandler.class,
                beanMethod = "getCurrentUserInfo",
                operation =
                        @Operation(
                                operationId = "getCurrentUserInfo",
                                summary = "获取当前用户信息",
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content = @Content(schema = @Schema(implementation = UserDTO.class))))),
        @RouterOperation(
                path = "/api/v1/user/{userId}",
                method = RequestMethod.GET,
                beanClass = UserHandler.class,
                beanMethod = "getUserById",
                operation =
                        @Operation(
                                operationId = "getUserById",
                                summary = "根据ID获取用户信息",
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content = @Content(schema = @Schema(implementation = UserDTO.class))))),
        @RouterOperation(
                path = "/api/v1/user/list",
                method = RequestMethod.POST,
                beanClass = UserHandler.class,
                beanMethod = "listUsers",
                operation =
                        @Operation(
                                operationId = "listUsers",
                                summary = "分页查询用户列表",
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema = @Schema(implementation = PageRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        PageResponse.class))))),
        @RouterOperation(
                path = "/api/v1/user/me/deletion-code",
                method = RequestMethod.POST,
                beanClass = UserHandler.class,
                beanMethod = "sendAccountDeletionCode",
                operation =
                        @Operation(
                                operationId = "sendAccountDeletionCode",
                                summary = "发送账号注销验证码",
                                description = "向当前账号已绑定手机号发送注销二次验证短信，不接受客户端传入手机号")),
        @RouterOperation(
                path = "/api/v1/user/me",
                method = RequestMethod.DELETE,
                beanClass = UserHandler.class,
                beanMethod = "deleteCurrentUser",
                operation =
                        @Operation(
                                operationId = "deleteCurrentUser",
                                summary = "注销当前账号",
                                description = "短信二次验证通过后立即失效账号，返回异步清理任务标识",
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AccountDeletionRequest
                                                                                                .class)))))
    })
    /**
     * 构建个人中心（用户账号）接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 个人中心接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> userRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_user_placeholder");
    }

    @RouterOperations({
        @RouterOperation(
                path = "/api/v1/health",
                method = RequestMethod.GET,
                beanClass = HealthHandler.class,
                beanMethod = "health",
                operation = @Operation(operationId = "healthCheck", summary = "健康检查")),
        @RouterOperation(
                path = "/api/v1/info",
                method = RequestMethod.GET,
                beanClass = HealthHandler.class,
                beanMethod = "info",
                operation = @Operation(operationId = "getSystemInfo", summary = "系统信息")),
        @RouterOperation(
                path = "/",
                method = RequestMethod.GET,
                beanClass = HealthHandler.class,
                beanMethod = "root",
                operation = @Operation(operationId = "rootProbe", summary = "根路径探活"))
    })
    /**
     * 构建健康检查（探活）接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 健康检查接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> healthRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_health_placeholder");
    }
}
