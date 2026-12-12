package com.apex.scaffold.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.annotation.aspectj.AbstractSentinelAspectSupport;
import com.alibaba.csp.sentinel.slots.block.flow.FlowException;
import com.apex.scaffold.application.dto.LoginRequest;
import com.apex.scaffold.application.dto.SendSmsRequest;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.interfaces.handler.AuthHandler;
import java.lang.reflect.Method;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.server.ServerRequest;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * 使用 Sentinel 自身的查找与调用逻辑核对原有认证限流回调和回退边界。
 *
 * @author Apex Team
 * @since 1.3.2
 */
class AuthSentinelCallbacksTest {
    @Test
    void keepsTheMatchingCallbacksAndErrorCodes() throws Throwable {
        var request = new LoginRequest();
        var sms = new SendSmsRequest();
        expectCode("login", new Class<?>[] {LoginRequest.class}, ResultCode.SYSTEM_BUSY, request);
        expectCode(
                "refreshToken", new Class<?>[] {String.class, String.class}, ResultCode.SYSTEM_BUSY, "fixture", "dev");
        expectCode("sendSmsCode", new Class<?>[] {SendSmsRequest.class}, ResultCode.SMS_RATE_LIMITED, sms);
        expectCode("sendClSmsCode", new Class<?>[] {SendSmsRequest.class}, ResultCode.SMS_RATE_LIMITED, sms);
    }

    @Test
    void keepsOriginalFallbackForUnmatchedLoginSignatures() throws NoSuchMethodException {
        var block = new FlowException("fixture");
        var request = new LoginRequest();
        var handler = AuthHandler.class.getMethod("login", ServerRequest.class);
        var service = AuthService.class.getMethod("login", LoginRequest.class, String.class);
        assertThat(handler.getAnnotation(SentinelResource.class).value()).isEqualTo("authLogin");
        assertThat(service.getAnnotation(SentinelResource.class).fallback()).isEqualTo("loginFallback");
        assertThatThrownBy(() -> blocked(handler, block, mock(ServerRequest.class)))
                .isSameAs(block);
        assertThatThrownBy(() -> blocked(service, block, request, "127.0.0.1")).isSameAs(block);
    }

    private static void expectCode(String methodName, Class<?>[] signature, ResultCode expected, Object... args)
            throws Throwable {
        var method = AuthService.class.getMethod(methodName, signature);
        StepVerifier.create((Mono<?>) blocked(method, new FlowException("fixture"), args))
                .verifyErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                failure -> assertThat(failure.getCode()).isEqualTo(expected.getCode())));
    }

    private static Object blocked(Method method, FlowException block, Object... args) throws Throwable {
        var point = mock(ProceedingJoinPoint.class);
        var signature = mock(MethodSignature.class);
        var target = mock(method.getDeclaringClass());
        when(point.getSignature()).thenReturn(signature);
        when(point.getTarget()).thenReturn(target);
        when(point.getArgs()).thenReturn(args);
        when(signature.getName()).thenReturn(method.getName());
        when(signature.getMethod()).thenReturn(method);
        return new BlockHandlerProbe().handle(point, method.getAnnotation(SentinelResource.class), block);
    }

    private static final class BlockHandlerProbe extends AbstractSentinelAspectSupport {
        Object handle(ProceedingJoinPoint point, SentinelResource resource, FlowException block) throws Throwable {
            return handleBlockException(point, resource, block);
        }
    }
}
