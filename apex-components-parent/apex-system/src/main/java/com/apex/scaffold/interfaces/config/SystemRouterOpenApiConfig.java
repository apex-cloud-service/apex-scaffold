package com.apex.scaffold.interfaces.config;

import com.apex.scaffold.interfaces.handler.CaptchaHandler;
import com.apex.scaffold.interfaces.handler.MonitorDashboardHandler;
import com.apex.scaffold.interfaces.handler.NotificationSseHandler;
import com.apex.scaffold.interfaces.handler.OnlineUserHandler;
import com.apex.scaffold.interfaces.handler.SystemMessageHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springdoc.core.annotations.RouterOperation;
import org.springdoc.core.annotations.RouterOperations;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * 系统能力函数式端点 OpenAPI 配置。
 *
 * <p>承载站内通知 SSE、站内信、在线用户、监控大盘、图形验证码与统一搜索等接口的
 * {@code @RouterOperations} 声明。SpringDoc 要求注解必须放在 {@code @Bean} 方法上才能被识别，
 * 按模块分组避免单个方法过长。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Configuration
public class SystemRouterOpenApiConfig {

    @RouterOperations({
        @RouterOperation(
                path = "/api/v1/notifications/stream",
                method = RequestMethod.GET,
                beanClass = NotificationSseHandler.class,
                beanMethod = "stream",
                operation =
                        @Operation(
                                operationId = "streamNotifications",
                                summary = "订阅当前用户通知流（SSE）",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建消息通知（SSE 推送）接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 消息通知接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> notificationSseRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_notification_sse_placeholder");
    }
    /**
     * 站内信模块在线接口文档。
     *
     * @return 站内信路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/api/v1/notifications/inbox",
                method = RequestMethod.GET,
                beanClass = SystemMessageHandler.class,
                beanMethod = "inbox",
                operation =
                        @Operation(
                                operationId = "listInboxMessages",
                                summary = "分页查询站内信收件箱",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/api/v1/notifications/unread-count",
                method = RequestMethod.GET,
                beanClass = SystemMessageHandler.class,
                beanMethod = "unreadCount",
                operation =
                        @Operation(
                                operationId = "countUnreadMessages",
                                summary = "查询未读站内信数量",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/api/v1/notifications/{id}/read",
                method = RequestMethod.POST,
                beanClass = SystemMessageHandler.class,
                beanMethod = "markRead",
                operation =
                        @Operation(
                                operationId = "markMessageRead",
                                summary = "标记站内信已读",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/api/v1/notifications/read-all",
                method = RequestMethod.POST,
                beanClass = SystemMessageHandler.class,
                beanMethod = "markAllRead",
                operation =
                        @Operation(
                                operationId = "markAllMessagesRead",
                                summary = "全部标记已读",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建站内信接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 站内信接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> systemMessageRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_system_message_placeholder");
    }

    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/online-users",
                method = RequestMethod.GET,
                beanClass = OnlineUserHandler.class,
                beanMethod = "list",
                operation =
                        @Operation(
                                operationId = "adminListOnlineUsers",
                                summary = "分页查询在线用户",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 在线用户管理模块在线接口文档
     *
     * <p>提供在线用户查询接口,用于OpenAPI文档展示。
     *
     * @return 占位符路由函数
     */
    @Bean
    public RouterFunction<ServerResponse> adminOnlineUserRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_online_user_placeholder");
    }

    /**
     * 监控大盘模块在线接口文档。
     *
     * @return 监控概览路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/monitor/overview",
                method = RequestMethod.GET,
                beanClass = MonitorDashboardHandler.class,
                beanMethod = "overview",
                operation =
                        @Operation(
                                operationId = "monitorOverview",
                                summary = "监控概览",
                                description = "应用状态、运行时长、堆内存、CPU、线程、会话与请求/治理/业务计数",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/monitor/system",
                method = RequestMethod.GET,
                beanClass = MonitorDashboardHandler.class,
                beanMethod = "system",
                operation =
                        @Operation(
                                operationId = "monitorSystem",
                                summary = "系统资源监控",
                                description = "JVM 内存/GC、CPU、进程、线程、磁盘、网络、阻塞 IO 线程池",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/monitor/middleware",
                method = RequestMethod.GET,
                beanClass = MonitorDashboardHandler.class,
                beanMethod = "middleware",
                operation =
                        @Operation(
                                operationId = "monitorMiddleware",
                                summary = "中间件监控",
                                description = "MySQL 连接池、Redis 健康与派生指标、消息中间件、链路追踪状态",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/monitor/governance",
                method = RequestMethod.GET,
                beanClass = MonitorDashboardHandler.class,
                beanMethod = "governance",
                operation =
                        @Operation(
                                operationId = "monitorGovernance",
                                summary = "治理监控",
                                description = "Sentinel 规则、安全计数、Resilience4j 熔断器状态、网关/API 流量",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/monitor/business",
                method = RequestMethod.GET,
                beanClass = MonitorDashboardHandler.class,
                beanMethod = "business",
                operation =
                        @Operation(
                                operationId = "monitorBusiness",
                                summary = "核心业务监控",
                                description = "登录/注册/上传/信用变动等核心业务指标与近 10 分钟趋势",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 核心业务监控模块在线接口文档
     *
     * <p>提供核心业务指标查询接口,包括登录、注册、上传、信用变动等业务指标及近期趋势,用于OpenAPI文档展示。
     *
     * @return 占位符路由函数
     */
    @Bean
    public RouterFunction<ServerResponse> adminMonitorRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_monitor_placeholder");
    }

    @RouterOperations({
        @RouterOperation(
                path = "/api/v1/auth/captcha",
                method = RequestMethod.GET,
                beanClass = CaptchaHandler.class,
                beanMethod = "generate",
                operation =
                        @Operation(
                                operationId = "getCaptcha",
                                summary = "获取图形验证码",
                                security = {})),
        @RouterOperation(
                path = "/api/v1/auth/captcha/verify",
                method = RequestMethod.POST,
                beanClass = CaptchaHandler.class,
                beanMethod = "verify",
                operation =
                        @Operation(
                                operationId = "verifyCaptcha",
                                summary = "校验图形验证码",
                                security = {}))
    })
    /**
     * 构建图形验证码接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 图形验证码接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> captchaRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_captcha_placeholder");
    }

    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/search",
                method = RequestMethod.GET,
                beanClass = com.apex.scaffold.interfaces.handler.UnifiedSearchHandler.class,
                beanMethod = "search",
                operation =
                        @Operation(
                                operationId = "unifiedSearch",
                                summary = "全文搜索",
                                description = "在系统资源中执行全文搜索，支持多类型资源搜索和分页",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/search/rebuild",
                method = RequestMethod.POST,
                beanClass = com.apex.scaffold.interfaces.handler.UnifiedSearchHandler.class,
                beanMethod = "rebuildIndex",
                operation =
                        @Operation(
                                operationId = "rebuildSearchIndex",
                                summary = "重建搜索索引",
                                description = "重建全文搜索索引，用于索引数据更新或修复",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建统一搜索接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 统一搜索接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> unifiedSearchRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_unified_search_placeholder");
    }
}
