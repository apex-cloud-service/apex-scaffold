package com.apex.scaffold.infrastructure.remote.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

/**
 * 远程 API 请求体日志序列化支持。
 *
 * <p>将不可变远程请求的请求体序列化为适合日志记录的字符串；JSON 使用 Jackson，
 * 表单按 key=value 拼接，multipart 仅返回占位文本，超长内容截断。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Slf4j
final class RemoteApiBodySupport {

    /** 请求体日志最大长度。 */
    private static final int MAX_BODY_LOG_LENGTH = 4096;

    private RemoteApiBodySupport() {}

    /**
     * 将请求体序列化为日志记录字符串。
     *
     * @param objectMapper JSON 序列化器，可为 null
     * @param request 远程请求
     * @return 序列化后的请求体字符串，或空 Optional
     */
    static Optional<String> serializeRequestBody(ObjectMapper objectMapper, RemoteRequest<?> request) {
        return switch (request.bodyKind()) {
            case NONE -> Optional.empty();
            case JSON -> {
                Object body = request.body();
                if (body == null) {
                    yield Optional.empty();
                }
                try {
                    String json = objectMapper != null ? objectMapper.writeValueAsString(body) : body.toString();
                    yield Optional.of(truncateBody(json));
                } catch (JsonProcessingException e) {
                    log.warn("JSON序列化请求体失败: {}", e.getMessage());
                    yield Optional.empty();
                }
            }
            case FORM -> {
                Object body = request.body();
                if (body instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, String> map = (Map<String, String>) body;
                    yield Optional.of(truncateBody(map.entrySet().stream()
                            .map(e -> e.getKey() + "=" + e.getValue())
                            .collect(Collectors.joining("&"))));
                }
                yield Optional.empty();
            }
            case MULTIPART -> Optional.of("[multipart body]");
        };
    }

    /**
     * 截断超长请求体，避免日志膨胀。
     *
     * @param body 请求体字符串
     * @return 截断后的字符串
     */
    private static String truncateBody(String body) {
        if (body != null && body.length() > MAX_BODY_LOG_LENGTH) {
            return body.substring(0, MAX_BODY_LOG_LENGTH) + "...[truncated]";
        }
        return body;
    }
}
