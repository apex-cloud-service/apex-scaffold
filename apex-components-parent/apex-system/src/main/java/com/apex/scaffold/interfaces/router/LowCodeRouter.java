package com.apex.scaffold.interfaces.router;

import static org.springdoc.core.fn.builders.apiresponse.Builder.responseBuilder;
import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;
import static org.springdoc.core.fn.builders.requestbody.Builder.requestBodyBuilder;

import com.apex.scaffold.interfaces.handler.FormSchemaHandler;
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
                beanMethod = "unpublish")
    })
    @Bean
    @SuppressWarnings("PMD.MethodTooLongRule")
    public RouterFunction<ServerResponse> lowCodeRoutes(
            FormSchemaHandler formSchemaHandler, PageSchemaHandler pageSchemaHandler) {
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
                .build();
    }
}
