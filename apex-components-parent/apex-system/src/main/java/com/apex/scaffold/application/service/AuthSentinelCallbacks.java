package com.apex.scaffold.application.service;

import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.apex.scaffold.application.dto.LoginRequest;
import com.apex.scaffold.application.dto.LoginResponse;
import com.apex.scaffold.application.dto.SendSmsRequest;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.util.TraceIdUtil;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * 由 Sentinel 切面直接调用的认证限流回调；普通认证 Bean 不解析 Sentinel 方法签名。
 *
 * @author Apex Team
 * @since 1.3.2
 */
@Slf4j
public final class AuthSentinelCallbacks {
    private AuthSentinelCallbacks() {}

    /**
     * 返回现有登录限流错误，不产生认证结果。
     *
     * @param request 原始登录请求
     * @param ex Sentinel 限流异常
     * @return 携带系统繁忙错误的响应式结果
     */
    public static Mono<LoginResponse> handleLoginBlock(LoginRequest request, BlockException ex) {
        log.warn("登录接口限流，traceId: {}", TraceIdUtil.getTraceId());
        return Mono.error(new BusinessException(ResultCode.SYSTEM_BUSY));
    }

    /**
     * 返回现有短信限流错误，不请求短信渠道。
     *
     * <p>完成语义：携带短信限流错误的响应式结果。
     * @param request 原始短信请求
     * @param ex Sentinel 限流异常
     */
    public static Mono<Void> handleSendSmsBlock(SendSmsRequest request, BlockException ex) {
        log.warn("发送短信接口限流, traceId: {}", TraceIdUtil.getTraceId());
        return Mono.error(new BusinessException(ResultCode.SMS_RATE_LIMITED));
    }

    /**
     * 返回现有刷新限流错误，不签发新令牌。
     *
     * @param refreshToken 原始刷新令牌
     * @param deviceId 原始设备标识
     * @param ex Sentinel 限流异常
     * @return 携带系统繁忙错误的响应式结果
     */
    public static Mono<LoginResponse> handleRefreshBlock(String refreshToken, String deviceId, BlockException ex) {
        log.warn("刷新Token 接口限流，traceId: {}", TraceIdUtil.getTraceId());
        return Mono.error(new BusinessException(ResultCode.SYSTEM_BUSY));
    }
}
