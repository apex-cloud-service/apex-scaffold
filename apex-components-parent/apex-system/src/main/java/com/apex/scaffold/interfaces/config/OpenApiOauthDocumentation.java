package com.apex.scaffold.interfaces.config;

import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.BooleanSchema;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 函数式接口 OAuth2 协议端点的 OpenAPI 文档辅助。
 *
 * <p>负责构造 OAuth2 表单请求模型，并为授权、令牌颁发、内省、撤销与发现文档等
 * 原生协议端点补充不带业务包装的响应声明。所有方法均为无状态静态方法。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
final class OpenApiOauthDocumentation {

    /** 禁止外部实例化文档辅助类。 */
    private OpenApiOauthDocumentation() {}

    /**
     * 按 Handler 实际读取字段构造 OAuth2 表单。
     *
     * @param operationId 操作唯一标识
     * @return OAuth2 表单模型；非表单操作或标识为空时返回 {@code null}
     */
    static Schema<?> oauthFormSchema(String operationId) {
        if (operationId == null) {
            return null;
        }
        return switch (operationId) {
            case "oauth2Token" -> {
                StringSchema grantType = new StringSchema();
                grantType.setEnum(List.of("authorization_code", "client_credentials", "password", "refresh_token"));
                Map<String, Schema<?>> properties = new LinkedHashMap<>();
                properties.put("grant_type", grantType);
                properties.put("client_id", new StringSchema().description("客户端标识"));
                properties.put("client_secret", new StringSchema().description("客户端密钥"));
                properties.put("code", new StringSchema().description("authorization_code 模式的授权码"));
                properties.put("redirect_uri", new StringSchema().description("authorization_code 模式的回调地址"));
                properties.put("code_verifier", new StringSchema().description("PKCE 校验值"));
                properties.put("username", new StringSchema().description("password 模式用户名"));
                properties.put("password", new StringSchema().description("password 模式密码"));
                properties.put("refresh_token", new StringSchema().description("refresh_token 模式刷新令牌"));
                properties.put("scope", new StringSchema().description("client_credentials/password 模式作用域"));
                yield OpenApiSchemaSupport.objectSchema(properties, Set.of("grant_type"));
            }
            case "oauth2Revoke" ->
                OpenApiSchemaSupport.objectSchema(
                        Map.of("token", new StringSchema(), "client_id", new StringSchema()),
                        Set.of("token", "client_id"));
            case "oauth2Introspect" ->
                OpenApiSchemaSupport.objectSchema(Map.of("token", new StringSchema()), Set.of("token"));
            case "oauth2Consent" -> {
                StringSchema approved = new StringSchema();
                approved.setEnum(List.of("true", "false"));
                yield OpenApiSchemaSupport.objectSchema(
                        Map.of("client_id", new StringSchema(), "scope", new StringSchema(), "approved", approved),
                        Set.of("client_id", "approved"));
            }
            case "oauth2RevokeConsent" ->
                OpenApiSchemaSupport.objectSchema(Map.of("client_id", new StringSchema()), Set.of("client_id"));
            default -> null;
        };
    }

    /**
     * 仅对原生 OAuth2 响应应用协议模型，保留撤销及同意端点的 Result 契约。
     *
     * @param operationId 操作唯一标识
     * @param operation OpenAPI 操作
     * @return 已应用原生协议响应模型时返回 {@code true}，否则返回 {@code false}
     */
    static boolean addOauthResponses(String operationId, io.swagger.v3.oas.models.Operation operation) {
        if (operationId == null) {
            return false;
        }
        ApiResponses responses = operation.getResponses();
        if (OpenApiOperationMetadata.OP_ID_INITIATE_OIDC_LOGIN.equals(operationId)
                || OpenApiOperationMetadata.OP_ID_INITIATE_SOCIAL_LOGIN.equals(operationId)) {
            responses.remove("200");
            responses.remove("302");
            responses.addApiResponse(
                    "307",
                    new ApiResponse()
                            .description("重定向到 OAuth2 提供商登录页面")
                            .addHeaderObject(
                                    "Location",
                                    new io.swagger.v3.oas.models.headers.Header().schema(new StringSchema())));
            if (OpenApiOperationMetadata.OP_ID_INITIATE_SOCIAL_LOGIN.equals(operationId)) {
                OpenApiSchemaSupport.addErrorResponse(responses, "400", "不支持的社交登录提供商");
            }
            return true;
        }
        if (OpenApiOperationMetadata.OP_ID_OAUTH2_AUTHORIZE.equals(operationId)) {
            responses.remove("200");
            responses.remove("302");
            responses.addApiResponse(
                    "307",
                    new ApiResponse()
                            .description("重定向到客户端，携带 code/state 或 error/error_description/state")
                            .addHeaderObject(
                                    "Location",
                                    new io.swagger.v3.oas.models.headers.Header().schema(new StringSchema())));
            OpenApiSchemaSupport.addErrorResponse(responses, "400", "缺少 client_id 或 redirect_uri 时返回 Result 错误");
            return true;
        }
        if (OpenApiOperationMetadata.OP_ID_OAUTH2_TOKEN.equals(operationId)) {
            addOauthTokenResponses(responses);
            return true;
        }
        if (OpenApiOperationMetadata.OP_ID_OAUTH2_INTROSPECT.equals(operationId)) {
            addOauthIntrospectionResponses(responses);
            return true;
        }
        if (OpenApiOperationMetadata.OP_ID_OAUTH2_DISCOVERY.equals(operationId)) {
            addOauthDiscoveryResponse(responses);
            return true;
        }
        return false;
    }

    /**
     * 补充令牌颁发成功及参数、授权或客户端认证失败的原生响应。
     *
     * @param responses 操作响应集合
     */
    private static void addOauthTokenResponses(ApiResponses responses) {
        responses.remove("401");
        responses.addApiResponse(
                "200",
                OpenApiSchemaSupport.jsonResponse(
                        "令牌颁发成功",
                        OpenApiSchemaSupport.objectSchema(
                                Map.of(
                                        "access_token",
                                        new StringSchema(),
                                        "token_type",
                                        new StringSchema(),
                                        "expires_in",
                                        new IntegerSchema().format("int64"),
                                        "refresh_token",
                                        new StringSchema().nullable(true),
                                        "scope",
                                        new StringSchema().nullable(true)),
                                Set.of("access_token", "token_type", "expires_in", "refresh_token", "scope"))));
        responses.addApiResponse(
                "400",
                OpenApiSchemaSupport.jsonResponse(
                        "参数、授权或客户端认证失败均返回 HTTP 400",
                        OpenApiSchemaSupport.objectSchema(
                                Map.of("error", new StringSchema(), "error_description", new StringSchema()),
                                Set.of("error", "error_description"))));
    }

    /**
     * 补充令牌内省元数据及缺少令牌时的错误响应。
     *
     * @param responses 操作响应集合
     */
    private static void addOauthIntrospectionResponses(ApiResponses responses) {
        responses.addApiResponse(
                "200",
                OpenApiSchemaSupport.jsonResponse(
                        "令牌元数据；无效令牌仅返回 active=false",
                        OpenApiSchemaSupport.objectSchema(
                                Map.of(
                                        "active",
                                        new BooleanSchema(),
                                        "client_id",
                                        new StringSchema(),
                                        "user_id",
                                        new StringSchema().nullable(true),
                                        "scope",
                                        new StringSchema().nullable(true),
                                        "exp",
                                        new IntegerSchema().format("int64")),
                                Set.of("active"))));
        OpenApiSchemaSupport.addErrorResponse(responses, "400", "缺少 token，返回 Result 错误");
    }

    /**
     * 补充授权服务器发现文档的端点和能力元数据响应。
     *
     * @param responses 操作响应集合
     */
    private static void addOauthDiscoveryResponse(ApiResponses responses) {
        ObjectSchema metadata = new ObjectSchema();
        for (String field : List.of(
                "issuer",
                "authorization_endpoint",
                "token_endpoint",
                "jwks_uri",
                "revocation_endpoint",
                "introspection_endpoint")) {
            metadata.addProperty(field, new StringSchema());
        }
        for (String field : List.of(
                "token_endpoint_auth_methods_supported",
                "response_types_supported",
                "grant_types_supported",
                "revocation_endpoint_auth_methods_supported",
                "introspection_endpoint_auth_methods_supported",
                "code_challenge_methods_supported",
                "scopes_supported")) {
            metadata.addProperty(field, new ArraySchema().items(new StringSchema()));
        }
        responses.addApiResponse("200", OpenApiSchemaSupport.jsonResponse("OAuth2 授权服务器元数据", metadata));
    }
}
