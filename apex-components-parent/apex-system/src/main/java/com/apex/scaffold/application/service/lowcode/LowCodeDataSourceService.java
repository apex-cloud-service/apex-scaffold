package com.apex.scaffold.application.service.lowcode;

import com.apex.scaffold.application.assembler.lowcode.LowCodeDataSourceAssembler;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceProxyRequest;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceRequest;
import com.apex.scaffold.application.service.PermissionService;
import com.apex.scaffold.application.service.TenantGuard;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaJsonValidator;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.LowCodeDataSourceRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 低代码数据源注册应用服务。
 *
 * <p>负责租户级数据源的增删改查、发布/下线与运行期按编码读取；保存与发布前均复用
 * {@link SchemaJsonValidator} 的同源白名单与禁止前缀校验，并要求非 GET 操作声明权限码。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LowCodeDataSourceService {

    /** 数据源仓储。 */
    private final LowCodeDataSourceRepository repository;

    /** DTO 转换器。 */
    private final LowCodeDataSourceAssembler assembler;

    /** Schema 校验器。 */
    private final SchemaJsonValidator schemaJsonValidator;

    /** 租户可用性守卫。 */
    private final TenantGuard tenantGuard;

    /** JSON 解析器。 */
    private final ObjectMapper objectMapper;

    /** 权限服务（代理操作权限复核）。 */
    private final PermissionService permissionService;

    /** 服务端代理客户端。 */
    private final LowCodeDataSourceProxyClient proxyClient;

    /** 低代码运行指标。 */
    private final LowCodeMetrics lowCodeMetrics;

    /** 路径占位左括号。 */
    private static final String OPEN_BRACE = "{";

    /** 路径占位右括号。 */
    private static final String CLOSE_BRACE = "}";

    /** 结果包装 code 字段。 */
    private static final String RESULT_KEY_CODE = "code";

    /** 结果包装 data 字段。 */
    private static final String RESULT_KEY_DATA = "data";

    /**
     * 创建数据源草稿。
     *
     * @param request 创建请求
     * @return 创建后的 DTO
     */
    public Mono<LowCodeDataSourceDTO> create(LowCodeDataSourceRequest request) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> validateConfig(request.getBaseUrl(), request.getOperationsJson())
                                .then(Mono.defer(() -> ensureCodeAvailable(request.getCode(), null)))
                                .then(Mono.defer(() -> {
                                    LowCodeDataSourceEntity entity = assembler.toEntity(request);
                                    entity.setTenantId(tenant);
                                    entity.setStatus(SchemaStatus.DRAFT.getCode());
                                    entity.setLockVersion(0);
                                    return repository
                                            .insert(entity)
                                            .then(Mono.fromSupplier(() -> assembler.toDTO(entity)));
                                })))));
    }

    /**
     * 更新数据源工作副本。
     *
     * @param id 主键
     * @param request 更新请求
     * @return 更新后的 DTO
     */
    public Mono<LowCodeDataSourceDTO> update(Long id, LowCodeDataSourceRequest request) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> validateConfig(request.getBaseUrl(), request.getOperationsJson())
                                .then(repository.findById(id))
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据源不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> requireVersion(entity, request.getVersion())
                                        .thenReturn(entity))
                                .flatMap(entity -> ensureCodeAvailable(request.getCode(), id)
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    assembler.updateEntity(request, entity);
                                    return repository
                                            .updateById(entity)
                                            .flatMap(rows -> rows > 0
                                                    ? Mono.just(assembler.toDTO(entity))
                                                    : Mono.error(new BusinessException(
                                                            ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")));
                                }))));
    }

    /**
     * 删除数据源（已发布须先下线）。
     *
     * @param id 主键
     * @return 是否删除成功
     */
    public Mono<Boolean> delete(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> repository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据源不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    if (entity.isPublished()) {
                                        return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "数据源已发布，请先下线"));
                                    }
                                    return Mono.just(entity);
                                })
                                .flatMap(entity -> repository.deleteById(id))
                                .map(rows -> rows > 0))));
    }

    /**
     * 按主键查询数据源。
     *
     * @param id 主键
     * @return 数据源 DTO
     */
    public Mono<LowCodeDataSourceDTO> findById(Long id) {
        return tenantId()
                .flatMap(tenant -> repository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据源不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .map(assembler::toDTO));
    }

    /**
     * 分页查询数据源。
     *
     * @param keyword 关键字
     * @param status 状态过滤
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    public Mono<PageResponse<LowCodeDataSourceDTO>> list(String keyword, Integer status, int pageNum, int pageSize) {
        if (pageNum < 1 || pageSize < 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "分页参数必须为正数");
        }
        return tenantId()
                .flatMap(tenant -> repository
                        .search(tenant, keyword, status, pageNum, pageSize)
                        .map(page -> PageResponse.of(
                                page.getRecords().stream().map(assembler::toDTO).toList(),
                                page.getTotal(),
                                pageNum,
                                pageSize)));
    }

    /**
     * 按编码查询已发布数据源（运行期只读）。
     *
     * @param code 数据源编码
     * @return 已发布数据源 DTO
     */
    public Mono<LowCodeDataSourceDTO> getPublishedByCode(String code) {
        return tenantId().flatMap(tenant -> {
            if (code == null || code.isBlank()) {
                return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "数据源编码不能为空"));
            }
            return repository
                    .findPublishedByCode(tenant, code.trim())
                    .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据源不存在")))
                    .map(assembler::toDTO);
        });
    }

    /**
     * 发布数据源（发布前重新校验配置）。
     *
     * @param id 主键
     * @return 发布后的 DTO
     */
    public Mono<LowCodeDataSourceDTO> publish(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> repository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据源不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> validateConfig(entity.getBaseUrl(), entity.getOperationsJson())
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    entity.setStatus(SchemaStatus.PUBLISHED.getCode());
                                    entity.setUpdateTime(java.time.LocalDateTime.now());
                                    return repository
                                            .updateById(entity)
                                            .doOnNext(rows -> {
                                                if (rows > 0) {
                                                    lowCodeMetrics.recordPublish("data-source");
                                                }
                                            })
                                            .flatMap(rows -> rows > 0
                                                    ? Mono.just(assembler.toDTO(entity))
                                                    : Mono.error(new BusinessException(
                                                            ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")));
                                }))));
    }

    /**
     * 下线数据源。
     *
     * @param id 主键
     * @return 下线后的 DTO
     */
    public Mono<LowCodeDataSourceDTO> unpublish(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> repository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据源不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    entity.setStatus(SchemaStatus.DRAFT.getCode());
                                    entity.setUpdateTime(java.time.LocalDateTime.now());
                                    return repository
                                            .updateById(entity)
                                            .flatMap(rows -> rows > 0
                                                    ? Mono.just(assembler.toDTO(entity))
                                                    : Mono.error(new BusinessException(
                                                            ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")));
                                }))));
    }

    /**
     * 通过服务端代理执行已发布数据源操作。
     *
     * <p>校验数据源已发布、操作已配置、占位参数完整，并在操作声明 permission 时复核当前用户权限；
     * 代理请求透传 Authorization 头，目标响应若为 {@code Result} 成功包装则解包 data。</p>
     *
     * @param code 数据源编码
     * @param operation 操作名
     * @param request 代理请求（路径参数、查询参数、请求体）
     * @param authorization Authorization 请求头
     * @param operatorUserId 操作人用户 ID
     * @return 目标响应数据
     */
    public Mono<JsonNode> proxy(
            String code,
            String operation,
            LowCodeDataSourceProxyRequest request,
            String authorization,
            Long operatorUserId) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> repository
                                .findPublishedByCode(tenant, code)
                                .switchIfEmpty(
                                        Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据源不存在或未发布: " + code)))
                                .flatMap(entity -> {
                                    JsonNode config = readOperationConfig(entity.getOperationsJson(), operation);
                                    String method =
                                            config.path("method").asText("GET").toUpperCase();
                                    String permission =
                                            config.path("permission").asText("");
                                    String url = config.path("url").asText("");
                                    if (url.isBlank()) {
                                        return Mono.error(new BusinessException(
                                                ResultCode.PARAM_ERROR, "数据源操作未配置 url: " + operation));
                                    }
                                    String resolvedUrl = resolveProxyPath(url, request.getPathParams());
                                    Mono<Void> permissionCheck = permission.isBlank()
                                            ? Mono.empty()
                                            : checkOperationPermission(permission, operatorUserId);
                                    return permissionCheck.then(Mono.defer(() -> proxyClient
                                            .execute(
                                                    method,
                                                    resolvedUrl,
                                                    request.getQueryParams(),
                                                    request.getBody(),
                                                    authorization)
                                            .doOnSuccess(node -> lowCodeMetrics.recordProxy("success"))
                                            .doOnError(error -> lowCodeMetrics.recordProxy("error"))
                                            .map(this::unwrapResult)));
                                }))));
    }

    private JsonNode readOperationConfig(String operationsJson, String operation) {
        try {
            JsonNode ops = objectMapper.readTree(operationsJson == null ? "{}" : operationsJson);
            JsonNode config = ops == null ? null : ops.get(operation);
            if (config == null || !config.isObject()) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "数据源未配置操作: " + operation);
            }
            return config;
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "数据源操作配置解析失败");
        }
    }

    private String resolveProxyPath(String url, Map<String, String> pathParams) {
        String resolved = url;
        if (pathParams != null) {
            for (Map.Entry<String, String> entry : pathParams.entrySet()) {
                String encoded = URLEncoder.encode(String.valueOf(entry.getValue()), StandardCharsets.UTF_8)
                        .replace("+", "%20");
                resolved = resolved.replace(OPEN_BRACE + entry.getKey() + CLOSE_BRACE, encoded);
            }
        }
        if (resolved.contains(OPEN_BRACE)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "数据源操作缺少路径参数");
        }
        return resolved;
    }

    private Mono<Void> checkOperationPermission(String permission, Long operatorUserId) {
        if (operatorUserId == null) {
            return Mono.error(new BusinessException(ResultCode.UNAUTHORIZED, "未登录或登录已过期"));
        }
        return permissionService
                .hasPermission(operatorUserId, permission)
                .flatMap(allowed -> allowed
                        ? Mono.empty()
                        : Mono.error(new BusinessException(ResultCode.FORBIDDEN, "缺少数据源操作权限: " + permission)));
    }

    private JsonNode unwrapResult(JsonNode node) {
        if (node != null && node.isObject() && node.has(RESULT_KEY_CODE) && node.has(RESULT_KEY_DATA)) {
            if (node.get(RESULT_KEY_CODE).asInt(-1) == ResultCode.SUCCESS.getCode()) {
                return node.get(RESULT_KEY_DATA);
            }
        }
        return node;
    }

    /**
     * 校验数据源配置：operationsJson 必须为对象，写操作必须声明 permission，
     * 并复用 SchemaJsonValidator 的同源白名单与禁止前缀校验。
     *
     * @param baseUrl 基础地址
     * @param operationsJson 操作定义 JSON
     * @return 校验通过返回空 Mono
     */
    private Mono<Void> validateConfig(String baseUrl, String operationsJson) {
        return Mono.defer(() -> {
            try {
                JsonNode ops = objectMapper.readTree(operationsJson);
                if (ops == null || !ops.isObject()) {
                    throw new SchemaValidationException("dataSource.operations", "operationsJson 必须为 JSON 对象");
                }
                Iterator<Map.Entry<String, JsonNode>> fields = ops.fields();
                while (fields.hasNext()) {
                    Map.Entry<String, JsonNode> entry = fields.next();
                    JsonNode config = entry.getValue();
                    if (config == null || !config.isObject()) {
                        throw new SchemaValidationException("dataSource.operations." + entry.getKey(), "操作配置必须为对象");
                    }
                    JsonNode method = config.get("method");
                    JsonNode permission = config.get("permission");
                    boolean nonGet = method != null && method.isTextual() && !"GET".equals(method.asText());
                    boolean missingPermission = permission == null
                            || !permission.isTextual()
                            || permission.asText().isBlank();
                    if (nonGet && missingPermission) {
                        throw new SchemaValidationException(
                                "dataSource.operations." + entry.getKey() + ".permission", "写操作必须配置 permission");
                    }
                }
                Map<String, Object> config = new HashMap<>(4);
                config.put("baseUrl", baseUrl);
                config.put("operations", ops);
                schemaJsonValidator.validateDataSourceConfig(objectMapper.writeValueAsString(config));
                return Mono.empty();
            } catch (SchemaValidationException e) {
                return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, e.getMessage()));
            } catch (Exception e) {
                return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "operationsJson 不是合法 JSON"));
            }
        });
    }

    /**
     * 校验编码在当前租户内未被其他记录占用。
     *
     * @param code 编码
     * @param currentId 当前主键
     * @return 可用返回空 Mono
     */
    private Mono<Void> ensureCodeAvailable(String code, Long currentId) {
        return repository
                .findByCode(code)
                .flatMap(existing -> {
                    if (currentId == null || !currentId.equals(existing.getId())) {
                        return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "数据源编码已存在"));
                    }
                    return Mono.empty();
                })
                .then();
    }

    /**
     * 校验乐观锁版本。
     *
     * @param entity 实体
     * @param version 请求版本
     * @return 通过返回空 Mono
     */
    private Mono<Void> requireVersion(LowCodeDataSourceEntity entity, Integer version) {
        if (version == null) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "乐观锁版本号不能为空"));
        }
        if (!version.equals(entity.getLockVersion())) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试"));
        }
        return Mono.empty();
    }

    /**
     * 校验实体租户归属。
     *
     * @param entityTenant 实体租户
     * @param tenant 当前租户
     * @return 一致返回空 Mono
     */
    private Mono<Void> requireTenant(String entityTenant, String tenant) {
        if (!tenant.equals(entityTenant)) {
            return Mono.error(new BusinessException(ResultCode.FORBIDDEN, "无权访问其他租户的数据"));
        }
        return Mono.empty();
    }

    /**
     * 读取当前租户 ID。
     *
     * @return 租户 ID
     */
    private Mono<String> tenantId() {
        return Mono.deferContextual(context -> {
            String tenant = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, null);
            return tenant == null || tenant.isBlank()
                    ? Mono.error(new BusinessException(ResultCode.FORBIDDEN, "租户上下文不能为空"))
                    : Mono.just(tenant);
        });
    }
}
