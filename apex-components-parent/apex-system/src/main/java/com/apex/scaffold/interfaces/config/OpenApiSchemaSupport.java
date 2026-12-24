package com.apex.scaffold.interfaces.config;

import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

/**
 * 函数式接口 OpenAPI 文档 Schema 构造辅助。
 *
 * <p>集中提供统一响应组件引用、对象模型构造、原生 JSON 响应及错误响应补充等
 * 无业务状态的基础操作，供 {@link OpenApiDocumentationCustomizer} 与
 * {@link OpenApiOauthDocumentation} 共同复用。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
final class OpenApiSchemaSupport {

    /** OpenAPI 统一成功响应组件名称，用于所有接口成功响应引用的公共 schema。 */
    static final String SUCCESS_SCHEMA = "ApiSuccessResponse";

    /** OpenAPI 统一错误响应组件名称，用于所有接口错误响应引用的公共 schema。 */
    static final String ERROR_SCHEMA = "ApiErrorResponse";

    /** 禁止外部实例化辅助类。 */
    private OpenApiSchemaSupport() {}

    /**
     * 构造对象 Schema。
     *
     * @param properties 属性定义
     * @param required 必填属性
     * @return 对象 Schema
     */
    static ObjectSchema objectSchema(Map<String, Schema<?>> properties, Set<String> required) {
        ObjectSchema schema = new ObjectSchema();
        properties.forEach(schema::addProperty);
        schema.setRequired(new ArrayList<>(required));
        return schema;
    }

    /**
     * 构造带说明的必填字符串字段。
     *
     * @param description 字段说明
     * @return 字符串 Schema
     */
    static StringSchema requiredString(String description) {
        StringSchema schema = new StringSchema();
        schema.setDescription(description);
        schema.setMinLength(1);
        return schema;
    }

    /**
     * 构造组件引用 Schema。
     *
     * @param name 组件名称
     * @return 引用 Schema
     */
    static Schema<?> schemaReference(String name) {
        return new Schema<>().$ref("#/components/schemas/" + name);
    }

    /**
     * 构造原生 JSON 响应，不添加业务包装。
     *
     * @param description 响应说明
     * @param schema 响应模型
     * @return 原生 JSON 响应声明
     */
    static ApiResponse jsonResponse(String description, Schema<?> schema) {
        return new ApiResponse()
                .description(description)
                .content(new Content().addMediaType("application/json", new MediaType().schema(schema)));
    }

    /**
     * 判断 Schema 是否为缺少具体泛型信息的 {@code Result}。
     *
     * @param schema 待检查 Schema
     * @return 是裸 {@code Result} 时返回 {@code true}
     */
    static boolean isGenericResultSchema(Schema<?> schema) {
        String reference = schema.get$ref();
        return reference != null && reference.endsWith("/Result");
    }

    /**
     * 增加带统一 JSON 结构的错误响应。
     *
     * @param responses 响应集合
     * @param status HTTP 状态码
     * @param description 响应说明
     */
    static void addErrorResponse(ApiResponses responses, String status, String description) {
        ApiResponse response = responses.computeIfAbsent(status, ignored -> new ApiResponse().description(description));
        if (response.getDescription() == null || response.getDescription().isBlank()) {
            response.setDescription(description);
        }
        ensureContent(response, "application/json", schemaReference(ERROR_SCHEMA));
        MediaType json = response.getContent().get("application/json");
        if (isGenericResultSchema(json.getSchema())) {
            json.setSchema(schemaReference(ERROR_SCHEMA));
        }
    }

    /**
     * 确保响应声明指定媒体类型及 Schema。
     *
     * @param response 响应声明
     * @param contentType 媒体类型
     * @param schema 响应模型
     */
    static void ensureContent(ApiResponse response, String contentType, Schema<?> schema) {
        Content content = response.getContent() == null ? new Content() : response.getContent();
        response.setContent(content);
        MediaType mediaType = content.computeIfAbsent(contentType, ignored -> new MediaType());
        if (mediaType.getSchema() == null) {
            mediaType.setSchema(schema);
        }
    }
}
