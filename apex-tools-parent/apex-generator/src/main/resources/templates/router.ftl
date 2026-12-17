package ${ifacePackage}.router;

import static org.springframework.web.reactive.function.server.RequestPredicates.contentType;

import ${ifacePackage}.handler.${module}.${entityName}Handler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springdoc.core.annotations.RouterOperation;
import org.springdoc.core.annotations.RouterOperations;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * ${tableComment}路由配置（/admin-api/v1/${module}/${entityVar}s）。
 *
 * <p>由 apex-generator 直接生成可编译文件，不再需要手工粘贴到既有 Router。
 * 路由采用 WebFlux 函数式风格，端点经 {@code RequirePermissionAspect} 校验
 * {@code ${module}:${entityVar}:*} 权限。</p>
 *
 * <p>路由清单：
 * <ul>
 *   <li>GET    /admin-api/v1/${module}/${entityVar}s — 查询${tableComment}列表</li>
 *   <li>GET    /admin-api/v1/${module}/${entityVar}s/page — 分页查询${tableComment}（pageNum/pageSize）</li>
 *   <li>GET    /admin-api/v1/${module}/${entityVar}s/{id} — 查询${tableComment}详情</li>
 *   <li>POST   /admin-api/v1/${module}/${entityVar}s — 创建${tableComment}</li>
 *   <li>PUT    /admin-api/v1/${module}/${entityVar}s/{id} — 更新${tableComment}</li>
 *   <li>DELETE /admin-api/v1/${module}/${entityVar}s/{id} — 删除${tableComment}</li>
 * </ul>
 * </p>
 *
 * @author ${author}
 * @version 1.0.0
 * @since 1.0.0
 * @see ${entityName}Handler
 */
@Configuration
public class ${entityName}Router {

    /**
     * ${tableComment}管理路由。
     *
     * <p>覆盖查询、详情、创建、更新与删除端点，写操作要求 JSON 请求体。</p>
     *
     * @param handler ${tableComment}处理器
     * @return ${tableComment}管理路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/${module}/${entityVar}s",
                method = RequestMethod.GET,
                beanClass = ${entityName}Handler.class,
                beanMethod = "list",
                operation =
                        @Operation(
                                summary = "查询${tableComment}列表",
                                description = "查询${tableComment}列表",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                })),
        @RouterOperation(
                path = "/admin-api/v1/${module}/${entityVar}s/page",
                method = RequestMethod.GET,
                beanClass = ${entityName}Handler.class,
                beanMethod = "page",
                operation =
                        @Operation(
                                summary = "分页查询${tableComment}",
                                description = "分页查询${tableComment}（pageNum/pageSize，缺省 1/20，上限 100）",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                })),
        @RouterOperation(
                path = "/admin-api/v1/${module}/${entityVar}s/{id}",
                method = RequestMethod.GET,
                beanClass = ${entityName}Handler.class,
                beanMethod = "detail",
                operation =
                        @Operation(
                                summary = "查询${tableComment}详情",
                                description = "根据主键查询${tableComment}详情",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                })),
        @RouterOperation(
                path = "/admin-api/v1/${module}/${entityVar}s",
                method = RequestMethod.POST,
                beanClass = ${entityName}Handler.class,
                beanMethod = "create",
                operation =
                        @Operation(
                                summary = "创建${tableComment}",
                                description = "创建${tableComment}",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                })),
        @RouterOperation(
                path = "/admin-api/v1/${module}/${entityVar}s/{id}",
                method = RequestMethod.PUT,
                beanClass = ${entityName}Handler.class,
                beanMethod = "update",
                operation =
                        @Operation(
                                summary = "更新${tableComment}",
                                description = "更新${tableComment}",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                })),
        @RouterOperation(
                path = "/admin-api/v1/${module}/${entityVar}s/{id}",
                method = RequestMethod.DELETE,
                beanClass = ${entityName}Handler.class,
                beanMethod = "delete",
                operation =
                        @Operation(
                                summary = "删除${tableComment}",
                                description = "删除${tableComment}",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                }))
    })
    @Bean
    public RouterFunction<ServerResponse> admin${entityName}Routes(${entityName}Handler handler) {
        return RouterFunctions.route()
                .path(
                        "/admin-api/v1/${module}/${entityVar}s",
                        routes -> routes.GET("", handler::list)
                                .GET("/page", handler::page)
                                .GET("/{id}", handler::detail)
                                .POST("", contentType(MediaType.APPLICATION_JSON), handler::create)
                                .PUT("/{id}", contentType(MediaType.APPLICATION_JSON), handler::update)
                                .DELETE("/{id}", handler::delete))
                .build();
    }
}
