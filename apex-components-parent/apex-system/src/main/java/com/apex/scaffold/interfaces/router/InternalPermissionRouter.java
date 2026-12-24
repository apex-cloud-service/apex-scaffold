package com.apex.scaffold.interfaces.router;

import com.apex.scaffold.interfaces.handler.InternalPermissionHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springdoc.core.annotations.RouterOperation;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * 平台权限内部校验路由（跨域聚合迁移）。
 *
 * <p>{@code GET /internal/v1/permissions/check}：集群内服务直连，不经网关；
 * 由内部签名过滤器验证调用方与租户作用域后委托 {@link InternalPermissionHandler}。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Configuration
public class InternalPermissionRouter {

    /**
     * 注册平台权限内部校验路由。
     *
     * @param handler 平台权限内部校验 Handler
     * @return 路由函数
     */
    @Bean
    @RouterOperation(
            path = "/internal/v1/permissions/check",
            method = RequestMethod.GET,
            beanClass = InternalPermissionHandler.class,
            beanMethod = "check",
            operation =
                    @Operation(
                            operationId = "internalPermissionCheck",
                            summary = "校验平台权限码（内部）",
                            description = "集群内服务直连接口，不经网关。按内部签名固定的租户校验用户是否拥有指定权限码。",
                            parameters = {
                                @Parameter(
                                        name = "userId",
                                        in = ParameterIn.QUERY,
                                        required = true,
                                        description = "用户 ID（正整数）",
                                        schema = @Schema(type = "integer", format = "int64")),
                                @Parameter(
                                        name = "permissionCode",
                                        in = ParameterIn.QUERY,
                                        required = true,
                                        description = "权限码（长度上限 128）",
                                        schema = @Schema(type = "string"))
                            },
                            tags = {"内部契约"},
                            responses = {
                                @ApiResponse(
                                        responseCode = "200",
                                        description = "Result 封装的权限校验结果",
                                        content =
                                                @io.swagger.v3.oas.annotations.media.Content(
                                                        mediaType = MediaType.APPLICATION_JSON_VALUE))
                            }))
    public RouterFunction<ServerResponse> internalPermissionRoutes(InternalPermissionHandler handler) {
        return RouterFunctions.route()
                .GET("/internal/v1/permissions/check", handler::check)
                .build();
    }
}
