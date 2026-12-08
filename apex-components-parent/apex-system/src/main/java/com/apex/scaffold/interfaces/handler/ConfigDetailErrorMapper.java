package com.apex.scaffold.interfaces.handler;

import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.Result;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.util.TraceIdUtil;
import com.apex.scaffold.interfaces.util.MessageUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * 配置详情路由的错误响应映射组件（BE-081 SpringDoc 门禁整改）。
 *
 * <p>职责：将参数配置不存在的业务异常映射为带国际化消息与 traceId 的 404 响应，
 * 其余业务异常原样透传。独立于 {@link ConfigHandler} 是刻意的结构安排——本类
 * 不是 HTTP 端点载体（方法由 Router 在路由组合层通过
 * {@code onErrorResume(BusinessException.class, mapper::handleDetailError)} 引用），
 * 置于端点处理器之外可保持 SpringDoc 覆盖率扫描的"Handler 类=端点方法"语义成立；
 * 同时保持映射发生在审计切面之外，参数配置详情查询的失败审计记录不受影响。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Component
public class ConfigDetailErrorMapper {

    private final MessageUtils messageUtils;

    /**
     * 构造错误响应映射组件（唯一构造器，Spring 按唯一构造器注入）。
     *
     * @param messageUtils 国际化消息工具
     */
    public ConfigDetailErrorMapper(MessageUtils messageUtils) {
        this.messageUtils = messageUtils;
    }

    /**
     * 将配置不存在异常映射为 404 响应，保留审核切面的失败记录。
     *
     * <p>该方法在路由组合层执行（审计切面之外），非 HTTP 端点，不参与 OpenAPI 文档。
     *
     * @param error 处理器传播的业务异常
     * @return 404 响应或原业务异常
     */
    public Mono<ServerResponse> handleDetailError(BusinessException error) {
        ResultCode code = ResultCode.CONFIG_NOT_FOUND;
        if (!code.getCode().equals(error.getCode())) {
            return Mono.error(error);
        }
        return messageUtils
                .get(code.getMessageKey())
                .flatMap(message -> ServerResponse.status(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(Result.error(code.getCode(), message, TraceIdUtil.getTraceId())));
    }
}
