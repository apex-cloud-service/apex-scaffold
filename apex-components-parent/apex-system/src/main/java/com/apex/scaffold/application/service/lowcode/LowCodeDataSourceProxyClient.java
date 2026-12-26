package com.apex.scaffold.application.service.lowcode;

import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceProperties;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Collection;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.util.UriBuilder;
import reactor.core.publisher.Mono;

/**
 * 低代码数据源服务端代理客户端。
 *
 * <p>仅向 {@code apex.lowcode.datasource.proxy-base-url} 配置的同源服务发起请求，
 * 透传调用方 Authorization 头，不记录请求体与令牌。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Slf4j
@Component
public class LowCodeDataSourceProxyClient {

    /** 响应式 HTTP 客户端。 */
    private final WebClient webClient;

    /**
     * 创建代理客户端。
     *
     * @param properties 数据源策略配置
     */
    public LowCodeDataSourceProxyClient(LowCodeDataSourceProperties properties) {
        this.webClient =
                WebClient.builder().baseUrl(properties.getProxyBaseUrl()).build();
    }

    /**
     * 执行代理请求。
     *
     * @param method HTTP 方法
     * @param path 目标同源路径
     * @param queryParams 查询参数
     * @param body 请求体
     * @param authorization Authorization 请求头（可空）
     * @return 目标响应 JSON
     */
    public Mono<JsonNode> execute(
            String method, String path, Map<String, Object> queryParams, Object body, String authorization) {
        HttpMethod httpMethod = HttpMethod.valueOf(method);
        WebClient.RequestBodySpec requestSpec = webClient
                .method(httpMethod)
                .uri(builder -> {
                    builder.path(path);
                    if (queryParams != null) {
                        queryParams.forEach((key, value) -> appendQueryParam(builder, key, value));
                    }
                    return builder.build();
                })
                .headers(headers -> {
                    if (authorization != null && !authorization.isBlank()) {
                        headers.set(HttpHeaders.AUTHORIZATION, authorization);
                    }
                });
        WebClient.RequestHeadersSpec<?> spec =
                body != null && httpMethod != HttpMethod.GET && httpMethod != HttpMethod.HEAD
                        ? requestSpec.bodyValue(body)
                        : requestSpec;
        return spec.retrieve()
                .bodyToMono(JsonNode.class)
                .onErrorMap(
                        WebClientResponseException.class,
                        ex -> new BusinessException(
                                ResultCode.PARAM_ERROR,
                                "数据源代理调用失败: HTTP " + ex.getStatusCode().value()))
                .doOnError(error ->
                        log.warn("低代码数据源代理调用失败: method={}, path={}, reason={}", method, path, error.getMessage()));
    }

    private void appendQueryParam(UriBuilder builder, String key, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof Collection<?> collection) {
            builder.queryParam(key, collection.toArray());
        } else {
            builder.queryParam(key, String.valueOf(value));
        }
    }
}
