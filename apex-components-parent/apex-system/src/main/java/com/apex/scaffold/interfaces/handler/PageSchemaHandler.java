package com.apex.scaffold.interfaces.handler;

import com.apex.scaffold.application.dto.lowcode.PageSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.PageSchemaRequest;
import com.apex.scaffold.application.dto.lowcode.PublishedPageDTO;
import com.apex.scaffold.application.service.lowcode.PageSchemaService;
import com.apex.scaffold.common.annotation.OperationLog;
import com.apex.scaffold.common.annotation.RequirePermission;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.interfaces.util.MessageUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * 低代码页面元数据处理器（函数式端点）。
 *
 * <p>提供页面 Schema 的增删改查、按编码查询、发布、下线与已发布页面清单 API，
 * 所有端点要求 {@code lowcode:page:*} 权限；写操作记录操作日志。</p>
 *
 * <h2>职责范围</h2>
 * <ul>
 *   <li>GET /admin-api/v1/lowcode/pages - 分页查询页面列表</li>
 *   <li>POST /admin-api/v1/lowcode/pages - 新增页面草稿</li>
 *   <li>GET /admin-api/v1/lowcode/pages/published - 查询已发布页面清单</li>
 *   <li>GET /admin-api/v1/lowcode/pages/{id} - 按主键查询页面</li>
 *   <li>PUT /admin-api/v1/lowcode/pages/{id} - 更新页面草稿</li>
 *   <li>DELETE /admin-api/v1/lowcode/pages/{id} - 删除页面</li>
 *   <li>POST /admin-api/v1/lowcode/pages/{id}/publish - 发布页面</li>
 *   <li>POST /admin-api/v1/lowcode/pages/{id}/unpublish - 下线页面</li>
 *   <li>GET /admin-api/v1/lowcode/pages/by-code/{code} - 按编码查询页面</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see PageSchemaService
 * @see LowCodeRouter
 */
@Component
@Tag(name = "后台-低代码平台-页面", description = "低代码页面 Schema 管理")
public class PageSchemaHandler extends BaseHandler {

    /**
     * 草稿状态查询参数值。
     */
    private static final String STATUS_DRAFT_PARAM = "0";

    /**
     * 已发布状态查询参数值。
     */
    private static final String STATUS_PUBLISHED_PARAM = "1";

    /**
     * 页面 Schema 应用服务。
     */
    private final PageSchemaService pageSchemaService;

    /**
     * 创建低代码页面处理器。
     *
     * @param pageSchemaService 页面 Schema 应用服务
     * @param messageUtils 国际化消息工具
     * @param validator Jakarta Bean Validation 校验器
     */
    public PageSchemaHandler(PageSchemaService pageSchemaService, MessageUtils messageUtils, Validator validator) {
        super(messageUtils, validator);
        this.pageSchemaService = pageSchemaService;
    }

    /**
     * 分页查询页面列表。
     *
     * <p>读取可选查询参数 page/size（缺省 1/20）、keyword（编码或名称模糊匹配）与
     * status（0 草稿 / 1 已发布），委托应用服务分页查询。</p>
     *
     * @param request HTTP 请求，支持分页与过滤参数
     * @return 带 traceId 的统一成功响应，data 为页面分页结果
     */
    @RequirePermission("lowcode:page:read")
    @Operation(
            operationId = "adminListLowcodePages",
            summary = "查询页面列表",
            description = "分页查询当前租户的低代码页面 Schema 元数据，支持关键字与发布状态过滤")
    @Parameters({
        @Parameter(
                name = "page",
                description = "页码（从1开始）",
                in = ParameterIn.QUERY,
                schema = @Schema(type = "integer", example = "1")),
        @Parameter(
                name = "size",
                description = "每页数量",
                in = ParameterIn.QUERY,
                schema = @Schema(type = "integer", example = "20")),
        @Parameter(
                name = "keyword",
                description = "关键字（匹配编码或名称）",
                in = ParameterIn.QUERY,
                schema = @Schema(type = "string")),
        @Parameter(
                name = "status",
                description = "发布状态：0 草稿 / 1 已发布",
                in = ParameterIn.QUERY,
                schema = @Schema(type = "integer", example = "0"))
    })
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "查询成功，data 为页面分页结果",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = PageResponse.class))),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:read 权限")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.SELECT,
            description = "查询页面列表",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> list(ServerRequest request) {
        int page = safeParseInt(request.queryParam("page").orElse("1"), 1);
        int size = safeParseInt(request.queryParam("size").orElse("20"), 20);
        String keyword = request.queryParam("keyword").orElse(null);
        Integer status = parseOptionalStatus(request.queryParam("status").orElse(null));
        return pageSchemaService.list(keyword, status, page, size).flatMap(this::buildSuccess);
    }

    /**
     * 新增页面草稿。
     *
     * <p>解析并校验 {@link PageSchemaRequest} 后委托应用服务创建，schema 结构与编码唯一性
     * 由服务层校验。</p>
     *
     * @param request HTTP 请求，请求体包含页面编码、名称、路由、Schema JSON 等
     * @return 带 traceId 的统一成功响应，data 为已创建的页面 DTO
     */
    @RequirePermission("lowcode:page:create")
    @Operation(
            operationId = "adminCreateLowcodePage",
            summary = "新增页面",
            description = "创建低代码页面草稿，校验 schema JSON 白名单结构与租户内编码唯一性")
    @RequestBody(
            description = "页面创建请求信息",
            required = true,
            content =
                    @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PageSchemaRequest.class)))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "创建成功，data 为已创建的页面",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = PageSchemaDTO.class))),
        @ApiResponse(responseCode = "400", description = "参数校验失败或 schema 非法"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:create 权限")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.INSERT,
            description = "新增页面",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> create(ServerRequest request) {
        return parseBody(request, PageSchemaRequest.class)
                .flatMap(pageSchemaService::create)
                .flatMap(this::buildSuccess);
    }

    /**
     * 按主键查询页面。
     *
     * <p>解析路径正整数 {@code id}，委托应用服务查询当前租户下的页面，不存在时返回 404 业务异常。</p>
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 带 traceId 的统一成功响应，data 为页面 DTO
     */
    @RequirePermission("lowcode:page:read")
    @Operation(operationId = "adminGetLowcodePage", summary = "查询页面详情", description = "按主键查询当前租户的低代码页面 Schema 元数据")
    @Parameter(
            name = "id",
            description = "页面ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "查询成功，data 为页面详情",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = PageSchemaDTO.class))),
        @ApiResponse(responseCode = "400", description = "参数错误，ID必须为正整数"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:read 权限"),
        @ApiResponse(responseCode = "404", description = "页面不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.SELECT,
            description = "查询页面详情",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> getById(ServerRequest request) {
        return pageSchemaService.findById(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 按编码查询页面。
     *
     * <p>解析路径参数 {@code code}，委托应用服务查询当前租户下的页面，不存在时返回 404 业务异常。</p>
     *
     * @param request HTTP 请求，路径参数 {@code code} 为页面编码
     * @return 带 traceId 的统一成功响应，data 为页面 DTO
     */
    @RequirePermission("lowcode:runtime:read")
    @Operation(
            operationId = "adminGetLowcodePageByCode",
            summary = "按编码查询页面",
            description = "按页面编码查询当前租户的低代码页面 Schema 元数据")
    @Parameter(
            name = "code",
            description = "页面编码",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "string"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "查询成功，data 为页面详情",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = PageSchemaDTO.class))),
        @ApiResponse(responseCode = "400", description = "参数错误，编码不能为空"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:read 权限"),
        @ApiResponse(responseCode = "404", description = "页面不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.SELECT,
            description = "按编码查询页面",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> getByCode(ServerRequest request) {
        return pageSchemaService
                .getByCode(request.pathVariable("code"))
                .flatMap(dto ->
                        buildSuccessWithEtag(request, dto, "page-" + dto.getCode() + "-" + dto.getReleaseVersion()));
    }

    /**
     * 查询已发布页面清单。
     *
     * <p>返回当前租户已发布页面的轻量摘要（编码、名称、路由路径、图标、权限码），
     * 供前端动态路由注册使用。</p>
     *
     * @param request HTTP 请求
     * @return 带 traceId 的统一成功响应，data 为已发布页面摘要列表
     */
    @RequirePermission("lowcode:runtime:read")
    @Operation(
            operationId = "adminListPublishedLowcodePages",
            summary = "查询已发布页面清单",
            description = "查询当前租户已发布低代码页面的轻量摘要，供前端动态路由注册")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "查询成功，data 为已发布页面摘要列表",
                content =
                        @Content(
                                mediaType = "application/json",
                                array = @ArraySchema(schema = @Schema(implementation = PublishedPageDTO.class)))),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:read 权限")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.SELECT,
            description = "查询已发布页面清单",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> published(ServerRequest request) {
        return pageSchemaService
                .publishedList()
                .flatMap(list -> buildSuccessWithEtag(request, list, publishedEtag(list)));
    }

    /**
     * 校验页面工作副本是否可发布。
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 校验结果（valid + errors）
     */
    @RequirePermission("lowcode:page:update")
    @Operation(
            operationId = "adminValidateLowcodePage",
            summary = "校验页面",
            description = "校验低代码页面工作副本是否满足发布要求，返回错误路径与信息")
    @Parameter(
            name = "id",
            description = "页面ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "校验完成"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:update 权限"),
        @ApiResponse(responseCode = "404", description = "页面不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.SELECT,
            description = "校验页面",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> validate(ServerRequest request) {
        return pageSchemaService.validate(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 查询页面发布版本历史。
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 版本历史摘要列表
     */
    @RequirePermission("lowcode:page:read")
    @Operation(operationId = "adminListLowcodePageReleases", summary = "查询页面发布版本历史", description = "查询低代码页面的历史发布快照摘要列表")
    @Parameter(
            name = "id",
            description = "页面ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:read 权限"),
        @ApiResponse(responseCode = "404", description = "页面不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.SELECT,
            description = "查询页面发布版本历史",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> releases(ServerRequest request) {
        return pageSchemaService.releases(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 查询页面指定发布版本快照。
     *
     * @param request HTTP 请求，路径参数 {@code id} 与 {@code version}
     * @return 快照详情
     */
    @RequirePermission("lowcode:page:read")
    @Operation(
            operationId = "adminGetLowcodePageRelease",
            summary = "查询页面指定发布版本",
            description = "查询低代码页面指定发布版本的 Schema 与元数据快照")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:read 权限"),
        @ApiResponse(responseCode = "404", description = "页面或版本不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.SELECT,
            description = "查询页面指定发布版本",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> release(ServerRequest request) {
        return pageSchemaService
                .release(requirePositiveId(request), requirePositivePathVariable(request, "version"))
                .flatMap(this::buildSuccess);
    }

    /**
     * 对比页面两个发布版本的结构差异。
     *
     * @param request HTTP 请求，查询参数 {@code from} 与 {@code to}
     * @return 差异结果
     */
    @RequirePermission("lowcode:page:read")
    @Operation(
            operationId = "adminDiffLowcodePageReleases",
            summary = "对比页面发布版本差异",
            description = "按 JSON 路径对比低代码页面两个发布版本的结构差异")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "对比成功"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:read 权限"),
        @ApiResponse(responseCode = "404", description = "页面或版本不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.SELECT,
            description = "对比页面发布版本差异",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> diff(ServerRequest request) {
        return pageSchemaService
                .diff(
                        requirePositiveId(request),
                        requirePositiveQuery(request, "from"),
                        requirePositiveQuery(request, "to"))
                .flatMap(this::buildSuccess);
    }

    /**
     * 回滚页面到指定历史版本。
     *
     * @param request HTTP 请求，路径参数 {@code id} 与 {@code version}
     * @return 回滚后的页面 DTO
     */
    @RequirePermission("lowcode:page:publish")
    @Operation(operationId = "adminRollbackLowcodePage", summary = "回滚页面版本", description = "以指定历史快照生成新的发布版本，不覆盖历史记录")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "回滚成功"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:publish 权限"),
        @ApiResponse(responseCode = "404", description = "页面或版本不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.UPDATE,
            description = "回滚页面版本",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> rollback(ServerRequest request) {
        return pageSchemaService
                .rollback(requirePositiveId(request), requirePositivePathVariable(request, "version"))
                .flatMap(this::buildSuccess);
    }

    /**
     * 克隆页面为新的草稿。
     *
     * @param request HTTP 请求，路径参数 {@code id}
     * @return 新页面 DTO
     */
    @RequirePermission("lowcode:page:create")
    @Operation(operationId = "adminCloneLowcodePage", summary = "克隆页面", description = "复制低代码页面工作副本为新的草稿")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "克隆成功"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:create 权限"),
        @ApiResponse(responseCode = "404", description = "页面不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.INSERT,
            description = "克隆页面",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> cloneSchema(ServerRequest request) {
        return pageSchemaService.cloneSchema(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 更新页面草稿。
     *
     * <p>解析路径正整数 {@code id} 与 {@link PageSchemaRequest}，委托应用服务按 ID 更新页面。</p>
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数，请求体包含更新信息
     * @return 带 traceId 的统一成功响应，data 为已更新的页面 DTO
     */
    @RequirePermission("lowcode:page:update")
    @Operation(
            operationId = "adminUpdateLowcodePage",
            summary = "更新页面",
            description = "更新低代码页面草稿的名称、路由、图标、权限码、Schema JSON 与描述")
    @Parameter(
            name = "id",
            description = "页面ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @RequestBody(
            description = "页面更新请求信息",
            required = true,
            content =
                    @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PageSchemaRequest.class)))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "更新成功，data 为已更新的页面",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = PageSchemaDTO.class))),
        @ApiResponse(responseCode = "400", description = "参数校验失败或 schema 非法"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:update 权限"),
        @ApiResponse(responseCode = "404", description = "页面不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.UPDATE,
            description = "更新页面",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> update(ServerRequest request) {
        Long id = requirePositiveId(request);
        return parseBody(request, PageSchemaRequest.class)
                .flatMap(body -> pageSchemaService.update(id, body))
                .flatMap(this::buildSuccess);
    }

    /**
     * 删除页面。
     *
     * <p>解析路径正整数 {@code id}，委托应用服务删除后返回 {@code {"deleted": 是否删除成功}}；
     * 已发布的页面需先下线，页面不存在时返回 404 业务异常。</p>
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 带 traceId 的统一成功响应，data 为 {@code {"deleted": 是否删除成功}}
     */
    @RequirePermission("lowcode:page:delete")
    @Operation(operationId = "adminDeleteLowcodePage", summary = "删除页面", description = "删除指定的低代码页面草稿，已发布的页面需先下线")
    @Parameter(
            name = "id",
            description = "页面ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "删除成功，data 为 {\"deleted\": 是否删除成功}",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema =
                                        @Schema(
                                                type = "object",
                                                additionalProperties = Schema.AdditionalPropertiesValue.TRUE))),
        @ApiResponse(responseCode = "400", description = "参数错误，ID必须为正整数或页面已发布"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:delete 权限"),
        @ApiResponse(responseCode = "404", description = "页面不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.DELETE,
            description = "删除页面",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> delete(ServerRequest request) {
        return pageSchemaService
                .delete(requirePositiveId(request))
                .flatMap(deleted -> buildSuccess(Map.of("deleted", deleted)));
    }

    /**
     * 发布页面。
     *
     * <p>解析路径正整数 {@code id}，校验 schema 合法性后将状态置为已发布。</p>
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 带 traceId 的统一成功响应，data 为发布后的页面 DTO
     */
    @RequirePermission("lowcode:page:publish")
    @Operation(operationId = "adminPublishLowcodePage", summary = "发布页面", description = "发布低代码页面，校验 schema 合法性")
    @Parameter(
            name = "id",
            description = "页面ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "发布成功，data 为发布后的页面",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = PageSchemaDTO.class))),
        @ApiResponse(responseCode = "400", description = "参数错误或 schema 非法"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:publish 权限"),
        @ApiResponse(responseCode = "404", description = "页面不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.UPDATE,
            description = "发布页面",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> publish(ServerRequest request) {
        return pageSchemaService.publish(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 下线页面。
     *
     * <p>解析路径正整数 {@code id}，将已发布页面状态回退为草稿。</p>
     *
     * @param request HTTP 请求，路径参数 {@code id} 必须为正整数
     * @return 带 traceId 的统一成功响应，data 为下线后的页面 DTO
     */
    @RequirePermission("lowcode:page:publish")
    @Operation(operationId = "adminUnpublishLowcodePage", summary = "下线页面", description = "下线低代码页面，将状态回退为草稿")
    @Parameter(
            name = "id",
            description = "页面ID",
            required = true,
            in = ParameterIn.PATH,
            schema = @Schema(type = "integer", format = "int64"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "下线成功，data 为下线后的页面",
                content =
                        @Content(
                                mediaType = "application/json",
                                schema = @Schema(implementation = PageSchemaDTO.class))),
        @ApiResponse(responseCode = "400", description = "参数错误"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:page:publish 权限"),
        @ApiResponse(responseCode = "404", description = "页面不存在")
    })
    @OperationLog(
            module = "低代码平台-页面",
            type = OperationLog.OperationType.UPDATE,
            description = "下线页面",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> unpublish(ServerRequest request) {
        return pageSchemaService.unpublish(requirePositiveId(request)).flatMap(this::buildSuccess);
    }

    /**
     * 计算已发布页面清单 ETag（按编码与版本号排序拼接后哈希）。
     *
     * @param list 已发布页面摘要列表
     * @return ETag 原始值
     */
    private String publishedEtag(List<PublishedPageDTO> list) {
        StringBuilder builder = new StringBuilder();
        list.stream()
                .map(item -> item.getCode() + ":" + item.getReleaseVersion())
                .sorted()
                .forEach(item -> builder.append(item).append('|'));
        return "pages-" + Integer.toHexString(builder.toString().hashCode());
    }

    /**
     * 解析路径参数中的正版本号。
     *
     * @param request HTTP 请求
     * @param name 路径参数名
     * @return 正整数版本号
     */
    private Integer requirePositivePathVariable(ServerRequest request, String name) {
        Integer value = safeParseInt(request.pathVariable(name), -1);
        if (value <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, name + "格式错误");
        }
        return value;
    }

    /**
     * 解析查询参数中的正版本号。
     *
     * @param request HTTP 请求
     * @param name 查询参数名
     * @return 正整数版本号
     */
    private Integer requirePositiveQuery(ServerRequest request, String name) {
        Integer value = safeParseInt(request.queryParam(name).orElse(null), -1);
        if (value <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, name + "格式错误");
        }
        return value;
    }

    /**
     * 解析可选发布状态查询参数。
     *
     * @param value 状态字符串，可为空
     * @return 合法状态值（0 或 1），为空或非法时返回 {@code null}
     */
    private Integer parseOptionalStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (STATUS_DRAFT_PARAM.equals(trimmed)) {
            return 0;
        }
        if (STATUS_PUBLISHED_PARAM.equals(trimmed)) {
            return 1;
        }
        return null;
    }
}
