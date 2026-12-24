package com.apex.scaffold.interfaces.config;

import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * OpenAPI 文档占位路由构造工具。
 *
 * <p>各 {@code RouterOpenApiConfig} 系列的 {@code @Bean} 方法仅用于承载
 * {@code @RouterOperations} 注解，返回始终 404 的占位路由，避免与真实业务路由冲突。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
final class RouterOpenApiPlaceholder {

    /** 禁止外部实例化占位路由工具。 */
    private RouterOpenApiPlaceholder() {}

    /**
     * 构造占位 RouterFunction，仅用于承载 {@code @RouterOperations} 注解。
     *
     * @param path 占位路径
     * @return 始终返回 404 的占位路由
     */
    static RouterFunction<ServerResponse> route(String path) {
        return RouterFunctions.route(
                org.springframework.web.reactive.function.server.RequestPredicates.GET(path),
                req -> ServerResponse.notFound().build());
    }
}
