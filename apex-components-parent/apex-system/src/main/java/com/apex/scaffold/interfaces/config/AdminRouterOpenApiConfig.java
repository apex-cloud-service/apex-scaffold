package com.apex.scaffold.interfaces.config;

import com.apex.scaffold.application.dto.admin.AdminRoleResponse;
import com.apex.scaffold.application.dto.admin.AdminUserCreateRequest;
import com.apex.scaffold.application.dto.admin.AdminUserDetailResponse;
import com.apex.scaffold.application.dto.admin.AdminUserRolesRequest;
import com.apex.scaffold.application.dto.admin.AdminUserStatusRequest;
import com.apex.scaffold.application.dto.admin.AdminUserUpdateRequest;
import com.apex.scaffold.interfaces.handler.AdminUserManagementHandler;
import com.apex.scaffold.interfaces.handler.ApiCallLogHandler;
import com.apex.scaffold.interfaces.handler.AuditLogHandler;
import com.apex.scaffold.interfaces.handler.ConfigHandler;
import com.apex.scaffold.interfaces.handler.DeptHandler;
import com.apex.scaffold.interfaces.handler.DictHandler;
import com.apex.scaffold.interfaces.handler.ExcelExportHandler;
import com.apex.scaffold.interfaces.handler.JobHandler;
import com.apex.scaffold.interfaces.handler.LoginLogHandler;
import com.apex.scaffold.interfaces.handler.MenuHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springdoc.core.annotations.RouterOperation;
import org.springdoc.core.annotations.RouterOperations;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * 后台管理系统函数式端点 OpenAPI 配置。
 *
 * <p>承载后台用户管理、菜单、字典、参数配置、定时任务、登录日志、审计日志、
 * API 调用日志、部门管理与数据导出等系统管理接口的 {@code @RouterOperations} 声明。
 * SpringDoc 要求注解必须放在 {@code @Bean} 方法上才能被识别，按模块分组避免单个方法过长。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Configuration
public class AdminRouterOpenApiConfig {

    /**
     * 后台用户管理模块在线接口文档。
     *
     * @return 用户管理路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/users",
                method = RequestMethod.GET,
                beanClass = AdminUserManagementHandler.class,
                beanMethod = "list",
                operation =
                        @Operation(
                                operationId = "adminListUsers",
                                summary = "分页检索用户",
                                security = @SecurityRequirement(name = "BearerAuth"),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        com.apex.scaffold.application
                                                                                                .dto.admin
                                                                                                .AdminUserSummaryResponse
                                                                                                .class))))),
        @RouterOperation(
                path = "/admin-api/v1/users",
                method = RequestMethod.POST,
                beanClass = AdminUserManagementHandler.class,
                beanMethod = "create",
                operation =
                        @Operation(
                                operationId = "adminCreateUser",
                                summary = "后台创建用户",
                                security = @SecurityRequirement(name = "BearerAuth"),
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AdminUserCreateRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AdminUserDetailResponse
                                                                                                .class))))),
        @RouterOperation(
                path = "/admin-api/v1/users/{userId}",
                method = RequestMethod.GET,
                beanClass = AdminUserManagementHandler.class,
                beanMethod = "detail",
                operation =
                        @Operation(
                                operationId = "adminGetUser",
                                summary = "查看用户资料",
                                security = @SecurityRequirement(name = "BearerAuth"),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AdminUserDetailResponse
                                                                                                .class))))),
        @RouterOperation(
                path = "/admin-api/v1/users/{userId}",
                method = RequestMethod.PUT,
                beanClass = AdminUserManagementHandler.class,
                beanMethod = "update",
                operation =
                        @Operation(
                                operationId = "adminUpdateUser",
                                summary = "编辑用户资料",
                                security = @SecurityRequirement(name = "BearerAuth"),
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AdminUserUpdateRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AdminUserDetailResponse
                                                                                                .class))))),
        @RouterOperation(
                path = "/admin-api/v1/users/{userId}/roles",
                method = RequestMethod.PUT,
                beanClass = AdminUserManagementHandler.class,
                beanMethod = "replaceRoles",
                operation =
                        @Operation(
                                operationId = "adminReplaceUserRoles",
                                summary = "替换用户后台角色",
                                security = @SecurityRequirement(name = "BearerAuth"),
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AdminUserRolesRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AdminUserDetailResponse
                                                                                                .class))))),
        @RouterOperation(
                path = "/admin-api/v1/users/{userId}/sessions/revoke",
                method = RequestMethod.POST,
                beanClass = AdminUserManagementHandler.class,
                beanMethod = "revokeSessions",
                operation =
                        @Operation(
                                operationId = "adminRevokeUserSessions",
                                summary = "强制撤销用户全部会话",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/users/{userId}/status",
                method = RequestMethod.PUT,
                beanClass = AdminUserManagementHandler.class,
                beanMethod = "updateStatus",
                operation =
                        @Operation(
                                operationId = "adminUpdateUserStatus",
                                summary = "启用或停用用户",
                                security = @SecurityRequirement(name = "BearerAuth"),
                                requestBody =
                                        @RequestBody(
                                                required = true,
                                                content =
                                                        @Content(
                                                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AdminUserStatusRequest.class))),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AdminUserDetailResponse
                                                                                                .class))))),
        @RouterOperation(
                path = "/admin-api/v1/staff-roles",
                method = RequestMethod.GET,
                beanClass = AdminUserManagementHandler.class,
                beanMethod = "roles",
                operation =
                        @Operation(
                                operationId = "adminListStaffRoles",
                                summary = "查询可配置的后台角色",
                                security = @SecurityRequirement(name = "BearerAuth"),
                                responses =
                                        @ApiResponse(
                                                responseCode = "200",
                                                content =
                                                        @Content(
                                                                schema =
                                                                        @Schema(
                                                                                implementation =
                                                                                        AdminRoleResponse.class)))))
    })
    /**
     * 构建系统管理-用户管理接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 用户管理接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> adminUserManagementRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_user_placeholder");
    }

    /**
     * 系统管理-菜单模块在线接口文档。
     *
     * @return 菜单管理路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/menus",
                method = RequestMethod.GET,
                beanClass = MenuHandler.class,
                beanMethod = "tree",
                operation =
                        @Operation(
                                operationId = "adminListMenus",
                                summary = "查询菜单树",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/menus/{menuId}",
                method = RequestMethod.GET,
                beanClass = MenuHandler.class,
                beanMethod = "detail",
                operation =
                        @Operation(
                                operationId = "adminGetMenu",
                                summary = "查询菜单详情",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/menus",
                method = RequestMethod.POST,
                beanClass = MenuHandler.class,
                beanMethod = "create",
                operation =
                        @Operation(
                                operationId = "adminCreateMenu",
                                summary = "创建菜单",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/menus/{menuId}",
                method = RequestMethod.PUT,
                beanClass = MenuHandler.class,
                beanMethod = "update",
                operation =
                        @Operation(
                                operationId = "adminUpdateMenu",
                                summary = "更新菜单",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/menus/{menuId}",
                method = RequestMethod.DELETE,
                beanClass = MenuHandler.class,
                beanMethod = "delete",
                operation =
                        @Operation(
                                operationId = "adminDeleteMenu",
                                summary = "删除菜单",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/menus/{menuId}/status",
                method = RequestMethod.PUT,
                beanClass = MenuHandler.class,
                beanMethod = "updateStatus",
                operation =
                        @Operation(
                                operationId = "adminUpdateMenuStatus",
                                summary = "启用或停用菜单",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建系统管理-菜单管理接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 菜单管理接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> adminMenuRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_menu_placeholder");
    }

    /**
     * 系统管理-字典模块在线接口文档。
     *
     * @return 字典管理路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/dict/types",
                method = RequestMethod.GET,
                beanClass = DictHandler.class,
                beanMethod = "listTypes",
                operation =
                        @Operation(
                                operationId = "adminListDictTypes",
                                summary = "查询字典类型列表",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/types/{id}",
                method = RequestMethod.GET,
                beanClass = DictHandler.class,
                beanMethod = "getType",
                operation =
                        @Operation(
                                operationId = "adminGetDictType",
                                summary = "查询字典类型详情",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/types",
                method = RequestMethod.POST,
                beanClass = DictHandler.class,
                beanMethod = "createType",
                operation =
                        @Operation(
                                operationId = "adminCreateDictType",
                                summary = "创建字典类型",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/types/{id}",
                method = RequestMethod.PUT,
                beanClass = DictHandler.class,
                beanMethod = "updateType",
                operation =
                        @Operation(
                                operationId = "adminUpdateDictType",
                                summary = "更新字典类型",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/types/{id}",
                method = RequestMethod.DELETE,
                beanClass = DictHandler.class,
                beanMethod = "deleteType",
                operation =
                        @Operation(
                                operationId = "adminDeleteDictType",
                                summary = "删除字典类型",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/types/{id}/status",
                method = RequestMethod.PUT,
                beanClass = DictHandler.class,
                beanMethod = "updateTypeStatus",
                operation =
                        @Operation(
                                operationId = "adminUpdateDictTypeStatus",
                                summary = "启用或停用字典类型",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/data",
                method = RequestMethod.GET,
                beanClass = DictHandler.class,
                beanMethod = "listData",
                operation =
                        @Operation(
                                operationId = "adminListDictData",
                                summary = "按类型查询字典数据",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/data/{id}",
                method = RequestMethod.GET,
                beanClass = DictHandler.class,
                beanMethod = "getData",
                operation =
                        @Operation(
                                operationId = "adminGetDictData",
                                summary = "查询字典数据详情",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/data",
                method = RequestMethod.POST,
                beanClass = DictHandler.class,
                beanMethod = "createData",
                operation =
                        @Operation(
                                operationId = "adminCreateDictData",
                                summary = "创建字典数据",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/data/{id}",
                method = RequestMethod.PUT,
                beanClass = DictHandler.class,
                beanMethod = "updateData",
                operation =
                        @Operation(
                                operationId = "adminUpdateDictData",
                                summary = "更新字典数据",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/data/{id}",
                method = RequestMethod.DELETE,
                beanClass = DictHandler.class,
                beanMethod = "deleteData",
                operation =
                        @Operation(
                                operationId = "adminDeleteDictData",
                                summary = "删除字典数据",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/dict/data/{id}/status",
                method = RequestMethod.PUT,
                beanClass = DictHandler.class,
                beanMethod = "updateDataStatus",
                operation =
                        @Operation(
                                operationId = "adminUpdateDictDataStatus",
                                summary = "启用或停用字典数据",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建系统管理-字典管理接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 字典管理接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> adminDictRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_dict_placeholder");
    }

    /**
     * 系统管理-参数配置模块在线接口文档。
     *
     * @return 参数配置路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/configs",
                method = RequestMethod.GET,
                beanClass = ConfigHandler.class,
                beanMethod = "list",
                operation =
                        @Operation(
                                operationId = "adminListConfigs",
                                summary = "查询参数配置列表",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/configs/{id}",
                method = RequestMethod.GET,
                beanClass = ConfigHandler.class,
                beanMethod = "detail",
                operation =
                        @Operation(
                                operationId = "adminGetConfig",
                                summary = "查询参数配置详情",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/configs",
                method = RequestMethod.POST,
                beanClass = ConfigHandler.class,
                beanMethod = "create",
                operation =
                        @Operation(
                                operationId = "adminCreateConfig",
                                summary = "创建参数配置",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/configs/{id}",
                method = RequestMethod.PUT,
                beanClass = ConfigHandler.class,
                beanMethod = "update",
                operation =
                        @Operation(
                                operationId = "adminUpdateConfig",
                                summary = "更新参数配置",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/configs/{id}",
                method = RequestMethod.DELETE,
                beanClass = ConfigHandler.class,
                beanMethod = "delete",
                operation =
                        @Operation(
                                operationId = "adminDeleteConfig",
                                summary = "删除参数配置",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/configs/{id}/status",
                method = RequestMethod.PUT,
                beanClass = ConfigHandler.class,
                beanMethod = "updateStatus",
                operation =
                        @Operation(
                                operationId = "adminUpdateConfigStatus",
                                summary = "启用或停用参数配置",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建系统管理-参数配置接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 参数配置接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> adminConfigRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_config_placeholder");
    }

    /**
     * 系统管理-定时任务模块在线接口文档。
     *
     * @return 定时任务路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/jobs",
                method = RequestMethod.GET,
                beanClass = JobHandler.class,
                beanMethod = "list",
                operation =
                        @Operation(
                                operationId = "adminListJobs",
                                summary = "查询定时任务列表",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/jobs/page",
                method = RequestMethod.GET,
                beanClass = JobHandler.class,
                beanMethod = "page",
                operation =
                        @Operation(
                                operationId = "adminPageJobs",
                                summary = "分页查询定时任务",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/jobs/{id}",
                method = RequestMethod.GET,
                beanClass = JobHandler.class,
                beanMethod = "detail",
                operation =
                        @Operation(
                                operationId = "adminGetJob",
                                summary = "查询任务详情",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/jobs",
                method = RequestMethod.POST,
                beanClass = JobHandler.class,
                beanMethod = "create",
                operation =
                        @Operation(
                                operationId = "adminCreateJob",
                                summary = "创建定时任务",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/jobs/{id}",
                method = RequestMethod.PUT,
                beanClass = JobHandler.class,
                beanMethod = "update",
                operation =
                        @Operation(
                                operationId = "adminUpdateJob",
                                summary = "更新定时任务",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/jobs/{id}",
                method = RequestMethod.DELETE,
                beanClass = JobHandler.class,
                beanMethod = "delete",
                operation =
                        @Operation(
                                operationId = "adminDeleteJob",
                                summary = "删除定时任务",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/jobs/{id}/status",
                method = RequestMethod.PUT,
                beanClass = JobHandler.class,
                beanMethod = "updateStatus",
                operation =
                        @Operation(
                                operationId = "adminUpdateJobStatus",
                                summary = "启用或停用定时任务",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/jobs/{id}/run",
                method = RequestMethod.POST,
                beanClass = JobHandler.class,
                beanMethod = "runOnce",
                operation =
                        @Operation(
                                operationId = "adminRunJob",
                                summary = "立即执行一次任务",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/jobs/{id}/logs",
                method = RequestMethod.GET,
                beanClass = JobHandler.class,
                beanMethod = "logs",
                operation =
                        @Operation(
                                operationId = "adminListJobLogs",
                                summary = "查询任务执行日志",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建系统管理-定时任务接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 定时任务接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> adminJobRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_job_placeholder");
    }

    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/login-logs",
                method = RequestMethod.GET,
                beanClass = LoginLogHandler.class,
                beanMethod = "list",
                operation =
                        @Operation(
                                operationId = "adminListLoginLogs",
                                summary = "分页查询登录日志",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建系统管理-登录日志接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 登录日志接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> adminLoginLogRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_login_log_placeholder");
    }

    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/audit-logs",
                method = RequestMethod.GET,
                beanClass = AuditLogHandler.class,
                beanMethod = "list",
                operation =
                        @Operation(
                                operationId = "adminListAuditLogs",
                                summary = "分页查询审计日志",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建系统管理-审计日志接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 审计日志接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> adminAuditLogRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_audit_log_placeholder");
    }

    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/api-call-logs",
                method = RequestMethod.GET,
                beanClass = ApiCallLogHandler.class,
                beanMethod = "list",
                operation =
                        @Operation(
                                operationId = "adminListApiCallLogs",
                                summary = "分页查询API调用日志",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * API调用日志管理模块在线接口文档
     *
     * <p>提供API调用日志的查询接口,用于OpenAPI文档展示。
     *
     * @return 占位符路由函数
     */
    @Bean
    public RouterFunction<ServerResponse> adminApiCallLogRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_api_call_log_placeholder");
    }
    /**
     * 系统管理-部门管理模块在线接口文档。
     *
     * @return 部门管理路由的 OpenAPI 文档路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/depts",
                method = RequestMethod.GET,
                beanClass = DeptHandler.class,
                beanMethod = "listTree",
                operation =
                        @Operation(
                                operationId = "adminListDepts",
                                summary = "查询部门树",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/depts/{id}",
                method = RequestMethod.GET,
                beanClass = DeptHandler.class,
                beanMethod = "detail",
                operation =
                        @Operation(
                                operationId = "adminGetDept",
                                summary = "查询部门详情",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/depts",
                method = RequestMethod.POST,
                beanClass = DeptHandler.class,
                beanMethod = "create",
                operation =
                        @Operation(
                                operationId = "adminCreateDept",
                                summary = "新增部门",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/depts/{id}",
                method = RequestMethod.PUT,
                beanClass = DeptHandler.class,
                beanMethod = "update",
                operation =
                        @Operation(
                                operationId = "adminUpdateDept",
                                summary = "更新部门",
                                security = @SecurityRequirement(name = "BearerAuth"))),
        @RouterOperation(
                path = "/admin-api/v1/depts/{id}",
                method = RequestMethod.DELETE,
                beanClass = DeptHandler.class,
                beanMethod = "delete",
                operation =
                        @Operation(
                                operationId = "adminDeleteDept",
                                summary = "删除部门",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建系统管理-部门管理接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 部门管理接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> adminDeptRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_dept_placeholder");
    }

    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/export/users",
                method = RequestMethod.GET,
                beanClass = ExcelExportHandler.class,
                beanMethod = "exportUsers",
                operation =
                        @Operation(
                                operationId = "adminExportUsers",
                                summary = "导出用户列表（xlsx）",
                                security = @SecurityRequirement(name = "BearerAuth")))
    })
    /**
     * 构建系统管理-数据导出接口的 OpenAPI 占位路由，保证 OpenAPI 文档分组展示。
     *
     * @return 数据导出接口的 OpenAPI 占位路由
     */
    @Bean
    public RouterFunction<ServerResponse> adminExportRoutesDocs() {
        return RouterOpenApiPlaceholder.route("/__openapi_admin_export_placeholder");
    }
}
