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
import com.apex.scaffold.application.dto.admin.AdminRoleResponse;
import com.apex.scaffold.application.dto.admin.AdminUserCreateRequest;
import com.apex.scaffold.application.dto.admin.AdminUserDetailResponse;
import com.apex.scaffold.application.dto.admin.AdminUserRolesRequest;
import com.apex.scaffold.application.dto.admin.AdminUserStatusRequest;
import com.apex.scaffold.application.dto.admin.AdminUserSummaryResponse;
import com.apex.scaffold.application.dto.admin.AdminUserUpdateRequest;
import com.apex.scaffold.application.dto.admin.ApiCallLogDTO;
import com.apex.scaffold.application.dto.admin.AuditLogDTO;
import com.apex.scaffold.application.dto.admin.ConfigDTO;
import com.apex.scaffold.application.dto.admin.ConfigRequest;
import com.apex.scaffold.application.dto.admin.DeptDTO;
import com.apex.scaffold.application.dto.admin.DictDataDTO;
import com.apex.scaffold.application.dto.admin.DictDataRequest;
import com.apex.scaffold.application.dto.admin.DictTypeDTO;
import com.apex.scaffold.application.dto.admin.DictTypeRequest;
import com.apex.scaffold.application.dto.admin.JobDTO;
import com.apex.scaffold.application.dto.admin.JobLogDTO;
import com.apex.scaffold.application.dto.admin.JobRequest;
import com.apex.scaffold.application.dto.admin.LoginLogDTO;
import com.apex.scaffold.application.dto.admin.MenuDTO;
import com.apex.scaffold.application.dto.admin.MenuRequest;
import com.apex.scaffold.application.dto.admin.OnlineUserDTO;
import com.apex.scaffold.application.dto.admin.StatusRequest;
import com.apex.scaffold.interfaces.dto.monitor.MonitorBusinessResponse;
import com.apex.scaffold.interfaces.dto.monitor.MonitorGovernanceResponse;
import com.apex.scaffold.interfaces.dto.monitor.MonitorMiddlewareResponse;
import com.apex.scaffold.interfaces.dto.monitor.MonitorOverviewResponse;
import com.apex.scaffold.interfaces.dto.monitor.MonitorSystemResponse;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 函数式接口 OpenAPI 操作静态元数据目录。
 *
 * <p>集中维护按 operationId 索引的请求体模型、查询参数、请求头参数与响应模型映射，
 * 以及文档增强器使用的特殊操作标识常量，供 {@link OpenApiDocumentationCustomizer}
 * 与 {@link OpenApiOauthDocumentation} 共享。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
final class OpenApiOperationMetadata {

    /** 以 JSON 形式接收 DTO 的操作。 */
    static final Map<String, Class<?>> JSON_REQUEST_TYPES = Map.ofEntries(
            Map.<String, Class<?>>entry("authLogin", LoginRequest.class),
            Map.<String, Class<?>>entry("authRefresh", RefreshTokenRequest.class),
            Map.<String, Class<?>>entry("authRegister", RegisterRequest.class),
            Map.<String, Class<?>>entry("bindWechatPhone", WechatBindPhoneRequest.class),
            Map.<String, Class<?>>entry("sendSmsCode", SendSmsRequest.class),
            Map.<String, Class<?>>entry("sendClSmsCode", SendSmsRequest.class),
            Map.<String, Class<?>>entry("bindPhone", WxPhoneRequest.class),
            Map.<String, Class<?>>entry("createRole", RoleRequest.class),
            Map.<String, Class<?>>entry("updateRole", RoleRequest.class),
            Map.<String, Class<?>>entry("createPermission", PermissionRequest.class),
            Map.<String, Class<?>>entry("updatePermission", PermissionRequest.class),
            Map.<String, Class<?>>entry("listUsers", PageRequest.class),
            Map.<String, Class<?>>entry("deleteCurrentUser", AccountDeletionRequest.class),
            Map.<String, Class<?>>entry("adminCreateUser", AdminUserCreateRequest.class),
            Map.<String, Class<?>>entry("adminUpdateUser", AdminUserUpdateRequest.class),
            Map.<String, Class<?>>entry("adminReplaceUserRoles", AdminUserRolesRequest.class),
            Map.<String, Class<?>>entry("adminUpdateUserStatus", AdminUserStatusRequest.class),
            Map.<String, Class<?>>entry("adminCreateMenu", MenuRequest.class),
            Map.<String, Class<?>>entry("adminUpdateMenu", MenuRequest.class),
            Map.<String, Class<?>>entry("adminUpdateMenuStatus", StatusRequest.class),
            Map.<String, Class<?>>entry("adminCreateDictType", DictTypeRequest.class),
            Map.<String, Class<?>>entry("adminUpdateDictType", DictTypeRequest.class),
            Map.<String, Class<?>>entry("adminUpdateDictTypeStatus", StatusRequest.class),
            Map.<String, Class<?>>entry("adminCreateDictData", DictDataRequest.class),
            Map.<String, Class<?>>entry("adminUpdateDictData", DictDataRequest.class),
            Map.<String, Class<?>>entry("adminUpdateDictDataStatus", StatusRequest.class),
            Map.<String, Class<?>>entry("adminCreateConfig", ConfigRequest.class),
            Map.<String, Class<?>>entry("adminUpdateConfig", ConfigRequest.class),
            Map.<String, Class<?>>entry("adminUpdateConfigStatus", StatusRequest.class),
            Map.<String, Class<?>>entry("adminCreateJob", JobRequest.class),
            Map.<String, Class<?>>entry("adminUpdateJob", JobRequest.class),
            Map.<String, Class<?>>entry("adminUpdateJobStatus", StatusRequest.class),
            Map.<String, Class<?>>entry("adminCreateDept", DeptDTO.class),
            Map.<String, Class<?>>entry("adminUpdateDept", DeptDTO.class));

    /** 操作对应的查询参数定义，key 为 operationId，value 为该操作支持的查询参数列表。 */
    static final Map<String, List<QueryParameter>> QUERY_PARAMETERS = queryParameters();

    /** 操作对应的请求头参数定义，key 为 operationId，value 为该操作需要声明的请求头参数。 */
    static final Map<String, List<HeaderParameter>> HEADER_PARAMETERS = Map.ofEntries(Map.entry(
            "deleteCurrentUser", List.of(new HeaderParameter("Idempotency-Key", "可选，客户端重试应复用同一值；不可跨账号复用", false))));

    /** 操作对应的成功响应 data 数据类型。 */
    static final Map<String, Class<?>> RESPONSE_TYPES = Map.ofEntries(
            // 认证与授权
            Map.<String, Class<?>>entry("authLogin", LoginResponse.class),
            Map.<String, Class<?>>entry("authRegister", LoginResponse.class),
            Map.<String, Class<?>>entry("bindWechatPhone", LoginResponse.class),
            Map.<String, Class<?>>entry("authRefresh", LoginResponse.class),
            Map.<String, Class<?>>entry("oauth2Revoke", String.class),
            Map.<String, Class<?>>entry("oauth2Consent", String.class),
            Map.<String, Class<?>>entry("oauth2RevokeConsent", String.class),
            Map.<String, Class<?>>entry("validateMobile", MobileValidateResponse.class),
            Map.<String, Class<?>>entry("getMyRoles", RoleDTO.class),
            Map.<String, Class<?>>entry("getAllRoles", RoleDTO.class),
            Map.<String, Class<?>>entry("createRole", RoleDTO.class),
            Map.<String, Class<?>>entry("updateRole", RoleDTO.class),
            Map.<String, Class<?>>entry("getMyPermissions", PermissionDTO.class),
            Map.<String, Class<?>>entry("getAllPermissions", PermissionDTO.class),
            Map.<String, Class<?>>entry("createPermission", PermissionDTO.class),
            Map.<String, Class<?>>entry("updatePermission", PermissionDTO.class),
            // 用户与个人资料
            Map.<String, Class<?>>entry("getCurrentUserInfo", UserDTO.class),
            Map.<String, Class<?>>entry("getUserById", UserDTO.class),
            Map.<String, Class<?>>entry("listUsers", PageResponse.class),
            // 后台用户管理
            Map.<String, Class<?>>entry("adminCreateUser", AdminUserDetailResponse.class),
            Map.<String, Class<?>>entry("adminListUsers", AdminUserSummaryResponse.class),
            Map.<String, Class<?>>entry("adminGetUser", AdminUserDetailResponse.class),
            Map.<String, Class<?>>entry("adminUpdateUser", AdminUserDetailResponse.class),
            Map.<String, Class<?>>entry("adminReplaceUserRoles", AdminUserDetailResponse.class),
            Map.<String, Class<?>>entry("adminUpdateUserStatus", AdminUserDetailResponse.class),
            Map.<String, Class<?>>entry("adminListStaffRoles", AdminRoleResponse.class),
            Map.<String, Class<?>>entry("adminListMenus", MenuDTO.class),
            Map.<String, Class<?>>entry("adminGetMenu", MenuDTO.class),
            Map.<String, Class<?>>entry("adminCreateMenu", MenuDTO.class),
            Map.<String, Class<?>>entry("adminUpdateMenu", MenuDTO.class),
            Map.<String, Class<?>>entry("adminUpdateMenuStatus", MenuDTO.class),
            Map.<String, Class<?>>entry("adminListDictTypes", DictTypeDTO.class),
            Map.<String, Class<?>>entry("adminGetDictType", DictTypeDTO.class),
            Map.<String, Class<?>>entry("adminCreateDictType", DictTypeDTO.class),
            Map.<String, Class<?>>entry("adminUpdateDictType", DictTypeDTO.class),
            Map.<String, Class<?>>entry("adminListDictData", DictDataDTO.class),
            Map.<String, Class<?>>entry("adminGetDictData", DictDataDTO.class),
            Map.<String, Class<?>>entry("adminCreateDictData", DictDataDTO.class),
            Map.<String, Class<?>>entry("adminUpdateDictData", DictDataDTO.class),
            Map.<String, Class<?>>entry("adminListConfigs", ConfigDTO.class),
            Map.<String, Class<?>>entry("adminGetConfig", ConfigDTO.class),
            Map.<String, Class<?>>entry("adminCreateConfig", ConfigDTO.class),
            Map.<String, Class<?>>entry("adminUpdateConfig", ConfigDTO.class),
            Map.<String, Class<?>>entry("adminListJobs", JobDTO.class),
            Map.<String, Class<?>>entry("adminGetJob", JobDTO.class),
            Map.<String, Class<?>>entry("adminCreateJob", JobDTO.class),
            Map.<String, Class<?>>entry("adminUpdateJob", JobDTO.class),
            Map.<String, Class<?>>entry("adminListJobLogs", JobLogDTO.class),
            Map.<String, Class<?>>entry("adminListLoginLogs", LoginLogDTO.class),
            Map.<String, Class<?>>entry("adminListAuditLogs", AuditLogDTO.class),
            Map.<String, Class<?>>entry("adminListApiCallLogs", ApiCallLogDTO.class),
            Map.<String, Class<?>>entry("adminListOnlineUsers", OnlineUserDTO.class),
            Map.<String, Class<?>>entry("adminListDepts", DeptDTO.class),
            Map.<String, Class<?>>entry("adminGetDept", DeptDTO.class),
            Map.<String, Class<?>>entry("adminCreateDept", DeptDTO.class),
            Map.<String, Class<?>>entry("adminUpdateDept", DeptDTO.class),
            Map.<String, Class<?>>entry("monitorOverview", MonitorOverviewResponse.class),
            Map.<String, Class<?>>entry("monitorSystem", MonitorSystemResponse.class),
            Map.<String, Class<?>>entry("monitorMiddleware", MonitorMiddlewareResponse.class),
            Map.<String, Class<?>>entry("monitorGovernance", MonitorGovernanceResponse.class),
            Map.<String, Class<?>>entry("monitorBusiness", MonitorBusinessResponse.class));

    /** 响应 data 为列表类型的操作。 */
    static final Set<String> LIST_RESPONSE_TYPES = Set.of(
            "getMyRoles",
            "getAllRoles",
            "getMyPermissions",
            "getAllPermissions",
            "listUsers",
            "adminListMenus",
            "adminListDictTypes",
            "adminListDictData",
            "adminListConfigs",
            "adminListJobs",
            "adminListJobLogs",
            "adminListLoginLogs",
            "adminListAuditLogs",
            "adminListApiCallLogs",
            "adminListOnlineUsers",
            "adminListDepts");

    /** 特殊操作 ID 常量 */
    static final String OP_ID_VALIDATE_MOBILE = "validateMobile";

    static final String OP_ID_STREAM_NOTIFICATIONS = "streamNotifications";
    static final String OP_ID_AUTH_LOGIN = "authLogin";
    static final String OP_ID_DELETE_CURRENT_USER = "deleteCurrentUser";
    static final String OP_ID_SEND_ACCOUNT_DELETION_CODE = "sendAccountDeletionCode";

    /** 发起社交登录的操作标识。 */
    static final String OP_ID_INITIATE_SOCIAL_LOGIN = "initiateSocialLogin";

    static final String OP_ID_INITIATE_OIDC_LOGIN = "initiateOidcLogin";
    static final String OP_ID_OAUTH2_AUTHORIZE = "oauth2Authorize";
    static final String OP_ID_OAUTH2_TOKEN = "oauth2Token";
    static final String OP_ID_OAUTH2_INTROSPECT = "oauth2Introspect";
    static final String OP_ID_OAUTH2_DISCOVERY = "oauth2Discovery";

    /** 统一搜索的操作标识。 */
    static final String OP_ID_UNIFIED_SEARCH = "unifiedSearch";

    /** 重建搜索索引的操作标识。 */
    static final String OP_ID_REBUILD_SEARCH_INDEX = "rebuildSearchIndex";

    /** 处理单点登录回调的操作标识。 */
    static final String OP_ID_HANDLE_SSO_CALLBACK = "handleSsoCallback";

    /** 同步 Keycloak 用户的操作标识。 */
    static final String OP_ID_SYNC_KEYCLOAK_USER = "syncKeycloakUser";

    /** 禁止外部实例化元数据目录。 */
    private OpenApiOperationMetadata() {}

    /**
     * 创建查询参数目录。
     *
     * @return 操作 ID 到查询参数列表的映射
     */
    private static Map<String, List<QueryParameter>> queryParameters() {
        Map<String, List<QueryParameter>> parameters = new LinkedHashMap<>();
        parameters.put(
                "adminListUsers",
                List.of(
                        integerQuery("page", "页码", false, 1, 1, null),
                        integerQuery("size", "每页数量", false, 30, 1, 200),
                        stringQuery("keyword", "检索关键字（昵称/手机号等）", false, null, List.of()),
                        stringQuery("status", "用户状态过滤", false, null, List.of())));
        return Map.copyOf(parameters);
    }

    /**
     * 创建字符串查询参数定义，用于声明 API 接口的字符串类型 Query String 参数。
     *
     * @param name         参数名
     * @param description  参数描述
     * @param required     是否必填
     * @param defaultValue 默认值（可选）
     * @param values       枚举值列表（可选）
     * @return 查询参数定义
     */
    static QueryParameter stringQuery(
            String name, String description, boolean required, String defaultValue, List<String> values) {
        StringSchema schema = new StringSchema();
        schema.setDescription(description);
        if (defaultValue != null) {
            schema.setDefault(defaultValue);
        }
        if (!values.isEmpty()) {
            schema.setEnum(values);
        }
        return new QueryParameter(name, description, required, schema);
    }

    /**
     * 创建整数查询参数定义，支持 int32 格式和可选的最小/最大值约束。
     *
     * @param name         参数名
     * @param description  参数描述
     * @param required     是否必填
     * @param defaultValue 默认值（可选）
     * @param minimum      最小值（可选）
     * @param maximum      最大值（可选）
     * @return 查询参数定义
     */
    static QueryParameter integerQuery(
            String name, String description, boolean required, Integer defaultValue, Integer minimum, Integer maximum) {
        IntegerSchema schema = new IntegerSchema();
        schema.setFormat("int32");
        schema.setDescription(description);
        if (defaultValue != null) {
            schema.setDefault(defaultValue);
        }
        if (minimum != null) {
            schema.setMinimum(java.math.BigDecimal.valueOf(minimum));
        }
        if (maximum != null) {
            schema.setMaximum(java.math.BigDecimal.valueOf(maximum));
        }
        return new QueryParameter(name, description, required, schema);
    }

    /**
     * 创建长整数查询参数定义，使用 int64 格式，最小值为 1。
     *
     * @param name        参数名
     * @param description 参数描述
     * @param required    是否必填
     * @return 查询参数定义
     */
    static QueryParameter integer64Query(String name, String description, boolean required) {
        return new QueryParameter(
                name, description, required, new IntegerSchema().format("int64").minimum(java.math.BigDecimal.ONE));
    }

    /**
     * 查询参数定义，用于在 OpenAPI 文档中声明 Query String 参数的名称、类型和约束。
     *
     * @param name 查询参数名
     * @param description 参数说明
     * @param required 是否必填
     * @param schema 参数的类型声明
     */
    record QueryParameter(String name, String description, boolean required, Schema<?> schema) {

        /**
         * 转换为 OpenAPI 参数。
         *
         * @return OpenAPI 查询参数
         */
        Parameter toOpenApiParameter() {
            return new Parameter()
                    .name(name)
                    .in("query")
                    .required(required)
                    .description(description)
                    .schema(schema);
        }
    }

    /**
     * 请求头参数定义，用于在 OpenAPI 文档中声明自定义 HTTP Header 参数。
     *
     * @param name 请求头名称
     * @param description 参数说明
     * @param required 是否必填
     */
    record HeaderParameter(String name, String description, boolean required) {

        /**
         * 转换为 OpenAPI 参数。
         *
         * @return OpenAPI 请求头参数
         */
        Parameter toOpenApiParameter() {
            return new Parameter()
                    .name(name)
                    .in("header")
                    .required(required)
                    .description(description)
                    .schema(new StringSchema().minLength(1));
        }
    }
}
