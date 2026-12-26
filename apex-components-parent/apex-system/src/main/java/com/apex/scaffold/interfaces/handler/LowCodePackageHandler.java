package com.apex.scaffold.interfaces.handler;

import com.apex.scaffold.application.dto.lowcode.LowCodeImportRequest;
import com.apex.scaffold.application.service.lowcode.LowCodePackageService;
import com.apex.scaffold.common.annotation.OperationLog;
import com.apex.scaffold.common.annotation.RequirePermission;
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
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * 低代码 Schema 导出、导入与模板处理器（函数式端点）。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Component
@Tag(name = "后台-低代码平台-导入导出", description = "低代码 Schema 导出、导入与模板")
public class LowCodePackageHandler extends BaseHandler {

    /** 导入导出与模板应用服务。 */
    private final LowCodePackageService lowCodePackageService;

    /**
     * 创建处理器。
     *
     * @param lowCodePackageService 导入导出与模板应用服务
     * @param messageUtils 国际化消息工具
     * @param validator Bean 校验器
     */
    public LowCodePackageHandler(
            LowCodePackageService lowCodePackageService, MessageUtils messageUtils, Validator validator) {
        super(messageUtils, validator);
        this.lowCodePackageService = lowCodePackageService;
    }

    /**
     * 导出表单与页面工作副本为 JSON 包。
     *
     * @param request HTTP 请求，可选查询参数 {@code codes}（逗号分隔，形如 form:code,page:code）
     * @return 导出包
     */
    @RequirePermission("lowcode:form:read")
    @Operation(
            operationId = "adminExportLowcodeSchemas",
            summary = "导出低代码 Schema",
            description = "导出当前租户的表单与页面工作副本，支持按 codes 过滤")
    @Parameter(
            name = "codes",
            description = "导出编码列表，逗号分隔，形如 form:code,page:code；为空时导出全部",
            in = ParameterIn.QUERY,
            schema = @Schema(type = "string"))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "导出成功"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:form:read 权限")
    })
    @OperationLog(
            module = "低代码平台-导入导出",
            type = OperationLog.OperationType.SELECT,
            description = "导出低代码 Schema",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> export(ServerRequest request) {
        List<String> codes = request.queryParam("codes")
                .filter(value -> !value.isBlank())
                .map(value -> Arrays.asList(value.split(",")))
                .orElse(List.of());
        return lowCodePackageService.exportPackage(codes).flatMap(this::buildSuccess);
    }

    /**
     * 导入低代码 Schema 导出包。
     *
     * @param request HTTP 请求，请求体为 {@link LowCodeImportRequest}
     * @return 导入结果
     */
    @RequirePermission("lowcode:form:create")
    @Operation(
            operationId = "adminImportLowcodeSchemas",
            summary = "导入低代码 Schema",
            description = "导入低代码 Schema 导出包，支持 NEW 与 OVERWRITE_DRAFT 两种模式")
    @RequestBody(
            description = "导入请求",
            required = true,
            content =
                    @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = LowCodeImportRequest.class)))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "导入完成"),
        @ApiResponse(responseCode = "400", description = "参数校验失败"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:form:create 权限")
    })
    @OperationLog(
            module = "低代码平台-导入导出",
            type = OperationLog.OperationType.INSERT,
            description = "导入低代码 Schema",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> importPackage(ServerRequest request) {
        return parseBody(request, LowCodeImportRequest.class)
                .flatMap(lowCodePackageService::importPackage)
                .flatMap(this::buildSuccess);
    }

    /**
     * 查询低代码内置模板。
     *
     * @param request HTTP 请求
     * @return 模板列表
     */
    @RequirePermission("lowcode:form:read")
    @Operation(operationId = "adminListLowcodeTemplates", summary = "查询低代码内置模板", description = "返回低代码表单与页面内置模板列表")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:form:read 权限")
    })
    @OperationLog(
            module = "低代码平台-导入导出",
            type = OperationLog.OperationType.SELECT,
            description = "查询低代码内置模板",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> templates(ServerRequest request) {
        return buildSuccess(lowCodePackageService.templates());
    }

    /**
     * 查询内置应用模板（数据模型 + 表单 + 页面资产包）。
     *
     * @param request HTTP 请求
     * @return 应用模板列表
     */
    @RequirePermission("lowcode:form:read")
    @Operation(
            operationId = "adminListLowcodeAppTemplates",
            summary = "查询应用模板",
            description = "返回内置低代码应用资产包（模型 + 表单 + 页面）")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:form:read 权限")
    })
    @OperationLog(
            module = "低代码平台-导入导出",
            type = OperationLog.OperationType.SELECT,
            description = "查询应用模板",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> appTemplates(ServerRequest request) {
        return buildSuccess(lowCodePackageService.appTemplates());
    }

    /**
     * 按应用模板键一键落库创建数据模型、表单与页面草稿。
     *
     * @param request HTTP 请求，路径参数 {@code key} 为应用模板键
     * @return 实例化结果
     */
    @RequirePermission("lowcode:form:create")
    @Operation(
            operationId = "adminInstantiateLowcodeAppTemplate",
            summary = "实例化应用模板",
            description = "按应用模板键创建数据模型、表单与页面草稿")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "实例化成功"),
        @ApiResponse(responseCode = "400", description = "模板不存在或参数非法"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:form:create 权限")
    })
    @OperationLog(module = "低代码平台-导入导出", type = OperationLog.OperationType.INSERT, description = "实例化应用模板")
    public Mono<ServerResponse> instantiateAppTemplate(ServerRequest request) {
        return lowCodePackageService
                .instantiateAppTemplate(request.pathVariable("key"))
                .flatMap(this::buildSuccess);
    }
}
