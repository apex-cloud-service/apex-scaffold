package com.apex.scaffold.interfaces.router;

import static org.springdoc.core.fn.builders.apiresponse.Builder.responseBuilder;
import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;
import static org.springdoc.core.fn.builders.requestbody.Builder.requestBodyBuilder;

import com.apex.scaffold.interfaces.handler.FormSchemaHandler;
import com.apex.scaffold.interfaces.handler.LowCodeDataModelHandler;
import com.apex.scaffold.interfaces.handler.LowCodeDataSourceHandler;
import com.apex.scaffold.interfaces.handler.LowCodeMaterialHandler;
import com.apex.scaffold.interfaces.handler.LowCodePackageHandler;
import com.apex.scaffold.interfaces.handler.PageSchemaHandler;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import org.springdoc.core.annotations.RouterOperation;
import org.springdoc.core.annotations.RouterOperations;
import org.springdoc.webflux.core.fn.SpringdocRouteBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * 低代码平台管理端路由配置。
 *
 * <p>提供低代码表单元数据与页面元数据的增删改查、发布、下线与只读查询路由注册。
 * 所有路由基于函数式端点模式实现，统一使用 {@code /admin-api/v1/lowcode} 前缀。</p>
 *
 * <h2>职责范围</h2>
 * <ul>
 *   <li><b>表单元数据</b> - {@link FormSchemaHandler}</li>
 *   <ul>
 *     <li>GET /admin-api/v1/lowcode/forms - 分页查询表单列表（lowcode:form:read）</li>
 *     <li>POST /admin-api/v1/lowcode/forms - 新增表单草稿（lowcode:form:create）</li>
 *     <li>GET /admin-api/v1/lowcode/forms/by-code/{code} - 按编码查询表单（lowcode:form:read）</li>
 *     <li>GET /admin-api/v1/lowcode/forms/{id} - 按主键查询表单（lowcode:form:read）</li>
 *     <li>PUT /admin-api/v1/lowcode/forms/{id} - 更新表单草稿（lowcode:form:update）</li>
 *     <li>DELETE /admin-api/v1/lowcode/forms/{id} - 删除表单（lowcode:form:delete）</li>
 *     <li>POST /admin-api/v1/lowcode/forms/{id}/publish - 发布表单（lowcode:form:publish）</li>
 *     <li>POST /admin-api/v1/lowcode/forms/{id}/unpublish - 下线表单（lowcode:form:publish）</li>
 *   </ul>
 *   <li><b>页面元数据</b> - {@link PageSchemaHandler}</li>
 *   <ul>
 *     <li>GET /admin-api/v1/lowcode/pages - 分页查询页面列表（lowcode:page:read）</li>
 *     <li>POST /admin-api/v1/lowcode/pages - 新增页面草稿（lowcode:page:create）</li>
 *     <li>GET /admin-api/v1/lowcode/pages/published - 查询已发布页面清单（lowcode:page:read）</li>
 *     <li>GET /admin-api/v1/lowcode/pages/by-code/{code} - 按编码查询页面（lowcode:page:read）</li>
 *     <li>GET /admin-api/v1/lowcode/pages/{id} - 按主键查询页面（lowcode:page:read）</li>
 *     <li>PUT /admin-api/v1/lowcode/pages/{id} - 更新页面草稿（lowcode:page:update）</li>
 *     <li>DELETE /admin-api/v1/lowcode/pages/{id} - 删除页面（lowcode:page:delete）</li>
 *     <li>POST /admin-api/v1/lowcode/pages/{id}/publish - 发布页面（lowcode:page:publish）</li>
 *     <li>POST /admin-api/v1/lowcode/pages/{id}/unpublish - 下线页面（lowcode:page:publish）</li>
 *   </ul>
 * </ul>
 *
 * <p>注意：{@code GET /pages/published} 与 {@code GET /pages/{id}} 同段位，固定路径必须在路径变量之前注册。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Configuration
public class LowCodeRouter {

    /**
     * 低代码平台管理端路由前缀。
     */
    private static final String BASE = "/admin-api/v1/lowcode";

    /**
     * 配置低代码平台管理端路由，包括表单 Schema 与页面 Schema 管理。
     *
     * @param formSchemaHandler 表单 Schema 处理器
     * @param pageSchemaHandler 页面 Schema 处理器
     * @param lowCodePackageHandler 低代码发布包处理器
     * @param lowCodeDataSourceHandler 低代码数据源处理器
     * @param lowCodeMaterialHandler 低代码物料处理器
     * @param lowCodeDataModelHandler 低代码数据模型处理器
     * @return 路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms",
                method = RequestMethod.GET,
                beanClass = FormSchemaHandler.class,
                beanMethod = "list"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms",
                method = RequestMethod.POST,
                beanClass = FormSchemaHandler.class,
                beanMethod = "create"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/by-code/{code}",
                method = RequestMethod.GET,
                beanClass = FormSchemaHandler.class,
                beanMethod = "getByCode"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}",
                method = RequestMethod.GET,
                beanClass = FormSchemaHandler.class,
                beanMethod = "getById"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}",
                method = RequestMethod.PUT,
                beanClass = FormSchemaHandler.class,
                beanMethod = "update"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}",
                method = RequestMethod.DELETE,
                beanClass = FormSchemaHandler.class,
                beanMethod = "delete"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}/publish",
                method = RequestMethod.POST,
                beanClass = FormSchemaHandler.class,
                beanMethod = "publish"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}/unpublish",
                method = RequestMethod.POST,
                beanClass = FormSchemaHandler.class,
                beanMethod = "unpublish"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages",
                method = RequestMethod.GET,
                beanClass = PageSchemaHandler.class,
                beanMethod = "list"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages",
                method = RequestMethod.POST,
                beanClass = PageSchemaHandler.class,
                beanMethod = "create"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/published",
                method = RequestMethod.GET,
                beanClass = PageSchemaHandler.class,
                beanMethod = "published"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/by-code/{code}",
                method = RequestMethod.GET,
                beanClass = PageSchemaHandler.class,
                beanMethod = "getByCode"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}",
                method = RequestMethod.GET,
                beanClass = PageSchemaHandler.class,
                beanMethod = "getById"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}",
                method = RequestMethod.PUT,
                beanClass = PageSchemaHandler.class,
                beanMethod = "update"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}",
                method = RequestMethod.DELETE,
                beanClass = PageSchemaHandler.class,
                beanMethod = "delete"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}/publish",
                method = RequestMethod.POST,
                beanClass = PageSchemaHandler.class,
                beanMethod = "publish"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}/unpublish",
                method = RequestMethod.POST,
                beanClass = PageSchemaHandler.class,
                beanMethod = "unpublish"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/published",
                method = RequestMethod.GET,
                beanClass = FormSchemaHandler.class,
                beanMethod = "published"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}/validate",
                method = RequestMethod.POST,
                beanClass = FormSchemaHandler.class,
                beanMethod = "validate"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}/releases",
                method = RequestMethod.GET,
                beanClass = FormSchemaHandler.class,
                beanMethod = "releases"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}/releases/diff",
                method = RequestMethod.GET,
                beanClass = FormSchemaHandler.class,
                beanMethod = "diff"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}/releases/{version}",
                method = RequestMethod.GET,
                beanClass = FormSchemaHandler.class,
                beanMethod = "release"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}/rollback/{version}",
                method = RequestMethod.POST,
                beanClass = FormSchemaHandler.class,
                beanMethod = "rollback"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/forms/{id}/clone",
                method = RequestMethod.POST,
                beanClass = FormSchemaHandler.class,
                beanMethod = "cloneSchema"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}/validate",
                method = RequestMethod.POST,
                beanClass = PageSchemaHandler.class,
                beanMethod = "validate"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}/releases",
                method = RequestMethod.GET,
                beanClass = PageSchemaHandler.class,
                beanMethod = "releases"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}/releases/diff",
                method = RequestMethod.GET,
                beanClass = PageSchemaHandler.class,
                beanMethod = "diff"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}/releases/{version}",
                method = RequestMethod.GET,
                beanClass = PageSchemaHandler.class,
                beanMethod = "release"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}/rollback/{version}",
                method = RequestMethod.POST,
                beanClass = PageSchemaHandler.class,
                beanMethod = "rollback"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/pages/{id}/clone",
                method = RequestMethod.POST,
                beanClass = PageSchemaHandler.class,
                beanMethod = "cloneSchema"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/export",
                method = RequestMethod.GET,
                beanClass = LowCodePackageHandler.class,
                beanMethod = "export"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/import",
                method = RequestMethod.POST,
                beanClass = LowCodePackageHandler.class,
                beanMethod = "importPackage"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/templates",
                method = RequestMethod.GET,
                beanClass = LowCodePackageHandler.class,
                beanMethod = "templates"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/app-templates",
                method = RequestMethod.GET,
                beanClass = LowCodePackageHandler.class,
                beanMethod = "appTemplates"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/app-templates/{key}/instantiate",
                method = RequestMethod.POST,
                beanClass = LowCodePackageHandler.class,
                beanMethod = "instantiateAppTemplate"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-sources",
                method = RequestMethod.GET,
                beanClass = LowCodeDataSourceHandler.class,
                beanMethod = "list"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-sources",
                method = RequestMethod.POST,
                beanClass = LowCodeDataSourceHandler.class,
                beanMethod = "create"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-sources/by-code/{code}",
                method = RequestMethod.GET,
                beanClass = LowCodeDataSourceHandler.class,
                beanMethod = "getByCode"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-sources/{id}",
                method = RequestMethod.GET,
                beanClass = LowCodeDataSourceHandler.class,
                beanMethod = "getById"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-sources/{id}",
                method = RequestMethod.PUT,
                beanClass = LowCodeDataSourceHandler.class,
                beanMethod = "update"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-sources/{id}",
                method = RequestMethod.DELETE,
                beanClass = LowCodeDataSourceHandler.class,
                beanMethod = "delete"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-sources/{id}/publish",
                method = RequestMethod.POST,
                beanClass = LowCodeDataSourceHandler.class,
                beanMethod = "publish"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-sources/{id}/unpublish",
                method = RequestMethod.POST,
                beanClass = LowCodeDataSourceHandler.class,
                beanMethod = "unpublish"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/materials",
                method = RequestMethod.GET,
                beanClass = LowCodeMaterialHandler.class,
                beanMethod = "list"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-sources/by-code/{code}/proxy/{operation}",
                method = RequestMethod.POST,
                beanClass = LowCodeDataSourceHandler.class,
                beanMethod = "proxy"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-models",
                method = RequestMethod.GET,
                beanClass = LowCodeDataModelHandler.class,
                beanMethod = "list"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-models",
                method = RequestMethod.POST,
                beanClass = LowCodeDataModelHandler.class,
                beanMethod = "create"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-models/export",
                method = RequestMethod.GET,
                beanClass = LowCodeDataModelHandler.class,
                beanMethod = "export"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-models/{id}",
                method = RequestMethod.GET,
                beanClass = LowCodeDataModelHandler.class,
                beanMethod = "getById"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-models/{id}",
                method = RequestMethod.PUT,
                beanClass = LowCodeDataModelHandler.class,
                beanMethod = "update"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-models/{id}",
                method = RequestMethod.DELETE,
                beanClass = LowCodeDataModelHandler.class,
                beanMethod = "delete"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-models/{id}/publish",
                method = RequestMethod.POST,
                beanClass = LowCodeDataModelHandler.class,
                beanMethod = "publish"),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data-models/{id}/ddl-preview",
                method = RequestMethod.POST,
                beanClass = LowCodeDataModelHandler.class,
                beanMethod = "ddlPreview")
    })
    @Bean
    @SuppressWarnings("PMD.MethodTooLongRule")
    public RouterFunction<ServerResponse> lowCodeRoutes(
            FormSchemaHandler formSchemaHandler,
            PageSchemaHandler pageSchemaHandler,
            LowCodePackageHandler lowCodePackageHandler,
            LowCodeDataSourceHandler lowCodeDataSourceHandler,
            LowCodeMaterialHandler lowCodeMaterialHandler,
            LowCodeDataModelHandler lowCodeDataModelHandler) {
        return SpringdocRouteBuilder.route()
                .GET(
                        BASE + "/forms",
                        formSchemaHandler::list,
                        ops -> ops.operationId("adminListLowcodeForms")
                                .summary("查询表单列表")
                                .tag("后台-低代码平台-表单")
                                .parameter(parameterBuilder()
                                        .name("page")
                                        .description("页码")
                                        .in(ParameterIn.QUERY)
                                        .example("1"))
                                .parameter(parameterBuilder()
                                        .name("size")
                                        .description("每页数量")
                                        .in(ParameterIn.QUERY)
                                        .example("20"))
                                .parameter(parameterBuilder()
                                        .name("keyword")
                                        .description("关键字（匹配编码或名称）")
                                        .in(ParameterIn.QUERY))
                                .parameter(parameterBuilder()
                                        .name("status")
                                        .description("发布状态：0 草稿 / 1 已发布")
                                        .in(ParameterIn.QUERY))
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .POST(
                        BASE + "/forms",
                        formSchemaHandler::create,
                        ops -> ops.operationId("adminCreateLowcodeForm")
                                .summary("新增表单")
                                .tag("后台-低代码平台-表单")
                                .requestBody(requestBodyBuilder()
                                        .description("表单创建请求信息")
                                        .required(true)
                                        .content(org.springdoc.core.fn.builders.content.Builder.contentBuilder()
                                                .mediaType(MediaType.APPLICATION_JSON_VALUE)))
                                .response(responseBuilder().responseCode("200").description("创建成功")))
                .GET(
                        BASE + "/forms/published",
                        formSchemaHandler::published,
                        ops -> ops.operationId("adminListPublishedLowcodeForms")
                                .summary("查询已发布表单摘要")
                                .tag("后台-低代码平台-表单")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .GET(
                        BASE + "/forms/by-code/{code}",
                        formSchemaHandler::getByCode,
                        ops -> ops.operationId("adminGetLowcodeFormByCode")
                                .summary("按编码查询表单")
                                .tag("后台-低代码平台-表单")
                                .parameter(parameterBuilder()
                                        .name("code")
                                        .description("表单编码")
                                        .in(ParameterIn.PATH)
                                        .required(true))
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .GET(
                        BASE + "/forms/{id}",
                        formSchemaHandler::getById,
                        ops -> ops.operationId("adminGetLowcodeForm")
                                .summary("查询表单详情")
                                .tag("后台-低代码平台-表单")
                                .parameter(parameterBuilder()
                                        .name("id")
                                        .description("表单ID")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .example("1"))
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .PUT(
                        BASE + "/forms/{id}",
                        formSchemaHandler::update,
                        ops -> ops.operationId("adminUpdateLowcodeForm")
                                .summary("更新表单")
                                .tag("后台-低代码平台-表单")
                                .parameter(parameterBuilder()
                                        .name("id")
                                        .description("表单ID")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .example("1"))
                                .requestBody(requestBodyBuilder()
                                        .description("表单更新请求信息")
                                        .required(true)
                                        .content(org.springdoc.core.fn.builders.content.Builder.contentBuilder()
                                                .mediaType(MediaType.APPLICATION_JSON_VALUE)))
                                .response(responseBuilder().responseCode("200").description("更新成功")))
                .DELETE(
                        BASE + "/forms/{id}",
                        formSchemaHandler::delete,
                        ops -> ops.operationId("adminDeleteLowcodeForm")
                                .summary("删除表单")
                                .tag("后台-低代码平台-表单")
                                .parameter(parameterBuilder()
                                        .name("id")
                                        .description("表单ID")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .example("1"))
                                .response(responseBuilder().responseCode("200").description("删除成功")))
                .POST(
                        BASE + "/forms/{id}/validate",
                        formSchemaHandler::validate,
                        ops -> ops.operationId("adminValidateLowcodeForm")
                                .summary("校验表单")
                                .tag("后台-低代码平台-表单")
                                .response(responseBuilder().responseCode("200").description("校验完成")))
                .POST(
                        BASE + "/forms/{id}/clone",
                        formSchemaHandler::cloneSchema,
                        ops -> ops.operationId("adminCloneLowcodeForm")
                                .summary("克隆表单")
                                .tag("后台-低代码平台-表单")
                                .response(responseBuilder().responseCode("200").description("克隆成功")))
                .GET(
                        BASE + "/forms/{id}/releases",
                        formSchemaHandler::releases,
                        ops -> ops.operationId("adminListLowcodeFormReleases")
                                .summary("查询表单发布版本历史")
                                .tag("后台-低代码平台-表单")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .GET(
                        BASE + "/forms/{id}/releases/diff",
                        formSchemaHandler::diff,
                        ops -> ops.operationId("adminDiffLowcodeFormReleases")
                                .summary("对比表单发布版本差异")
                                .tag("后台-低代码平台-表单")
                                .response(responseBuilder().responseCode("200").description("对比成功")))
                .GET(
                        BASE + "/forms/{id}/releases/{version}",
                        formSchemaHandler::release,
                        ops -> ops.operationId("adminGetLowcodeFormRelease")
                                .summary("查询表单指定发布版本")
                                .tag("后台-低代码平台-表单")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .POST(
                        BASE + "/forms/{id}/rollback/{version}",
                        formSchemaHandler::rollback,
                        ops -> ops.operationId("adminRollbackLowcodeForm")
                                .summary("回滚表单版本")
                                .tag("后台-低代码平台-表单")
                                .response(responseBuilder().responseCode("200").description("回滚成功")))
                .POST(
                        BASE + "/forms/{id}/publish",
                        formSchemaHandler::publish,
                        ops -> ops.operationId("adminPublishLowcodeForm")
                                .summary("发布表单")
                                .tag("后台-低代码平台-表单")
                                .parameter(parameterBuilder()
                                        .name("id")
                                        .description("表单ID")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .example("1"))
                                .response(responseBuilder().responseCode("200").description("发布成功")))
                .POST(
                        BASE + "/forms/{id}/unpublish",
                        formSchemaHandler::unpublish,
                        ops -> ops.operationId("adminUnpublishLowcodeForm")
                                .summary("下线表单")
                                .tag("后台-低代码平台-表单")
                                .parameter(parameterBuilder()
                                        .name("id")
                                        .description("表单ID")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .example("1"))
                                .response(responseBuilder().responseCode("200").description("下线成功")))
                .GET(
                        BASE + "/pages",
                        pageSchemaHandler::list,
                        ops -> ops.operationId("adminListLowcodePages")
                                .summary("查询页面列表")
                                .tag("后台-低代码平台-页面")
                                .parameter(parameterBuilder()
                                        .name("page")
                                        .description("页码")
                                        .in(ParameterIn.QUERY)
                                        .example("1"))
                                .parameter(parameterBuilder()
                                        .name("size")
                                        .description("每页数量")
                                        .in(ParameterIn.QUERY)
                                        .example("20"))
                                .parameter(parameterBuilder()
                                        .name("keyword")
                                        .description("关键字（匹配编码或名称）")
                                        .in(ParameterIn.QUERY))
                                .parameter(parameterBuilder()
                                        .name("status")
                                        .description("发布状态：0 草稿 / 1 已发布")
                                        .in(ParameterIn.QUERY))
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .POST(
                        BASE + "/pages",
                        pageSchemaHandler::create,
                        ops -> ops.operationId("adminCreateLowcodePage")
                                .summary("新增页面")
                                .tag("后台-低代码平台-页面")
                                .requestBody(requestBodyBuilder()
                                        .description("页面创建请求信息")
                                        .required(true)
                                        .content(org.springdoc.core.fn.builders.content.Builder.contentBuilder()
                                                .mediaType(MediaType.APPLICATION_JSON_VALUE)))
                                .response(responseBuilder().responseCode("200").description("创建成功")))
                .GET(
                        BASE + "/pages/published",
                        pageSchemaHandler::published,
                        ops -> ops.operationId("adminListPublishedLowcodePages")
                                .summary("查询已发布页面清单")
                                .tag("后台-低代码平台-页面")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .GET(
                        BASE + "/pages/by-code/{code}",
                        pageSchemaHandler::getByCode,
                        ops -> ops.operationId("adminGetLowcodePageByCode")
                                .summary("按编码查询页面")
                                .tag("后台-低代码平台-页面")
                                .parameter(parameterBuilder()
                                        .name("code")
                                        .description("页面编码")
                                        .in(ParameterIn.PATH)
                                        .required(true))
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .GET(
                        BASE + "/pages/{id}",
                        pageSchemaHandler::getById,
                        ops -> ops.operationId("adminGetLowcodePage")
                                .summary("查询页面详情")
                                .tag("后台-低代码平台-页面")
                                .parameter(parameterBuilder()
                                        .name("id")
                                        .description("页面ID")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .example("1"))
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .PUT(
                        BASE + "/pages/{id}",
                        pageSchemaHandler::update,
                        ops -> ops.operationId("adminUpdateLowcodePage")
                                .summary("更新页面")
                                .tag("后台-低代码平台-页面")
                                .parameter(parameterBuilder()
                                        .name("id")
                                        .description("页面ID")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .example("1"))
                                .requestBody(requestBodyBuilder()
                                        .description("页面更新请求信息")
                                        .required(true)
                                        .content(org.springdoc.core.fn.builders.content.Builder.contentBuilder()
                                                .mediaType(MediaType.APPLICATION_JSON_VALUE)))
                                .response(responseBuilder().responseCode("200").description("更新成功")))
                .DELETE(
                        BASE + "/pages/{id}",
                        pageSchemaHandler::delete,
                        ops -> ops.operationId("adminDeleteLowcodePage")
                                .summary("删除页面")
                                .tag("后台-低代码平台-页面")
                                .parameter(parameterBuilder()
                                        .name("id")
                                        .description("页面ID")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .example("1"))
                                .response(responseBuilder().responseCode("200").description("删除成功")))
                .POST(
                        BASE + "/pages/{id}/validate",
                        pageSchemaHandler::validate,
                        ops -> ops.operationId("adminValidateLowcodePage")
                                .summary("校验页面")
                                .tag("后台-低代码平台-页面")
                                .response(responseBuilder().responseCode("200").description("校验完成")))
                .POST(
                        BASE + "/pages/{id}/clone",
                        pageSchemaHandler::cloneSchema,
                        ops -> ops.operationId("adminCloneLowcodePage")
                                .summary("克隆页面")
                                .tag("后台-低代码平台-页面")
                                .response(responseBuilder().responseCode("200").description("克隆成功")))
                .GET(
                        BASE + "/pages/{id}/releases",
                        pageSchemaHandler::releases,
                        ops -> ops.operationId("adminListLowcodePageReleases")
                                .summary("查询页面发布版本历史")
                                .tag("后台-低代码平台-页面")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .GET(
                        BASE + "/pages/{id}/releases/diff",
                        pageSchemaHandler::diff,
                        ops -> ops.operationId("adminDiffLowcodePageReleases")
                                .summary("对比页面发布版本差异")
                                .tag("后台-低代码平台-页面")
                                .response(responseBuilder().responseCode("200").description("对比成功")))
                .GET(
                        BASE + "/pages/{id}/releases/{version}",
                        pageSchemaHandler::release,
                        ops -> ops.operationId("adminGetLowcodePageRelease")
                                .summary("查询页面指定发布版本")
                                .tag("后台-低代码平台-页面")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .POST(
                        BASE + "/pages/{id}/rollback/{version}",
                        pageSchemaHandler::rollback,
                        ops -> ops.operationId("adminRollbackLowcodePage")
                                .summary("回滚页面版本")
                                .tag("后台-低代码平台-页面")
                                .response(responseBuilder().responseCode("200").description("回滚成功")))
                .POST(
                        BASE + "/pages/{id}/publish",
                        pageSchemaHandler::publish,
                        ops -> ops.operationId("adminPublishLowcodePage")
                                .summary("发布页面")
                                .tag("后台-低代码平台-页面")
                                .parameter(parameterBuilder()
                                        .name("id")
                                        .description("页面ID")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .example("1"))
                                .response(responseBuilder().responseCode("200").description("发布成功")))
                .POST(
                        BASE + "/pages/{id}/unpublish",
                        pageSchemaHandler::unpublish,
                        ops -> ops.operationId("adminUnpublishLowcodePage")
                                .summary("下线页面")
                                .tag("后台-低代码平台-页面")
                                .parameter(parameterBuilder()
                                        .name("id")
                                        .description("页面ID")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .example("1"))
                                .response(responseBuilder().responseCode("200").description("下线成功")))
                .GET(
                        BASE + "/export",
                        lowCodePackageHandler::export,
                        ops -> ops.operationId("adminExportLowcodeSchemas")
                                .summary("导出低代码 Schema")
                                .tag("后台-低代码平台-导入导出")
                                .response(responseBuilder().responseCode("200").description("导出成功")))
                .POST(
                        BASE + "/import",
                        lowCodePackageHandler::importPackage,
                        ops -> ops.operationId("adminImportLowcodeSchemas")
                                .summary("导入低代码 Schema")
                                .tag("后台-低代码平台-导入导出")
                                .response(responseBuilder().responseCode("200").description("导入完成")))
                .GET(
                        BASE + "/templates",
                        lowCodePackageHandler::templates,
                        ops -> ops.operationId("adminListLowcodeTemplates")
                                .summary("查询低代码内置模板")
                                .tag("后台-低代码平台-导入导出")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .GET(
                        BASE + "/app-templates",
                        lowCodePackageHandler::appTemplates,
                        ops -> ops.operationId("adminListLowcodeAppTemplates")
                                .summary("查询低代码应用模板")
                                .tag("后台-低代码平台-导入导出")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .POST(
                        BASE + "/app-templates/{key}/instantiate",
                        lowCodePackageHandler::instantiateAppTemplate,
                        ops -> ops.operationId("adminInstantiateLowcodeAppTemplate")
                                .summary("实例化低代码应用模板")
                                .tag("后台-低代码平台-导入导出")
                                .response(responseBuilder().responseCode("200").description("实例化成功")))
                .GET(
                        BASE + "/data-sources",
                        lowCodeDataSourceHandler::list,
                        ops -> ops.operationId("adminListLowcodeDataSources")
                                .summary("查询数据源列表")
                                .tag("后台-低代码平台-数据源")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .POST(
                        BASE + "/data-sources",
                        lowCodeDataSourceHandler::create,
                        ops -> ops.operationId("adminCreateLowcodeDataSource")
                                .summary("新增数据源")
                                .tag("后台-低代码平台-数据源")
                                .response(responseBuilder().responseCode("200").description("创建成功")))
                .GET(
                        BASE + "/data-sources/by-code/{code}",
                        lowCodeDataSourceHandler::getByCode,
                        ops -> ops.operationId("adminGetLowcodeDataSourceByCode")
                                .summary("按编码查询已发布数据源")
                                .tag("后台-低代码平台-数据源")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .GET(
                        BASE + "/data-sources/{id}",
                        lowCodeDataSourceHandler::getById,
                        ops -> ops.operationId("adminGetLowcodeDataSource")
                                .summary("查询数据源详情")
                                .tag("后台-低代码平台-数据源")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .PUT(
                        BASE + "/data-sources/{id}",
                        lowCodeDataSourceHandler::update,
                        ops -> ops.operationId("adminUpdateLowcodeDataSource")
                                .summary("更新数据源")
                                .tag("后台-低代码平台-数据源")
                                .response(responseBuilder().responseCode("200").description("更新成功")))
                .DELETE(
                        BASE + "/data-sources/{id}",
                        lowCodeDataSourceHandler::delete,
                        ops -> ops.operationId("adminDeleteLowcodeDataSource")
                                .summary("删除数据源")
                                .tag("后台-低代码平台-数据源")
                                .response(responseBuilder().responseCode("200").description("删除成功")))
                .POST(
                        BASE + "/data-sources/{id}/publish",
                        lowCodeDataSourceHandler::publish,
                        ops -> ops.operationId("adminPublishLowcodeDataSource")
                                .summary("发布数据源")
                                .tag("后台-低代码平台-数据源")
                                .response(responseBuilder().responseCode("200").description("发布成功")))
                .POST(
                        BASE + "/data-sources/{id}/unpublish",
                        lowCodeDataSourceHandler::unpublish,
                        ops -> ops.operationId("adminUnpublishLowcodeDataSource")
                                .summary("下线数据源")
                                .tag("后台-低代码平台-数据源")
                                .response(responseBuilder().responseCode("200").description("下线成功")))
                .GET(
                        BASE + "/materials",
                        lowCodeMaterialHandler::list,
                        ops -> ops.operationId("adminListLowcodeMaterials")
                                .summary("查询物料清单")
                                .tag("后台-低代码平台-物料")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .POST(
                        BASE + "/data-sources/by-code/{code}/proxy/{operation}",
                        lowCodeDataSourceHandler::proxy,
                        ops -> ops.operationId("adminProxyLowcodeDataSource")
                                .summary("代理执行数据源操作")
                                .tag("后台-低代码平台-数据源")
                                .response(responseBuilder().responseCode("200").description("调用成功")))
                .GET(
                        BASE + "/data-models",
                        lowCodeDataModelHandler::list,
                        ops -> ops.operationId("adminListLowcodeDataModels")
                                .summary("查询数据模型列表")
                                .tag("后台-低代码平台-数据模型")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .POST(
                        BASE + "/data-models",
                        lowCodeDataModelHandler::create,
                        ops -> ops.operationId("adminCreateLowcodeDataModel")
                                .summary("新增数据模型")
                                .tag("后台-低代码平台-数据模型")
                                .response(responseBuilder().responseCode("200").description("创建成功")))
                .GET(
                        BASE + "/data-models/export",
                        lowCodeDataModelHandler::export,
                        ops -> ops.operationId("adminExportLowcodeDataModels")
                                .summary("导出数据模型")
                                .tag("后台-低代码平台-数据模型")
                                .response(responseBuilder().responseCode("200").description("导出成功")))
                .GET(
                        BASE + "/data-models/{id}",
                        lowCodeDataModelHandler::getById,
                        ops -> ops.operationId("adminGetLowcodeDataModel")
                                .summary("查询数据模型详情")
                                .tag("后台-低代码平台-数据模型")
                                .response(responseBuilder().responseCode("200").description("查询成功")))
                .PUT(
                        BASE + "/data-models/{id}",
                        lowCodeDataModelHandler::update,
                        ops -> ops.operationId("adminUpdateLowcodeDataModel")
                                .summary("更新数据模型")
                                .tag("后台-低代码平台-数据模型")
                                .response(responseBuilder().responseCode("200").description("更新成功")))
                .DELETE(
                        BASE + "/data-models/{id}",
                        lowCodeDataModelHandler::delete,
                        ops -> ops.operationId("adminDeleteLowcodeDataModel")
                                .summary("删除数据模型")
                                .tag("后台-低代码平台-数据模型")
                                .response(responseBuilder().responseCode("200").description("删除成功")))
                .POST(
                        BASE + "/data-models/{id}/publish",
                        lowCodeDataModelHandler::publish,
                        ops -> ops.operationId("adminPublishLowcodeDataModel")
                                .summary("发布数据模型")
                                .tag("后台-低代码平台-数据模型")
                                .response(responseBuilder().responseCode("200").description("发布成功")))
                .POST(
                        BASE + "/data-models/{id}/ddl-preview",
                        lowCodeDataModelHandler::ddlPreview,
                        ops -> ops.operationId("adminPreviewLowcodeDataModelDdl")
                                .summary("预览数据模型 DDL")
                                .tag("后台-低代码平台-数据模型")
                                .response(responseBuilder().responseCode("200").description("生成成功")))
                .build();
    }
}
