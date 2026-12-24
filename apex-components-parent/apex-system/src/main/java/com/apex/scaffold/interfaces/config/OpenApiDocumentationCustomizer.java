package com.apex.scaffold.interfaces.config;

import com.apex.scaffold.application.dto.search.SearchResultDTO;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.converter.ResolvedSchema;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.ComposedSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.ParameterizedTypeReference;

/**
 * 函数式接口 OpenAPI 文档增强器。
 *
 * <p>函数式 WebFlux Handler 对外只暴露 {@code ServerRequest} 和 {@code ServerResponse}，
 * SpringDoc 无法像控制器方法一样自动推断业务 DTO。本增强器集中维护请求模型和查询参数，
 * 并为所有接口补充统一响应结构、媒体类型、示例及错误响应。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
final class OpenApiDocumentationCustomizer {

    /** 路径模板变量匹配表达式，用于提取路径中的 {variableName} 形式的变量。 */
    private static final Pattern PATH_VARIABLE = Pattern.compile("\\{([^}/]+)}");

    /** 使用 202 表示已受理异步处理的操作。 */
    private static final Set<String> ASYNC_ACCEPTED_OPERATION_IDS = Set.of("deleteCurrentUser");

    /** 匿名访问路径判断器，用于确定哪些接口无需 Bearer Token 鉴权。 */
    private final Predicate<String> publicPath;

    /** 按固定顺序执行的操作文档贡献器链，依次对每个操作应用自定义增强逻辑。 */
    private final List<OpenApiOperationContributor> contributors;

    /**
     * 创建文档增强器。
     *
     * @param publicPath 匿名访问路径判断器
     */
    OpenApiDocumentationCustomizer(Predicate<String> publicPath) {
        this.publicPath = publicPath;
        this.contributors = List.of(
                context -> {
                    enrichDescription(context.operation());
                    addPathParameters(context.path(), context.operation());
                },
                context -> {
                    if (context.operationId() != null && !context.operationId().isBlank()) {
                        addQueryParameters(context.operationId(), context.operation());
                        addHeaderParameters(context.operationId(), context.operation());
                        addRequestBody(context.operationId(), context.operation(), context.components());
                    }
                },
                context -> addResponses(
                        context.operationId(), context.operation(), context.publicPath(), context.components()));
    }

    /**
     * 增强完整 OpenAPI 文档。
     *
     * @param openApi SpringDoc 已生成的 OpenAPI 文档
     */
    void customise(OpenAPI openApi) {
        if (openApi == null || openApi.getPaths() == null) {
            return;
        }
        Components components = openApi.getComponents() == null ? new Components() : openApi.getComponents();
        openApi.setComponents(components);
        registerResponseSchemas(components);

        openApi.getPaths()
                .forEach((path, pathItem) -> pathItem.readOperations().forEach(operation -> {
                    OpenApiOperationContext context = new OpenApiOperationContext(
                            path,
                            "/oauth2/authorize".equals(path) ? "oauth2Authorize" : operation.getOperationId(),
                            operation,
                            components,
                            publicPath.test(path));
                    contributors.forEach(contributor -> contributor.contribute(context));
                }));
    }

    /**
     * 注册统一成功与错误响应模型。
     *
     * @param components OpenAPI 组件容器
     */
    private void registerResponseSchemas(Components components) {
        components.addSchemas(OpenApiSchemaSupport.SUCCESS_SCHEMA, resultSchema("业务数据；具体字段见接口成功响应模型", false));
        components.addSchemas(OpenApiSchemaSupport.ERROR_SCHEMA, resultSchema("错误详情或空值", true));
    }

    /**
     * 构造统一响应模型。
     *
     * @param dataDescription data 字段说明
     * @param error 是否为错误响应
     * @return 响应对象 Schema
     */
    private ObjectSchema resultSchema(String dataDescription, boolean error) {
        ObjectSchema schema = new ObjectSchema();
        schema.setDescription(error ? "统一错误响应" : "统一成功响应");
        schema.addProperty(
                "code", new IntegerSchema().format("int32").description("业务状态码").example(error ? 400 : 0));
        schema.addProperty("msg", new StringSchema().description("面向调用方的结果说明").example(error ? "请求参数不正确" : "操作成功"));
        schema.addProperty(
                "data", new ObjectSchema().description(dataDescription).nullable(true));
        schema.addProperty(
                "traceId", new StringSchema().description("链路追踪 ID，反馈问题时请一并提供").example("01JAZ8Y7N2M4P6Q8R0STUVWX12"));
        return schema;
    }

    /**
     * 补充便于阅读的操作说明。
     *
     * @param operation OpenAPI 操作
     */
    private void enrichDescription(io.swagger.v3.oas.models.Operation operation) {
        if (operation.getDescription() == null || operation.getDescription().isBlank()) {
            String summary =
                    operation.getSummary() == null || operation.getSummary().isBlank()
                            ? "执行该接口"
                            : operation.getSummary();
            operation.setDescription(summary + "。成功响应包含业务状态码、提示信息、业务数据和 traceId；出现问题时可使用 traceId 定位请求链路。");
        }
    }

    /**
     * 根据 URI 模板自动补齐路径参数。
     *
     * @param path 接口路径
     * @param operation OpenAPI 操作
     */
    private void addPathParameters(String path, io.swagger.v3.oas.models.Operation operation) {
        Matcher matcher = PATH_VARIABLE.matcher(path);
        while (matcher.find()) {
            String name = matcher.group(1);
            Schema<?> schema = pathParameterSchema(name);
            Parameter parameter = findParameter(operation, name, "path");
            if (parameter == null) {
                parameter = new Parameter().name(name).in("path");
                operation.addParametersItem(parameter);
            }
            parameter.setRequired(true);
            parameter.setSchema(schema);
            if (parameter.getDescription() == null || parameter.getDescription().isBlank()) {
                parameter.setDescription(humanizeParameter(name));
            }
        }
    }

    /**
     * 根据路径参数语义补齐稳定类型，避免把追踪 ID 误判为数字。
     *
     * @param name 路径变量名
     * @return 路径参数 schema
     */
    private Schema<?> pathParameterSchema(String name) {
        return switch (name) {
            case "userId", "roleId", "id" -> new IntegerSchema().format("int64").minimum(java.math.BigDecimal.ONE);
            default -> new StringSchema();
        };
    }

    /**
     * 补齐 Handler 实际读取的查询参数。
     *
     * @param operationId 操作唯一标识
     * @param operation OpenAPI 操作
     */
    private void addQueryParameters(String operationId, io.swagger.v3.oas.models.Operation operation) {
        List<OpenApiOperationMetadata.QueryParameter> definitions = "oauth2Authorize".equals(operationId)
                ? List.of(
                        OpenApiOperationMetadata.stringQuery(
                                "response_type", "授权响应类型，仅支持 code", true, null, List.of("code")),
                        OpenApiOperationMetadata.stringQuery("client_id", "客户端标识", true, null, List.of()),
                        OpenApiOperationMetadata.stringQuery("redirect_uri", "客户端回调地址", true, null, List.of()),
                        OpenApiOperationMetadata.stringQuery("scope", "请求作用域", false, null, List.of()),
                        OpenApiOperationMetadata.stringQuery("state", "客户端状态值，重定向时原样返回", false, null, List.of()),
                        OpenApiOperationMetadata.stringQuery("code_challenge", "PKCE 挑战值", false, null, List.of()),
                        OpenApiOperationMetadata.stringQuery(
                                "code_challenge_method", "PKCE 挑战方法", false, null, List.of()))
                : OpenApiOperationMetadata.QUERY_PARAMETERS.getOrDefault(operationId, List.of());
        for (OpenApiOperationMetadata.QueryParameter definition : definitions) {
            Parameter parameter = findParameter(operation, definition.name(), "query");
            if (parameter == null) {
                operation.addParametersItem(definition.toOpenApiParameter());
                continue;
            }
            parameter.setRequired(definition.required());
            parameter.setSchema(definition.schema());
            if (parameter.getDescription() == null || parameter.getDescription().isBlank()) {
                parameter.setDescription(definition.description());
            }
        }
    }

    /**
     * 补齐 Handler 实际读取的请求头参数。
     *
     * @param operationId 操作唯一标识
     * @param operation OpenAPI 操作
     */
    private void addHeaderParameters(String operationId, io.swagger.v3.oas.models.Operation operation) {
        for (OpenApiOperationMetadata.HeaderParameter definition :
                OpenApiOperationMetadata.HEADER_PARAMETERS.getOrDefault(operationId, List.of())) {
            if (findParameter(operation, definition.name(), "header") == null) {
                operation.addParametersItem(definition.toOpenApiParameter());
            }
        }
    }

    /**
     * 补齐 JSON、表单及结构化自由对象请求体。
     *
     * @param operationId 操作唯一标识
     * @param operation OpenAPI 操作
     * @param components OpenAPI 组件容器
     */
    private void addRequestBody(
            String operationId, io.swagger.v3.oas.models.Operation operation, Components components) {
        Schema<?> oauthForm = OpenApiOauthDocumentation.oauthFormSchema(operationId);
        if (oauthForm != null) {
            operation.setRequestBody(requestBody(
                    "OAuth2 表单参数；令牌模式专属字段仅在对应 grant_type 下必填", "application/x-www-form-urlencoded", oauthForm));
            return;
        }
        if (hasValidRequestBodySchema(operation.getRequestBody())) {
            ensureRequestBodyDescription(operation.getRequestBody());
            return;
        }
        Class<?> requestType = OpenApiOperationMetadata.JSON_REQUEST_TYPES.get(operationId);
        if (requestType != null) {
            operation.setRequestBody(
                    requestBody("JSON 请求参数", "application/json", resolveSchema(requestType, components)));
            return;
        }
        Schema<?> schema = specialRequestSchema(operationId);
        if (schema != null) {
            operation.setRequestBody(requestBody("JSON 请求参数", "application/json", schema));
            return;
        }
        if (OpenApiOperationMetadata.OP_ID_VALIDATE_MOBILE.equals(operationId)) {
            operation.setRequestBody(requestBody(
                    "本机号校验表单",
                    "application/x-www-form-urlencoded",
                    OpenApiSchemaSupport.objectSchema(
                            Map.of(
                                    "token", OpenApiSchemaSupport.requiredString("运营商认证 SDK 返回的一次性令牌"),
                                    "mobile", OpenApiSchemaSupport.requiredString("待校验手机号"),
                                    "outId", new StringSchema().description("调用方业务流水号")),
                            Set.of("token", "mobile"))));
        }
    }

    /**
     * 构造少量无专用 DTO 的请求模型。
     *
     * @param operationId 操作唯一标识
     * @return 请求 Schema；无需补充时返回 {@code null}
     */
    private Schema<?> specialRequestSchema(String operationId) {
        return switch (operationId) {
            case "deleteCurrentUser" -> {
                StringSchema code = new StringSchema();
                code.setDescription("注销二次验证短信验证码，6 位数字；验证码错误或过期返回 400");
                code.setExample("123456");
                code.setMinLength(6);
                code.setMaxLength(6);
                code.setPattern("\\d{6}");
                yield OpenApiSchemaSupport.objectSchema(Map.of("code", code), Set.of("code"));
            }
            case "authLogin" -> {
                yield new ComposedSchema()
                        .oneOf(List.of(
                                loginVariantSchema(
                                        "WX_CODE",
                                        "微信授权码登录：需提供微信授权码 code",
                                        Map.of(
                                                "code",
                                                OpenApiSchemaSupport.requiredString("微信授权码（code），用户同意授权后微信返回，有效期5分钟")),
                                        Set.of("code")),
                                loginVariantSchema(
                                        "WX_PHONE",
                                        "微信一键登录（手机号）：需提供手机号授权凭证 phoneCode",
                                        Map.of(
                                                "phoneCode",
                                                OpenApiSchemaSupport.requiredString(
                                                        "手机号授权凭证（phoneCode），App端通过微信SDK获取")),
                                        Set.of("phoneCode")),
                                loginVariantSchema(
                                        "WX_SMS",
                                        "微信短信验证码登录：需提供手机号和短信验证码",
                                        Map.of(
                                                "phone", OpenApiSchemaSupport.requiredString("手机号码"),
                                                "smsCode", OpenApiSchemaSupport.requiredString("短信验证码，6位数字")),
                                        Set.of("phone", "smsCode")),
                                clPhoneLoginSchema(),
                                loginVariantSchema(
                                        "CL_SMS",
                                        "创蓝短信验证码登录：需提供手机号和短信验证码",
                                        Map.of(
                                                "phone", OpenApiSchemaSupport.requiredString("手机号码"),
                                                "smsCode", OpenApiSchemaSupport.requiredString("短信验证码，6位数字")),
                                        Set.of("phone", "smsCode"))))
                        .description("统一登录接口。根据 loginType 字段选择对应的登录参数组合：\n"
                                + "WX_CODE — 微信授权码登录\n"
                                + "WX_PHONE — 微信一键登录\n"
                                + "WX_SMS — 微信短信验证码登录\n"
                                + "CL_PHONE — 创蓝一键登录（闪验）\n"
                                + "CL_SMS — 创蓝短信验证码登录");
            }
            default -> null;
        };
    }

    /**
     * 构造单个登录类型的 Schema 变体，用于 {@code authLogin} 的 {@code oneOf}。
     *
     * @param loginType 登录类型枚举值，如 WX_CODE、WX_SMS
     * @param description 该登录类型的说明
     * @param typeSpecificFields 该登录类型特有的字段
     * @param typeSpecificRequired 该登录类型必填的字段（loginType 自动加入）
     * @return 包含 loginType 枚举 + 特有字段 + 公共可选字段的 Schema
     */
    private ObjectSchema loginVariantSchema(
            String loginType,
            String description,
            Map<String, Schema<?>> typeSpecificFields,
            Set<String> typeSpecificRequired) {
        Map<String, Schema<?>> allFields = new LinkedHashMap<>();
        allFields.put("loginType", new StringSchema().addEnumItem(loginType)._default(loginType));
        allFields.putAll(typeSpecificFields);
        allFields.put("scene", new StringSchema().description("场景标识，用于统计用户来源"));
        allFields.put("deviceId", new StringSchema().description("设备标识，绑定登录设备"));
        allFields.put("inviteUserId", new StringSchema().description("邀请人用户ID（选填）"));
        ObjectSchema schema = new ObjectSchema();
        schema.setDescription(description);
        allFields.forEach(schema::addProperty);
        List<String> required = new ArrayList<>();
        required.add("loginType");
        required.addAll(typeSpecificRequired);
        schema.setRequired(required);
        return schema;
    }

    /**
     * 构造创蓝一键登录（闪验）的 Schema。
     *
     * @return CL_PHONE 登录 Schema
     */
    private ObjectSchema clPhoneLoginSchema() {
        Map<String, Schema<?>> fields = new LinkedHashMap<>();
        fields.put("loginType", new StringSchema().addEnumItem("CL_PHONE")._default("CL_PHONE"));
        fields.put("clToken", OpenApiSchemaSupport.requiredString("创蓝闪验Token，App端集成创蓝SDK后授权返回"));
        fields.put(
                "platform",
                new StringSchema().description("客户端平台标识：android / ios / h5 / harmony / wechat，为空时默认 android"));
        fields.put("scene", new StringSchema().description("场景标识"));
        fields.put("deviceId", new StringSchema().description("设备标识"));
        fields.put("inviteUserId", new StringSchema().description("邀请人用户ID（选填）"));
        ObjectSchema schema = new ObjectSchema();
        schema.setDescription("创蓝一键登录（闪验）：需提供 clToken 和 platform");
        fields.forEach(schema::addProperty);
        schema.setRequired(List.of("loginType", "clToken"));
        return schema;
    }

    /**
     * 为所有操作补齐成功响应、媒体类型和统一错误响应。
     *
     * @param operationId 操作唯一标识
     * @param operation OpenAPI 操作
     * @param anonymous 是否允许匿名访问
     * @param components OpenAPI 组件仓库，用于引用已注册 Schema
     */
    private void addResponses(
            String operationId,
            io.swagger.v3.oas.models.Operation operation,
            boolean anonymous,
            Components components) {
        ApiResponses responses = operation.getResponses() == null ? new ApiResponses() : operation.getResponses();
        operation.setResponses(responses);
        if (OpenApiOauthDocumentation.addOauthResponses(operationId, operation)) {
            return;
        }
        String successCode = operationId != null && ASYNC_ACCEPTED_OPERATION_IDS.contains(operationId) ? "202" : "200";
        ApiResponse success = responses.computeIfAbsent(successCode, ignored -> new ApiResponse().description("请求成功"));
        if (OpenApiOperationMetadata.OP_ID_STREAM_NOTIFICATIONS.equals(operationId)) {
            OpenApiSchemaSupport.ensureContent(
                    success, "text/event-stream", new StringSchema().description("SSE 事件流，event 类型为 notification"));
        } else {
            ensureSuccessContent(success, operationId, components);
        }
        if (OpenApiOperationMetadata.OP_ID_AUTH_LOGIN.equals(operationId)) {
            documentLoginFlow(operation, success);
        }
        OpenApiSchemaSupport.addErrorResponse(responses, "400", "请求参数格式错误、缺失或未通过业务校验");
        if (!anonymous) {
            OpenApiSchemaSupport.addErrorResponse(
                    responses, "401", "未认证、访问令牌无效或已过期（code=401 为未携带Token，code=40101 为Token已过期需重新登录）");
            OpenApiSchemaSupport.addErrorResponse(responses, "403", "已认证，但没有访问该资源的权限");
        }
        if (OpenApiOperationMetadata.OP_ID_DELETE_CURRENT_USER.equals(operationId)) {
            OpenApiSchemaSupport.addErrorResponse(responses, "409", "会员权益尚未过期，或注销已重复提交/账号已失效");
        }
        OpenApiSchemaSupport.addErrorResponse(responses, "429", "请求过于频繁，请稍后重试");
        OpenApiSchemaSupport.addErrorResponse(responses, "500", "服务内部错误；请记录 traceId 后联系维护人员");
    }

    /**
     * 明确登录接口的三种成功状态及一次性票据的后续用途。
     *
     * @param operation 登录操作
     * @param success HTTP 200 响应
     */
    private void documentLoginFlow(io.swagger.v3.oas.models.Operation operation, ApiResponse success) {
        operation.setSummary("用户登录");
        operation.setDescription("统一认证入口，支持微信授权码、手机号短信验证码和手机号一键登录。"
                + "HTTP 200 表示认证流程处理成功，不一定代表已经登录；客户端必须根据 data.nextAction 继续："
                + "AUTHENTICATED 表示登录完成；REGISTER_REQUIRED 表示手机号未注册，"
                + "将 data.authTicket 作为 registrationTicket 调用 POST /api/v1/auth/register；"
                + "PHONE_BIND_REQUIRED 表示微信尚未确认手机号，将 data.authTicket 作为 wechatTicket 调用 "
                + "POST /api/v1/auth/wechat/bind-phone。票据有效期见 data.authTicketExpiresIn。"
                + "不要在 REGISTER_REQUIRED 和 PHONE_BIND_REQUIRED 之间混用票据。"
                + "登录请求提供 deviceId 时，后续请求必须传相同值。并发处理返回 1011 时应短暂退避并使用同一票据重试；"
                + "业务失败不会消费票据，成功结果可在 60 秒内幂等重放。");
        success.setDescription("认证流程处理成功；具体结果由 data.nextAction 决定");
        MediaType json = success.getContent().get("application/json");
        Map<String, Example> examples = new LinkedHashMap<>();
        examples.put(
                "authenticated",
                new Example()
                        .summary("已注册用户登录成功")
                        .value(successResponse(Map.of(
                                "nextAction", "AUTHENTICATED",
                                "accessToken", "eyJhbGciOiJIUzI1NiJ9.access-token",
                                "refreshToken", "eyJhbGciOiJIUzI1NiJ9.refresh-token",
                                "tokenType", "Bearer",
                                "expiresIn", 7200,
                                "isNewUser", false))));
        examples.put(
                "registerRequired",
                new Example()
                        .summary("手机号未注册，进入注册页")
                        .description("将 data.authTicket 原样传入注册接口的 registrationTicket 字段")
                        .value(successResponse(Map.of(
                                "nextAction", "REGISTER_REQUIRED",
                                "authTicket", "registration-ticket-example",
                                "authTicketExpiresIn", 300,
                                "accessToken", "temporary-access-token",
                                "tokenType", "Bearer",
                                "expiresIn", 300))));
        examples.put(
                "phoneBindRequired",
                new Example()
                        .summary("微信未确认手机号，进入手机号验证页")
                        .description("将 data.authTicket 原样传入微信绑定手机号接口的 wechatTicket 字段")
                        .value(successResponse(Map.of(
                                "nextAction", "PHONE_BIND_REQUIRED",
                                "authTicket", "wechat-bind-ticket-example",
                                "authTicketExpiresIn", 300))));
        json.setExamples(examples);
        json.setExample(null);
    }

    /**
     * 构造登录接口示例使用的统一成功响应，返回包含 code/msg/data/traceId 的标准响应结构。
     *
     * @param data 业务数据
     * @return 标准成功响应 Map
     */
    private Map<String, Object> successResponse(Map<String, Object> data) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("code", 0);
        response.put("msg", "成功");
        response.put("data", data);
        response.put("traceId", "01JAZ8Y7N2M4P6Q8R0STUVWX12");
        return response;
    }

    /**
     * 添加注销接口的成功响应示例。
     *
     * @param response 成功响应
     * @param operationId 操作唯一标识
     */
    private void addAccountDeletionSuccessExample(ApiResponse response, String operationId) {
        boolean isAccountDeletionOp = OpenApiOperationMetadata.OP_ID_SEND_ACCOUNT_DELETION_CODE.equals(operationId)
                || OpenApiOperationMetadata.OP_ID_DELETE_CURRENT_USER.equals(operationId);
        if (operationId == null || !isAccountDeletionOp) {
            return;
        }
        MediaType json = response.getContent().get("application/json");
        if (json == null) {
            return;
        }
        Map<String, Example> examples = new LinkedHashMap<>();
        if (OpenApiOperationMetadata.OP_ID_SEND_ACCOUNT_DELETION_CODE.equals(operationId)) {
            examples.put(
                    "sent",
                    new Example()
                            .summary("已向账号绑定手机号发送验证码")
                            .description("手机号由服务端从当前登录账号读取，响应不回显手机号")
                            .value(successResponse(null)));
        } else {
            examples.put(
                    "accepted",
                    new Example()
                            .summary("账号已失效，清理任务已受理")
                            .value(successResponse(Map.of(
                                    "requestId", "account-deletion-request-01JAZ8Y7N2M4P6Q8R0STUVWX12",
                                    "jobId", "account-cleanup-job-7f3a",
                                    "status", "ACCEPTED"))));
        }
        json.setExamples(examples);
        json.setExample(null);
    }

    /**
     * 补齐成功响应，并将已有的具体业务模型放入统一响应的 data 字段。
     *
     * @param response 成功响应
     * @param operationId 操作唯一标识
     * @param components OpenAPI 组件容器
     */
    private void ensureSuccessContent(ApiResponse response, String operationId, Components components) {
        Content content = response.getContent() == null ? new Content() : response.getContent();
        response.setContent(content);
        MediaType json = content.get("application/json");
        Schema<?> dataSchema = json == null ? null : json.getSchema();
        if (dataSchema == null) {
            MediaType wildcard = content.get("*/*");
            dataSchema = wildcard == null ? null : wildcard.getSchema();
        }
        if (json == null) {
            json = new MediaType();
            content.addMediaType("application/json", json);
        }
        // OpenApiOperationMetadata.RESPONSE_TYPES 中显式声明的业务模型优先级最高；
        // 即使 @RouterOperation 里已有裸 Result 或 ApiSuccessResponse 引用，也强制替换为带 data 具体类型的统一响应。
        Class<?> explicitResponseType =
                operationId == null ? null : OpenApiOperationMetadata.RESPONSE_TYPES.get(operationId);
        if (explicitResponseType != null) {
            Schema<?> dataType = resolveSchema(explicitResponseType, components);
            if (OpenApiOperationMetadata.LIST_RESPONSE_TYPES.contains(operationId)) {
                dataType = new ArraySchema().items(dataType);
            }
            json.setSchema(successEnvelope(dataType));
        } else if (OpenApiOperationMetadata.OP_ID_UNIFIED_SEARCH.equals(operationId)) {
            ResolvedSchema resolved = ModelConverters.getInstance()
                    .resolveAsResolvedSchema(new AnnotatedType(
                                    new ParameterizedTypeReference<
                                            com.apex.scaffold.common.dto.PageResponse<SearchResultDTO>>() {}.getType())
                            .resolveAsRef(true));
            resolved.referencedSchemas.forEach(components::addSchemas);
            json.setSchema(successEnvelope(resolved.schema));
        } else if (OpenApiOperationMetadata.OP_ID_REBUILD_SEARCH_INDEX.equals(operationId)) {
            json.setSchema(successEnvelope(new IntegerSchema().format("int64")));
        } else if (OpenApiOperationMetadata.OP_ID_HANDLE_SSO_CALLBACK.equals(operationId)) {
            json.setSchema(successEnvelope(OpenApiSchemaSupport.objectSchema(
                    Map.of(
                            "sessionId", new IntegerSchema().format("int64"),
                            "token", new StringSchema().description("SSO 会话标识，格式 SSO-TOKEN-{sessionId}，并非 JWT"),
                            "userInfo",
                                    new ObjectSchema()
                                            .additionalProperties(true)
                                            .description("协议适配器返回的用户信息"),
                            "expiryTime", resolveSchema(java.time.LocalDateTime.class, components)),
                    Set.of("sessionId", "token", "userInfo", "expiryTime"))));
        } else if (OpenApiOperationMetadata.OP_ID_SYNC_KEYCLOAK_USER.equals(operationId)) {
            json.setSchema(successEnvelope(OpenApiSchemaSupport.objectSchema(
                    Map.of(
                            "userId", new IntegerSchema().format("int64"),
                            "username", new StringSchema(),
                            "email", new StringSchema()),
                    Set.of("userId", "username", "email"))));
        } else if (OpenApiOperationMetadata.OP_ID_DELETE_CURRENT_USER.equals(operationId)) {
            json.setSchema(successEnvelope(accountDeletionAcceptedSchema()));
        } else if (dataSchema == null) {
            json.setSchema(OpenApiSchemaSupport.schemaReference(OpenApiSchemaSupport.SUCCESS_SCHEMA));
        } else if (OpenApiSchemaSupport.isGenericResultSchema(dataSchema)) {
            json.setSchema(OpenApiSchemaSupport.schemaReference(OpenApiSchemaSupport.SUCCESS_SCHEMA));
        } else if (!isSuccessEnvelopeSchema(dataSchema)) {
            json.setSchema(successEnvelope(dataSchema));
        }
        addAccountDeletionSuccessExample(response, operationId);
    }

    /**
     * 构造账号注销受理结果的 data Schema。
     *
     * <p>实现可以返回 requestId、jobId 或项目约定的等价异步清理标识；文档示例同时展示
     * requestId/jobId，便于客户端按任一稳定标识关联后续清理状态。</p>
     *
     * @return 异步清理受理结果 Schema
     */
    private ObjectSchema accountDeletionAcceptedSchema() {
        ObjectSchema schema = new ObjectSchema();
        schema.setDescription("异步清理受理结果；至少提供 requestId、jobId 或等价任务标识之一");
        schema.addProperty(
                "requestId",
                new StringSchema()
                        .description("注销请求标识，用于关联本次账号失效请求")
                        .example("account-deletion-request-01JAZ8Y7N2M4P6Q8R0STUVWX12"));
        schema.addProperty(
                "jobId", new StringSchema().description("异步清理任务标识，用于关联后台清理任务").example("account-cleanup-job-7f3a"));
        StringSchema status = new StringSchema();
        status.setDescription("任务受理状态");
        status.setEnum(List.of("ACCEPTED"));
        status.setExample("ACCEPTED");
        schema.addProperty("status", status);
        return schema;
    }

    /** 判断 Schema 是否已经是增强后的统一成功响应。 */
    private boolean isSuccessEnvelopeSchema(Schema<?> schema) {
        String reference = schema.get$ref();
        return reference != null && reference.endsWith("/" + OpenApiSchemaSupport.SUCCESS_SCHEMA);
    }

    /**
     * 使用具体业务模型构造统一成功响应。
     *
     * @param dataSchema data 字段模型
     * @return 完整成功响应模型
     */
    private ObjectSchema successEnvelope(Schema<?> dataSchema) {
        ObjectSchema schema = resultSchema("具体业务数据", false);
        schema.addProperty("data", dataSchema);
        return schema;
    }

    /**
     * 使用 Swagger 模型转换器解析 DTO，并注册其引用模型。
     *
     * @param type DTO 类型
     * @param components OpenAPI 组件容器
     * @return DTO Schema
     */
    private Schema<?> resolveSchema(Class<?> type, Components components) {
        ResolvedSchema resolved =
                ModelConverters.getInstance().resolveAsResolvedSchema(new AnnotatedType(type).resolveAsRef(true));
        resolved.referencedSchemas.forEach(components::addSchemas);
        return resolved.schema;
    }

    /**
     * 构造请求体声明。
     *
     * @param description 请求体说明
     * @param contentType 请求媒体类型
     * @param schema 请求 Schema
     * @return 请求体声明
     */
    private RequestBody requestBody(String description, String contentType, Schema<?> schema) {
        return new RequestBody()
                .required(true)
                .description(description)
                .content(new Content().addMediaType(contentType, new MediaType().schema(schema)));
    }

    /**
     * 为已有请求体补充说明和媒体类型说明。
     *
     * @param requestBody 请求体声明
     */
    private void ensureRequestBodyDescription(RequestBody requestBody) {
        if (requestBody.getDescription() == null || requestBody.getDescription().isBlank()) {
            requestBody.setDescription("请求参数；请按照对应 Content-Type 提交");
        }
    }

    /**
     * 判断操作是否已有同名同位置参数。
     *
     * @param operation OpenAPI 操作
     * @param name 参数名
     * @param in 参数位置
     * @return 已有参数，未找到时返回 {@code null}
     */
    private Parameter findParameter(io.swagger.v3.oas.models.Operation operation, String name, String in) {
        if (operation.getParameters() == null) {
            return null;
        }
        return operation.getParameters().stream()
                .filter(parameter -> name.equals(parameter.getName()) && in.equals(parameter.getIn()))
                .findFirst()
                .orElse(null);
    }

    /**
     * 将常见参数名转换为中文说明。
     *
     * @param name 参数名
     * @return 参数名对应的中文说明；未收录的参数名原样返回
     */
    private String humanizeParameter(String name) {
        return switch (name) {
            case "userId" -> "用户 ID";
            case "roleId" -> "角色 ID";
            case "id" -> "资源 ID";
            default -> name;
        };
    }

    /**
     * 判断已有请求体是否包含有效的 Schema。
     *
     * <p>SpringDoc 在 WebFlux 函数式路由模式下可能为 POST 端点自动生成
     * 空的 {@code RequestBody}（content 非空但各 MediaType 的 schema 均为 null），
     * 此时应回退到 {@link OpenApiOperationMetadata#JSON_REQUEST_TYPES} 等手工映射，避免在线文档
     * 出现"请求体存在但无字段"的问题。</p>
     *
     * @param requestBody SpringDoc 自动生成的请求体声明
     * @return 请求体内容中至少有一个 MediaType 包含非空 Schema 时返回 {@code true}
     */
    private boolean hasValidRequestBodySchema(RequestBody requestBody) {
        if (requestBody == null) {
            return false;
        }
        if (requestBody.getContent() == null || requestBody.getContent().isEmpty()) {
            return false;
        }
        return requestBody.getContent().values().stream()
                .anyMatch(mediaType -> mediaType != null && mediaType.getSchema() != null);
    }
}
