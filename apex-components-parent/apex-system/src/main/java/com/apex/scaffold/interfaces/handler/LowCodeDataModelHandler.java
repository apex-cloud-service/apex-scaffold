package com.apex.scaffold.interfaces.handler;

import com.apex.scaffold.application.dto.lowcode.LowCodeDataDdlDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelExportDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelRequest;
import com.apex.scaffold.application.service.lowcode.LowCodeDataModelService;
import com.apex.scaffold.common.annotation.OperationLog;
import com.apex.scaffold.common.annotation.RequirePermission;
import com.apex.scaffold.common.dto.PageResponse;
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
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * 低代码数据模型元数据处理器（函数式端点）。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see LowCodeDataModelService
 */
@Component
@Tag(name = "后台-低代码平台-数据模型", description = "低代码数据模型元数据与 DDL 预览")
public class LowCodeDataModelHandler extends BaseHandler {

    /** 数据模型应用服务。 */
    private final LowCodeDataModelService lowCodeDataModelService;

    /**
     * 创建处理器。
     *
     * @param lowCodeDataModelService 数据模型应用服务
     * @param messageUtils 国际化消息工具
     * @param validator 校验器
     */
    public LowCodeDataModelHandler(
            LowCodeDataModelService lowCodeDataModelService, MessageUtils messageUtils, Validator validator) {
        super(messageUtils, validator);
        this.lowCodeDataModelService = lowCodeDataModelService;
    }

    /**
     * 分页查询数据模型列表。
     *
     * @param request HTTP 请求
     * @return 分页结果
     */
    @RequirePermission("lowcode:model:read")
    @Operation(operationId = "adminListLowcodeDataModels", summary = "查询数据模型列表", description = "分页查询当前租户低代码数据模型元数据")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "查询成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = PageResponse.class))),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:model:read 权限")
    })
    @OperationLog(
            module = "低代码平台-数据模型",
            type = OperationLog.OperationType.SELECT,
            description = "查询数据模型列表",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> list(ServerRequest request) {
        int page = safeParseInt(request.queryParam("page").orElse("1"), 1);
        int size = safeParseInt(request.queryParam("size").orElse("20"), 20);
        String keyword = request.queryParam("keyword").orElse(null);
        Integer status = parseOptionalInt(request.queryParam("status").orElse(null));
        return lowCodeDataModelService.list(keyword, status, page, size).flatMap(this::buildSuccess);
    }

    /**
     * 新增数据模型草稿。
     *
     * @param request HTTP 请求
     * @return 已创建的模型
     */
    @RequirePermission("lowcode:model:create")
    @Operation(operationId = "adminCreateLowcodeDataModel", summary = "新增数据模型", description = "创建低代码数据模型元数据草稿")
    @RequestBody(
            description = "数据模型创建请求",
            required = true,
            content =
                    @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = LowCodeDataModelRequest.class)))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "创建成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = LowCodeDataModelDTO.class))),
        @ApiResponse(responseCode = "400", description = "参数校验失败"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:model:create 权限")
    })
    @OperationLog(
            module = "低代码平台-数据模型",
            type = OperationLog.OperationType.INSERT,
            description = "新增数据模型",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> create(ServerRequest request) {
        return parseBody(request, LowCodeDataModelRequest.class)
                .flatMap(lowCodeDataModelService::create)
                .flatMap(this::buildSuccess);
    }

    /**
     * 按主键查询数据模型详情。
     *
     * @param request HTTP 请求
     * @return 模型详情
     */
    @RequirePermission("lowcode:model:read")
    @Operation(operationId = "adminGetLowcodeDataModel", summary = "查询数据模型详情", description = "按主键查询低代码数据模型元数据（含字段与关系）")
    @Parameter(
            name = "id",
            description = "模型ID",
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
                                schema = @Schema(implementation = LowCodeDataModelDTO.class))),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:model:read 权限"),
        @ApiResponse(responseCode = "404", description = "数据模型不存在")
    })
    @OperationLog(
            module = "低代码平台-数据模型",
            type = OperationLog.OperationType.SELECT,
            description = "查询数据模型详情",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> getById(ServerRequest request) {
        return lowCodeDataModelService.findById(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 更新数据模型草稿。
     *
     * @param request HTTP 请求
     * @return 更新后的模型
     */
    @RequirePermission("lowcode:model:update")
    @Operation(operationId = "adminUpdateLowcodeDataModel", summary = "更新数据模型", description = "更新低代码数据模型元数据草稿")
    @RequestBody(
            description = "数据模型更新请求",
            required = true,
            content =
                    @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = LowCodeDataModelRequest.class)))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "更新成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = LowCodeDataModelDTO.class))),
        @ApiResponse(responseCode = "400", description = "参数校验失败或乐观锁冲突"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:model:update 权限"),
        @ApiResponse(responseCode = "404", description = "数据模型不存在")
    })
    @OperationLog(
            module = "低代码平台-数据模型",
            type = OperationLog.OperationType.UPDATE,
            description = "更新数据模型",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> update(ServerRequest request) {
        Long id = requirePositiveId(request);
        return parseBody(request, LowCodeDataModelRequest.class)
                .flatMap(body -> lowCodeDataModelService.update(id, body))
                .flatMap(this::buildSuccess);
    }

    /**
     * 删除数据模型草稿。
     *
     * @param request HTTP 请求
     * @return 删除结果
     */
    @RequirePermission("lowcode:model:delete")
    @Operation(operationId = "adminDeleteLowcodeDataModel", summary = "删除数据模型", description = "删除低代码数据模型草稿（已发布模型不可删除）")
    @Parameter(
            name = "id",
            description = "模型ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "删除成功"),
        @ApiResponse(responseCode = "400", description = "模型已发布不可删除"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:model:delete 权限"),
        @ApiResponse(responseCode = "404", description = "数据模型不存在")
    })
    @OperationLog(
            module = "低代码平台-数据模型",
            type = OperationLog.OperationType.DELETE,
            description = "删除数据模型",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> delete(ServerRequest request) {
        return lowCodeDataModelService.delete(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 发布数据模型。
     *
     * @param request HTTP 请求
     * @return 发布后的模型
     */
    @RequirePermission("lowcode:model:publish")
    @Operation(operationId = "adminPublishLowcodeDataModel", summary = "发布数据模型", description = "发布低代码数据模型元数据")
    @Parameter(
            name = "id",
            description = "模型ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "发布成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = LowCodeDataModelDTO.class))),
        @ApiResponse(responseCode = "400", description = "模型无字段不可发布"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:model:publish 权限"),
        @ApiResponse(responseCode = "404", description = "数据模型不存在")
    })
    @OperationLog(
            module = "低代码平台-数据模型",
            type = OperationLog.OperationType.UPDATE,
            description = "发布数据模型",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> publish(ServerRequest request) {
        return lowCodeDataModelService.publish(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 预览数据模型 DDL。
     *
     * @param request HTTP 请求
     * @return MySQL 与 PostgreSQL DDL
     */
    @RequirePermission("lowcode:model:read")
    @Operation(
            operationId = "adminPreviewLowcodeDataModelDdl",
            summary = "预览数据模型 DDL",
            description = "生成 MySQL 与 PostgreSQL 建表 DDL")
    @Parameter(
            name = "id",
            description = "模型ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "生成成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = LowCodeDataDdlDTO.class))),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:model:read 权限"),
        @ApiResponse(responseCode = "404", description = "数据模型不存在")
    })
    @OperationLog(
            module = "低代码平台-数据模型",
            type = OperationLog.OperationType.SELECT,
            description = "预览数据模型 DDL",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> ddlPreview(ServerRequest request) {
        return lowCodeDataModelService.ddlPreview(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 导出数据模型 JSON 包。
     *
     * @param request HTTP 请求
     * @return 导出包
     */
    @RequirePermission("lowcode:model:read")
    @Operation(
            operationId = "adminExportLowcodeDataModels",
            summary = "导出数据模型",
            description = "导出当前租户全部数据模型元数据供 apex-generator --from-lowcode 使用")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "导出成功",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = LowCodeDataModelExportDTO.class))),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:model:read 权限")
    })
    @OperationLog(
            module = "低代码平台-数据模型",
            type = OperationLog.OperationType.SELECT,
            description = "导出数据模型",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> export(ServerRequest request) {
        return lowCodeDataModelService.export().flatMap(this::buildSuccess);
    }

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
