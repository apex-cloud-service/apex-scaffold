package com.apex.scaffold.interfaces.handler;

import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceProxyRequest;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceRequest;
import com.apex.scaffold.application.service.lowcode.LowCodeDataSourceService;
import com.apex.scaffold.common.annotation.OperationLog;
import com.apex.scaffold.common.annotation.RequirePermission;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.interfaces.security.AuthenticatedUser;
import com.apex.scaffold.interfaces.util.MessageUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Validator;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * 低代码数据源注册处理器（函数式端点）。
 *
 * <p>提供租户级数据源的增删改查、发布/下线与运行期按编码读取。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see LowCodeDataSourceService
 * @see LowCodeRouter
 */
@Component
@Tag(name = "后台-低代码平台-数据源", description = "低代码数据源注册管理")
public class LowCodeDataSourceHandler extends BaseHandler {

    /** 数据源应用服务。 */
    private final LowCodeDataSourceService lowCodeDataSourceService;

    /**
     * 创建数据源处理器。
     *
     * @param lowCodeDataSourceService 数据源应用服务
     * @param messageUtils 国际化消息工具
     * @param validator Jakarta Bean Validation 校验器
     */
    public LowCodeDataSourceHandler(
            LowCodeDataSourceService lowCodeDataSourceService, MessageUtils messageUtils, Validator validator) {
        super(messageUtils, validator);
        this.lowCodeDataSourceService = lowCodeDataSourceService;
    }

    /**
     * 分页查询数据源列表。
     *
     * @param request HTTP 请求
     * @return 分页结果响应
     */
    @RequirePermission("lowcode:datasource:read")
    @Operation(operationId = "adminListLowcodeDataSources", summary = "查询数据源列表", description = "分页查询当前租户低代码数据源注册信息")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "查询成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = PageResponse.class))),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:datasource:read 权限")
    })
    @OperationLog(
            module = "低代码平台-数据源",
            type = OperationLog.OperationType.SELECT,
            description = "查询数据源列表",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> list(ServerRequest request) {
        int page = safeParseInt(request.queryParam("page").orElse("1"), 1);
        int size = safeParseInt(request.queryParam("size").orElse("20"), 20);
        String keyword = request.queryParam("keyword").orElse(null);
        Integer status = parseOptionalInt(request.queryParam("status").orElse(null));
        return lowCodeDataSourceService.list(keyword, status, page, size).flatMap(this::buildSuccess);
    }

    /**
     * 新增数据源草稿。
     *
     * @param request HTTP 请求
     * @return 已创建的数据源
     */
    @RequirePermission("lowcode:datasource:create")
    @Operation(operationId = "adminCreateLowcodeDataSource", summary = "新增数据源", description = "创建低代码数据源草稿并校验同源白名单与禁止前缀")
    @RequestBody(
            description = "数据源创建请求",
            required = true,
            content =
                    @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = LowCodeDataSourceRequest.class)))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "创建成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = LowCodeDataSourceDTO.class))),
        @ApiResponse(responseCode = "400", description = "参数校验失败"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:datasource:create 权限")
    })
    @OperationLog(
            module = "低代码平台-数据源",
            type = OperationLog.OperationType.INSERT,
            description = "新增数据源",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> create(ServerRequest request) {
        return parseBody(request, LowCodeDataSourceRequest.class)
                .flatMap(lowCodeDataSourceService::create)
                .flatMap(this::buildSuccess);
    }

    /**
     * 按主键查询数据源。
     *
     * @param request HTTP 请求
     * @return 数据源详情
     */
    @RequirePermission("lowcode:datasource:read")
    @Operation(operationId = "adminGetLowcodeDataSource", summary = "查询数据源详情", description = "按主键查询当前租户低代码数据源")
    @Parameter(
            name = "id",
            description = "数据源ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "查询成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = LowCodeDataSourceDTO.class))),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:datasource:read 权限"),
        @ApiResponse(responseCode = "404", description = "数据源不存在")
    })
    @OperationLog(
            module = "低代码平台-数据源",
            type = OperationLog.OperationType.SELECT,
            description = "查询数据源详情",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> getById(ServerRequest request) {
        return lowCodeDataSourceService.findById(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 更新数据源。
     *
     * @param request HTTP 请求
     * @return 更新后的数据源
     */
    @RequirePermission("lowcode:datasource:update")
    @Operation(operationId = "adminUpdateLowcodeDataSource", summary = "更新数据源", description = "更新低代码数据源工作副本")
    @RequestBody(
            description = "数据源更新请求",
            required = true,
            content =
                    @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = LowCodeDataSourceRequest.class)))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "更新成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = LowCodeDataSourceDTO.class))),
        @ApiResponse(responseCode = "400", description = "参数校验失败或乐观锁冲突"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:datasource:update 权限"),
        @ApiResponse(responseCode = "404", description = "数据源不存在")
    })
    @OperationLog(
            module = "低代码平台-数据源",
            type = OperationLog.OperationType.UPDATE,
            description = "更新数据源",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> update(ServerRequest request) {
        Long id = requirePositiveId(request);
        return parseBody(request, LowCodeDataSourceRequest.class)
                .flatMap(body -> lowCodeDataSourceService.update(id, body))
                .flatMap(this::buildSuccess);
    }

    /**
     * 删除数据源。
     *
     * @param request HTTP 请求
     * @return 删除结果
     */
    @RequirePermission("lowcode:datasource:delete")
    @Operation(operationId = "adminDeleteLowcodeDataSource", summary = "删除数据源", description = "逻辑删除低代码数据源（已发布须先下线）")
    @Parameter(
            name = "id",
            description = "数据源ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "删除成功"),
        @ApiResponse(responseCode = "400", description = "已发布数据源须先下线"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:datasource:delete 权限"),
        @ApiResponse(responseCode = "404", description = "数据源不存在")
    })
    @OperationLog(
            module = "低代码平台-数据源",
            type = OperationLog.OperationType.DELETE,
            description = "删除数据源",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> delete(ServerRequest request) {
        return lowCodeDataSourceService.delete(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 发布数据源。
     *
     * @param request HTTP 请求
     * @return 发布后的数据源
     */
    @RequirePermission("lowcode:datasource:publish")
    @Operation(operationId = "adminPublishLowcodeDataSource", summary = "发布数据源", description = "发布前重新校验配置并置为已发布")
    @Parameter(
            name = "id",
            description = "数据源ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "发布成功"),
        @ApiResponse(responseCode = "400", description = "配置校验失败"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:datasource:publish 权限"),
        @ApiResponse(responseCode = "404", description = "数据源不存在")
    })
    @OperationLog(
            module = "低代码平台-数据源",
            type = OperationLog.OperationType.UPDATE,
            description = "发布数据源",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> publish(ServerRequest request) {
        return lowCodeDataSourceService.publish(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 下线数据源。
     *
     * @param request HTTP 请求
     * @return 下线后的数据源
     */
    @RequirePermission("lowcode:datasource:publish")
    @Operation(operationId = "adminUnpublishLowcodeDataSource", summary = "下线数据源", description = "将已发布数据源置回草稿")
    @Parameter(
            name = "id",
            description = "数据源ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "下线成功"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:datasource:publish 权限"),
        @ApiResponse(responseCode = "404", description = "数据源不存在")
    })
    @OperationLog(
            module = "低代码平台-数据源",
            type = OperationLog.OperationType.UPDATE,
            description = "下线数据源",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> unpublish(ServerRequest request) {
        return lowCodeDataSourceService.unpublish(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 按编码查询已发布数据源（运行期只读）。
     *
     * @param request HTTP 请求
     * @return 已发布数据源
     */
    @RequirePermission("lowcode:runtime:read")
    @Operation(operationId = "adminGetLowcodeDataSourceByCode", summary = "按编码查询已发布数据源", description = "运行期按编码读取已发布数据源")
    @Parameter(
            name = "code",
            description = "数据源编码",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "string"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "查询成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = LowCodeDataSourceDTO.class))),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:runtime:read 权限"),
        @ApiResponse(responseCode = "404", description = "数据源不存在或未发布")
    })
    @OperationLog(
            module = "低代码平台-数据源",
            type = OperationLog.OperationType.SELECT,
            description = "按编码查询已发布数据源",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> getByCode(ServerRequest request) {
        return lowCodeDataSourceService
                .getPublishedByCode(request.pathVariable("code"))
                .flatMap(this::buildSuccess);
    }

    /**
     * 服务端代理执行已发布数据源操作。
     *
     * @param request HTTP 请求
     * @return 目标响应数据
     */
    @RequirePermission("lowcode:runtime:read")
    @Operation(
            operationId = "adminProxyLowcodeDataSource",
            summary = "代理执行数据源操作",
            description = "校验已发布数据源与操作权限后，通过服务端代理调用同源目标接口")
    @Parameter(name = "code", description = "数据源编码", required = true, in = ParameterIn.PATH)
    @Parameter(name = "operation", description = "操作名", required = true, in = ParameterIn.PATH)
    @RequestBody(
            description = "代理请求参数",
            required = true,
            content =
                    @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = LowCodeDataSourceProxyRequest.class)))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "调用成功"),
        @ApiResponse(responseCode = "400", description = "操作未配置或目标调用失败"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:runtime:read 或操作声明的权限"),
        @ApiResponse(responseCode = "404", description = "数据源不存在或未发布")
    })
    @OperationLog(
            module = "低代码平台-数据源",
            type = OperationLog.OperationType.OTHER,
            description = "代理执行数据源操作",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> proxy(ServerRequest request) {
        String code = request.pathVariable("code");
        String operation = request.pathVariable("operation");
        String authorization = request.headers().firstHeader("Authorization");
        return currentUserId()
                .flatMap(userId -> parseBody(request, LowCodeDataSourceProxyRequest.class)
                        .flatMap(body -> lowCodeDataSourceService.proxy(code, operation, body, authorization, userId)))
                .flatMap(this::buildSuccess);
    }

    private Mono<Long> currentUserId() {
        return ReactiveSecurityContextHolder.getContext()
                .map(context -> context.getAuthentication() == null
                        ? null
                        : context.getAuthentication().getPrincipal())
                .filter(AuthenticatedUser.class::isInstance)
                .map(AuthenticatedUser.class::cast)
                .map(AuthenticatedUser::userId)
                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.UNAUTHORIZED, "未登录或登录已过期")));
    }

    /**
     * 解析可选整数查询参数。
     *
     * @param value 原始字符串
     * @return 解析结果，空或非法返回 {@code null}
     */
    private Integer parseOptionalInt(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
