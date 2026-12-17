package com.apex.scaffold.officeservice.interfaces.handler.office;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apex.scaffold.office.application.OfficeOrganizationSyncService;
import com.apex.scaffold.office.domain.OfficePlatform;
import com.apex.scaffold.office.interfaces.dto.office.organization.SyncPreflightRequest;
import com.apex.scaffold.office.interfaces.handler.office.OfficeSyncWizardHandler;
import com.apex.scaffold.office.interfaces.security.AuthenticatedUser;
import com.apex.scaffold.office.interfaces.util.RequestHandlerUtil;
import jakarta.validation.Validation;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.web.reactive.function.server.ServerRequest;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.util.context.Context;

@ExtendWith(MockitoExtension.class)
@DisplayName("办公组织同步向导租户与参数接线测试")
class OfficeSyncWizardHandlerTest {

    @Mock
    private OfficeOrganizationSyncService organizationSyncService;

    private OfficeSyncWizardHandler handler;

    @BeforeEach
    void setUp() {
        RequestHandlerUtil requestHandlerUtil =
                new RequestHandlerUtil(Validation.buildDefaultValidatorFactory().getValidator());
        handler = new OfficeSyncWizardHandler(organizationSyncService, requestHandlerUtil);
    }

    @Test
    @DisplayName("预检使用真实认证包装中的租户调用服务")
    void preflight_usesTrustedTenantFromAuthentication() {
        ServerRequest request = mockRequest(requestWithPlatform("FEISHU"));
        when(organizationSyncService.preflight("t1", OfficePlatform.FEISHU)).thenReturn(Mono.empty());

        StepVerifier.create(handler.preflight(request).contextWrite(authenticated()))
                .verifyComplete();

        verify(organizationSyncService).preflight("t1", OfficePlatform.FEISHU);
    }

    @Test
    @DisplayName("未认证的 Spring Security token 返回错误响应")
    void preflight_rejectsNonAuthenticatedPrincipal() {
        ServerRequest request = Mockito.mock(ServerRequest.class);
        var authentication = UsernamePasswordAuthenticationToken.unauthenticated(user(), null);

        StepVerifier.create(handler.preflight(request)
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication)))
                .assertNext(response -> assertThat(response.statusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
                .verifyComplete();

        verify(organizationSyncService, Mockito.never()).preflight(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("未知平台返回参数错误而不是 500")
    void preflight_rejectsUnknownPlatform() {
        ServerRequest request = mockRequest(requestWithPlatform("SLACK"));

        StepVerifier.create(handler.preflight(request).contextWrite(authenticated()))
                .assertNext(response -> assertThat(response.statusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
                .verifyComplete();

        verify(organizationSyncService, Mockito.never()).preflight(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("空白平台被 Bean Validation 拦截")
    void preflight_rejectsBlankPlatform() {
        ServerRequest request = mockRequest(requestWithPlatform(" "));

        StepVerifier.create(handler.preflight(request).contextWrite(authenticated()))
                .assertNext(response -> assertThat(response.statusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
                .verifyComplete();

        verify(organizationSyncService, Mockito.never()).preflight(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("重试接口使用安全上下文租户并解析路径中的任务 ID")
    void retryTask_usesTrustedTenantAndParsesTaskId() {
        ServerRequest request = Mockito.mock(ServerRequest.class);
        when(request.pathVariable("taskId")).thenReturn("9");
        when(organizationSyncService.retrySyncTask("t1", 9L)).thenReturn(Mono.empty());

        StepVerifier.create(handler.retryTask(request).contextWrite(authenticated()))
                .verifyComplete();

        verify(organizationSyncService).retrySyncTask("t1", 9L);
    }

    @Test
    @DisplayName("重试接口传入非数字任务 ID 时返回参数错误而不是 500")
    void retryTask_rejectsNonNumericTaskId() {
        ServerRequest request = Mockito.mock(ServerRequest.class);
        when(request.pathVariable("taskId")).thenReturn("abc");

        StepVerifier.create(handler.retryTask(request).contextWrite(authenticated()))
                .assertNext(response -> assertThat(response.statusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
                .verifyComplete();

        verify(organizationSyncService, Mockito.never()).retrySyncTask(Mockito.any(), Mockito.any());
    }

    private ServerRequest mockRequest(SyncPreflightRequest body) {
        ServerRequest request = Mockito.mock(ServerRequest.class);
        when(request.bodyToMono(SyncPreflightRequest.class)).thenReturn(Mono.just(body));
        return request;
    }

    private static AuthenticatedUser user() {
        return new AuthenticatedUser(1L, "open-1", "t1");
    }

    private static Context authenticated() {
        return ReactiveSecurityContextHolder.withAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user(), null, List.of()));
    }

    private SyncPreflightRequest requestWithPlatform(String platform) {
        SyncPreflightRequest request = new SyncPreflightRequest();
        request.setPlatform(platform);
        return request;
    }
}
