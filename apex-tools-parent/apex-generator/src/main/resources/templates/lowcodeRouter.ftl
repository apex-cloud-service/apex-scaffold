package com.apex.scaffold.${modelCode}.interfaces.router;

import static org.springframework.web.reactive.function.server.RequestPredicates.contentType;

import com.apex.scaffold.${modelCode}.interfaces.handler.${entityName}Handler;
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
 * ${name}低代码数据路由配置（/admin-api/v1/lowcode/data/${modelCode}）。
 *
 * <p>由低代码数据模型 {@code ${modelCode}} 生成，采用 WebFlux 函数式路由，
 * 端点权限码为 {@code lowcode:data:${modelCode}:*}。</p>
 *
 * <p>路由清单：
 * <ul>
 *   <li>GET    /admin-api/v1/lowcode/data/${modelCode} — 查询${name}列表</li>
 *   <li>GET    /admin-api/v1/lowcode/data/${modelCode}/{id} — 查询${name}详情</li>
 *   <li>POST   /admin-api/v1/lowcode/data/${modelCode} — 创建${name}</li>
 *   <li>PUT    /admin-api/v1/lowcode/data/${modelCode}/{id} — 更新${name}</li>
 *   <li>DELETE /admin-api/v1/lowcode/data/${modelCode}/{id} — 删除${name}</li>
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
     * ${name}低代码数据路由。
     *
     * @param handler ${name}处理器
     * @return ${name}低代码数据路由函数
     */
    @RouterOperations({
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data/${modelCode}",
                method = RequestMethod.GET,
                beanClass = ${entityName}Handler.class,
                beanMethod = "list",
                operation =
                        @Operation(
                                summary = "查询${javaNameLiteral}列表",
                                description = "查询${javaNameLiteral}列表",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                })),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data/${modelCode}/{id}",
                method = RequestMethod.GET,
                beanClass = ${entityName}Handler.class,
                beanMethod = "detail",
                operation =
                        @Operation(
                                summary = "查询${javaNameLiteral}详情",
                                description = "根据主键查询${javaNameLiteral}详情",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                })),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data/${modelCode}",
                method = RequestMethod.POST,
                beanClass = ${entityName}Handler.class,
                beanMethod = "create",
                operation =
                        @Operation(
                                summary = "创建${javaNameLiteral}",
                                description = "创建${javaNameLiteral}",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                })),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data/${modelCode}/{id}",
                method = RequestMethod.PUT,
                beanClass = ${entityName}Handler.class,
                beanMethod = "update",
                operation =
                        @Operation(
                                summary = "更新${javaNameLiteral}",
                                description = "更新${javaNameLiteral}",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                })),
        @RouterOperation(
                path = "/admin-api/v1/lowcode/data/${modelCode}/{id}",
                method = RequestMethod.DELETE,
                beanClass = ${entityName}Handler.class,
                beanMethod = "delete",
                operation =
                        @Operation(
                                summary = "删除${javaNameLiteral}",
                                description = "删除${javaNameLiteral}",
                                responses = {
                                    @ApiResponse(
                                            responseCode = "200",
                                            description = "操作成功",
                                            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
                                }))
    })
    @Bean
    public RouterFunction<ServerResponse> lowcodeData${entityName}Routes(${entityName}Handler handler) {
        return RouterFunctions.route()
                .path(
                        "/admin-api/v1/lowcode/data/${modelCode}",
                        routes -> routes.GET("", handler::list)
                                .GET("/{id}", handler::detail)
                                .POST("", contentType(MediaType.APPLICATION_JSON), handler::create)
                                .PUT("/{id}", contentType(MediaType.APPLICATION_JSON), handler::update)
                                .DELETE("/{id}", handler::delete))
                .build();
    }
}
