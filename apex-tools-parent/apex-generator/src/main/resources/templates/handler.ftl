package ${ifacePackage}.handler.${module};

import ${appPackage}.dto.${module}.${entityName}Request;
import ${appPackage}.service.${entityName}Service;
import com.apex.scaffold.common.annotation.OperationLog;
import com.apex.scaffold.common.annotation.RequirePermission;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.Result;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.util.TraceIdUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * ${tableComment}处理器（函数式端点，独立实现，不依赖其他业务库的处理器基类）。
 *
 * <p>提供${tableComment}的查询、创建、更新与删除 API，所有端点要求
 * {@code ${module}:${entityVar}:*} 权限。</p>
 *
 * <h2>接口清单</h2>
 * <ul>
 *   <li>GET    /admin-api/v1/${module}/${entityVar}s — 查询${tableComment}列表</li>
 *   <li>GET    /admin-api/v1/${module}/${entityVar}s/{id} — 查询${tableComment}详情</li>
 *   <li>POST   /admin-api/v1/${module}/${entityVar}s — 创建${tableComment}</li>
 *   <li>PUT    /admin-api/v1/${module}/${entityVar}s/{id} — 更新${tableComment}</li>
 *   <li>DELETE /admin-api/v1/${module}/${entityVar}s/{id} — 删除${tableComment}</li>
 * </ul>
 *
 * @author ${author}
 * @version 1.0.0
 * @since 1.0.0
 * @see ${entityName}Service
 */
@Component
@Tag(name = "后台-${tableComment}", description = "${tableComment}管理")
public class ${entityName}Handler {

    /**
     * ${tableComment}应用服务。
     */
    private final ${entityName}Service ${entityVar}Service;

    /**
     * Jakarta Bean Validation 校验器。
     */
    private final Validator validator;

    /**
     * 创建${tableComment}处理器。
     *
     * @param ${entityVar}Service ${tableComment}应用服务
     * @param validator Jakarta Bean Validation 校验器
     */
    public ${entityName}Handler(${entityName}Service ${entityVar}Service, Validator validator) {
        this.${entityVar}Service = ${entityVar}Service;
        this.validator = validator;
    }

    /**
     * 查询${tableComment}列表。
     *
     * @param request HTTP 请求
     * @return 带 traceId 的统一成功响应，data 为${tableComment} DTO 列表
     */
    @RequirePermission("${module}:${entityVar}:list")
    @Operation(operationId = "adminList${entityName}s", summary = "查询${tableComment}列表")
    public Mono<ServerResponse> list(ServerRequest request) {
        return ${entityVar}Service.list().flatMap(this::buildSuccess);
    }

    /**
     * 分页查询${tableComment}。
     *
     * @param request HTTP 请求，query 参数 pageNum / pageSize（缺省 1 / 20，上限 100）
     * @return 带 traceId 的统一成功响应，data 为 PageResponse（list / total）
     */
    @RequirePermission("${module}:${entityVar}:list")
    @Operation(operationId = "adminPage${entityName}s", summary = "分页查询${tableComment}")
    public Mono<ServerResponse> page(ServerRequest request) {
        int pageNum = queryInt(request, "pageNum", 1);
        int pageSize = queryInt(request, "pageSize", 20);
        if (pageNum < 1 || pageSize < 1 || pageSize > 100) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "分页参数非法"));
        }
        return ${entityVar}Service.page(pageNum, pageSize).flatMap(this::buildSuccess);
    }

    /**
     * 查询${tableComment}详情。
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 带 traceId 的统一成功响应，data 为${tableComment}实体
     * @throws BusinessException 当 {@code id} 非法时抛出
     */
    @RequirePermission("${module}:${entityVar}:query")
    @Operation(operationId = "adminGet${entityName}", summary = "查询${tableComment}详情")
    public Mono<ServerResponse> detail(ServerRequest request) {
        return ${entityVar}Service.get(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 创建${tableComment}。
     *
     * @param request HTTP 请求
     * @return 带 traceId 的统一成功响应，data 为已创建的${tableComment}实体
     * @throws BusinessException 当请求体为空时抛出
     */
    @RequirePermission("${module}:${entityVar}:add")
    @Operation(operationId = "adminCreate${entityName}", summary = "创建${tableComment}")
    @OperationLog(module = "${tableComment}", type = OperationLog.OperationType.INSERT, description = "创建${tableComment}")
    public Mono<ServerResponse> create(ServerRequest request) {
        return parseBody(request, ${entityName}Request.class)
                .flatMap(${entityVar}Service::create)
                .flatMap(this::buildSuccess);
    }

    /**
     * 更新${tableComment}。
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 带 traceId 的统一成功响应，data 为已更新的${tableComment}实体
     * @throws BusinessException 当 {@code id} 非法或请求体为空时抛出
     */
    @RequirePermission("${module}:${entityVar}:edit")
    @Operation(operationId = "adminUpdate${entityName}", summary = "更新${tableComment}")
    @OperationLog(module = "${tableComment}", type = OperationLog.OperationType.UPDATE, description = "更新${tableComment}")
    public Mono<ServerResponse> update(ServerRequest request) {
        long id = requirePositiveId(request);
        return parseBody(request, ${entityName}Request.class)
                .flatMap(body -> ${entityVar}Service.update(id, body))
                .flatMap(this::buildSuccess);
    }

    /**
     * 删除${tableComment}。
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 带 traceId 的统一成功响应，data 为 {@code {"deleted": 是否删除成功}}
     * @throws BusinessException 当 {@code id} 非法时抛出
     */
    @RequirePermission("${module}:${entityVar}:remove")
    @Operation(operationId = "adminDelete${entityName}", summary = "删除${tableComment}")
    @OperationLog(module = "${tableComment}", type = OperationLog.OperationType.DELETE, description = "删除${tableComment}")
    public Mono<ServerResponse> delete(ServerRequest request) {
        return ${entityVar}Service
                .delete(requirePositiveId(request))
                .flatMap(deleted -> buildSuccess(Map.of("deleted", deleted)));
    }

    /**
     * 构建带 traceId 的统一成功响应。
     *
     * @param data 响应数据
     * @return HTTP 200 JSON 响应
     */
    protected Mono<ServerResponse> buildSuccess(Object data) {
        return ServerResponse.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Result.success(data, TraceIdUtil.getTraceId()));
    }

    /**
     * 解析并校验请求体。
     *
     * @param request HTTP 请求
     * @param bodyClass 请求体类型
     * @param <T> 请求体类型
     * @return 校验通过后的请求体
     */
    protected <T> Mono<T> parseBody(ServerRequest request, Class<T> bodyClass) {
        return request.bodyToMono(bodyClass)
                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空")))
                .flatMap(body -> {
                    Set<ConstraintViolation<T>> violations = validator.validate(body);
                    if (!violations.isEmpty()) {
                        String message = violations.stream()
                                .map(ConstraintViolation::getMessage)
                                .collect(Collectors.joining("; "));
                        return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, message));
                    }
                    return Mono.just(body);
                });
    }

    /**
     * 解析整数 query 参数，缺失或非法时回退缺省值。
     *
     * @param request HTTP 请求
     * @param name 参数名
     * @param defaultValue 缺省值
     * @return 解析结果
     */
    protected int queryInt(ServerRequest request, String name, int defaultValue) {
        String raw = request.queryParam(name).orElse(null);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 解析路径参数 {@code id} 并要求为正整数。
     *
     * @param request HTTP 请求
     * @return 正整数 ID
     * @throws BusinessException 当 {@code id} 非法时抛出
     */
    protected long requirePositiveId(ServerRequest request) {
        long id;
        try {
            id = Long.parseLong(request.pathVariable("id"));
        } catch (NumberFormatException e) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "id 必须为正整数");
        }
        if (id <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "id 必须为正整数");
        }
        return id;
    }
}
