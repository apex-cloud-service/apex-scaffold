package com.apex.scaffold.infrastructure.remote.service;

import com.apex.scaffold.infrastructure.remote.config.RemoteApiProperties;
import com.apex.scaffold.infrastructure.remote.config.RemoteApiProperties.ServiceConfig;
import com.apex.scaffold.infrastructure.remote.filter.ApiCallLogFilter;
import com.apex.scaffold.infrastructure.remote.logging.ApiCallLogService;
import io.netty.channel.ChannelOption;
import java.time.Duration;
import java.util.Map;
import java.util.function.BiConsumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

/**
 * 远程 API 客户端 WebClient 构建工厂。
 *
 * <p>按服务配置构建带连接超时、响应超时、共享连接池与响应压缩的 {@link WebClient}，
 * 并负责默认请求头与方法级请求头的合并写入。</p>
 *
 * @author Apex Team
 * @version 2.1.0
 * @since 2.1.0
 */
@Slf4j
final class RemoteApiWebClientFactory {

    private RemoteApiWebClientFactory() {}

    /**
     * 构建WebClient实例。
     *
     * @param webClientBuilder WebClient构建器
     * @param properties 远程API配置属性
     * @param connectionProvider 共享连接池，可为 null
     * @param compressResponse 是否启用响应压缩
     * @param logService API 调用日志服务
     * @param config 服务配置
     * @return 配置好的WebClient实例
     */
    static WebClient build(
            WebClient.Builder webClientBuilder,
            RemoteApiProperties properties,
            ConnectionProvider connectionProvider,
            boolean compressResponse,
            ApiCallLogService logService,
            ServiceConfig config) {
        return buildBuilder(webClientBuilder, properties, connectionProvider, compressResponse, logService, config)
                .build();
    }

    /**
     * 构建WebClient实例，并应用默认请求头与方法级请求头。
     *
     * @param webClientBuilder WebClient构建器
     * @param properties 远程API配置属性
     * @param connectionProvider 共享连接池，可为 null
     * @param compressResponse 是否启用响应压缩
     * @param logService API 调用日志服务
     * @param config 服务配置
     * @param headers 方法级请求头，可为空；同名头会覆盖服务默认请求头
     * @return 配置好的WebClient实例
     */
    static WebClient build(
            WebClient.Builder webClientBuilder,
            RemoteApiProperties properties,
            ConnectionProvider connectionProvider,
            boolean compressResponse,
            ApiCallLogService logService,
            ServiceConfig config,
            Map<String, String> headers) {
        return buildBuilder(webClientBuilder, properties, connectionProvider, compressResponse, logService, config)
                .defaultHeaders(httpHeaders -> applyHeaderValues(httpHeaders::set, config, headers))
                .build();
    }

    /**
     * 构建带超时、连接池和响应压缩的 {@code WebClient.Builder}。
     *
     * @param webClientBuilder WebClient构建器
     * @param properties 远程API配置属性
     * @param connectionProvider 共享连接池，可为 null
     * @param compressResponse 是否启用响应压缩
     * @param logService API 调用日志服务
     * @param config 服务配置
     * @return 配置完成的 WebClient.Builder
     */
    private static WebClient.Builder buildBuilder(
            WebClient.Builder webClientBuilder,
            RemoteApiProperties properties,
            ConnectionProvider connectionProvider,
            boolean compressResponse,
            ApiCallLogService logService,
            ServiceConfig config) {
        RemoteCallPolicy policy = new RemoteCallPolicy(properties);
        int connectTimeout = policy.connectTimeout(config);
        int readTimeout = policy.readTimeout(config);

        HttpClient httpClient;
        if (connectionProvider != null) {
            httpClient = HttpClient.create(connectionProvider)
                    .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, connectTimeout)
                    .responseTimeout(Duration.ofMillis(readTimeout + connectTimeout))
                    .compress(compressResponse);
        } else {
            httpClient = HttpClient.create()
                    .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, connectTimeout)
                    .responseTimeout(Duration.ofMillis(readTimeout + connectTimeout))
                    .compress(compressResponse);
        }

        log.debug(
                "构建 HTTP 客户端: baseUrl={}, connectTimeout={}ms, readTimeout={}ms, " + "connectionPool={}, compress={}",
                config.getBaseUrl(),
                connectTimeout,
                readTimeout,
                connectionProvider != null ? "shared" : "none",
                compressResponse);

        return webClientBuilder
                .clone()
                .baseUrl(config.getBaseUrl())
                .codecs(codecConfigurer ->
                        codecConfigurer.defaultCodecs().maxInMemorySize(properties.getMaxInMemorySize()))
                .filter(ApiCallLogFilter.create(logService))
                .clientConnector(new ReactorClientHttpConnector(httpClient));
    }

    /**
     * 将默认请求头与自定义请求头合并写入 HTTP 请求。
     *
     * <p>先写入服务配置中的默认 header，再覆盖写入调用方传入的自定义 header，
     * 因此当 key 冲突时自定义 header 优先。</p>
     *
     * @param headerSetter 向 HTTP 请求写入单个 header 键值对的 setter 函数
     * @param config 服务配置，携带默认请求头（可为 null，跳过）
     * @param headers 调用方自定义请求头，覆盖同 key 的默认值（可为 null，跳过）
     */
    static void applyHeaderValues(
            BiConsumer<String, String> headerSetter, ServiceConfig config, Map<String, String> headers) {
        if (config.getDefaultHeaders() != null) {
            config.getDefaultHeaders().forEach(headerSetter);
        }
        if (headers != null) {
            headers.forEach(headerSetter);
        }
    }
}
