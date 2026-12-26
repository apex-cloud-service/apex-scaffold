package com.apex.scaffold.${modelCode}.interfaces.handler;

import com.apex.scaffold.${modelCode}.domain.model.${entityName}Entity;
import com.apex.scaffold.${modelCode}.domain.repository.${entityName}Repository;
import com.apex.scaffold.common.annotation.OperationLog;
import com.apex.scaffold.common.annotation.RequirePermission;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.Result;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.util.TraceIdUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * ${name}低代码数据处理器（函数式端点骨架）。
 *
 * <p>由低代码数据模型 {@code ${modelCode}} 生成，权限码前缀为
 * {@code lowcode:data:${modelCode}:*}，数据访问直接委托生成的仓储接口。</p>
 *
 * <h2>接口清单</h2>
 * <ul>
 *   <li>GET    /admin-api/v1/lowcode/data/${modelCode} — 查询${name}列表</li>
 *   <li>GET    /admin-api/v1/lowcode/data/${modelCode}/{id} — 查询${name}详情</li>
 *   <li>POST   /admin-api/v1/lowcode/data/${modelCode} — 创建${name}</li>
 *   <li>PUT    /admin-api/v1/lowcode/data/${modelCode}/{id} — 更新${name}</li>
 *   <li>DELETE /admin-api/v1/lowcode/data/${modelCode}/{id} — 删除${name}</li>
 * </ul>
 *
 * @author ${author}
 * @version 1.0.0
 * @since 1.0.0
 * @see ${entityName}Repository
 */
@Component
@Tag(name = "低代码数据-${javaNameLiteral}", description = "${javaNameLiteral}低代码数据管理")
public class ${entityName}Handler {

    /**
     * ${name}仓储接口。
     */
    private final ${entityName}Repository ${entityVar}Repository;

    /**
     * 构造${name}处理器。
     *
     * @param ${entityVar}Repository ${name}仓储接口
     */
    public ${entityName}Handler(${entityName}Repository ${entityVar}Repository) {
        this.${entityVar}Repository = ${entityVar}Repository;
    }

    /**
     * 查询${name}列表。
     *
     * @param request HTTP 请求
     * @return 带 traceId 的统一成功响应
     */
    @RequirePermission("lowcode:data:${modelCode}:read")
    @Operation(operationId = "lowcodeData${entityName}List", summary = "查询${javaNameLiteral}列表")
    public Mono<ServerResponse> list(ServerRequest request) {
        return ${entityVar}Repository.findAll().flatMap(this::buildSuccess);
    }

    /**
     * 查询${name}详情。
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 带 traceId 的统一成功响应
     */
    @RequirePermission("lowcode:data:${modelCode}:read")
    @Operation(operationId = "lowcodeData${entityName}Detail", summary = "查询${javaNameLiteral}详情")
    public Mono<ServerResponse> detail(ServerRequest request) {
        return ${entityVar}Repository
                .findById(requirePositiveId(request))
                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "记录不存在")))
                .flatMap(this::buildSuccess);
    }

    /**
     * 创建${name}。
     *
     * @param request HTTP 请求
     * @return 带 traceId 的统一成功响应
     */
    @RequirePermission("lowcode:data:${modelCode}:create")
    @Operation(operationId = "lowcodeData${entityName}Create", summary = "创建${javaNameLiteral}")
    @OperationLog(module = "${javaNameLiteral}", type = OperationLog.OperationType.INSERT, description = "创建${javaNameLiteral}")
    public Mono<ServerResponse> create(ServerRequest request) {
        return parseBody(request).flatMap(${entityVar}Repository::insert).flatMap(this::buildSuccess);
    }

    /**
     * 更新${name}。
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 带 traceId 的统一成功响应
     */
    @RequirePermission("lowcode:data:${modelCode}:update")
    @Operation(operationId = "lowcodeData${entityName}Update", summary = "更新${javaNameLiteral}")
    @OperationLog(module = "${javaNameLiteral}", type = OperationLog.OperationType.UPDATE, description = "更新${javaNameLiteral}")
    public Mono<ServerResponse> update(ServerRequest request) {
        long id = requirePositiveId(request);
        return parseBody(request)
                .flatMap(body -> {
                    body.setId(id);
                    return ${entityVar}Repository.updateById(body);
                })
                .flatMap(this::buildSuccess);
    }

    /**
     * 删除${name}。
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 带 traceId 的统一成功响应，data 为 {@code {"deleted": 是否删除成功}}
     */
    @RequirePermission("lowcode:data:${modelCode}:delete")
    @Operation(operationId = "lowcodeData${entityName}Delete", summary = "删除${javaNameLiteral}")
    @OperationLog(module = "${javaNameLiteral}", type = OperationLog.OperationType.DELETE, description = "删除${javaNameLiteral}")
    public Mono<ServerResponse> delete(ServerRequest request) {
        return ${entityVar}Repository
                .deleteById(requirePositiveId(request))
                .flatMap(rows -> buildSuccess(Map.of("deleted", rows > 0)));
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
     * @return 请求体实体
     */
    protected Mono<${entityName}Entity> parseBody(ServerRequest request) {
        return request.bodyToMono(${entityName}Entity.class)
                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空")));
    }

    /**
     * 解析路径参数 {@code id} 并要求为正整数。
     *
     * @param request HTTP 请求
     * @return 正整数 ID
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
