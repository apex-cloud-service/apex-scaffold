package com.apex.scaffold.officeservice.interfaces.handler.office;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apex.scaffold.office.interfaces.assembler.office.NotifyAssembler;
import com.apex.scaffold.office.interfaces.handler.office.OfficeNotifyHandler;
import com.apex.scaffold.office.interfaces.security.AuthenticatedUser;
import com.apex.scaffold.office.interfaces.util.RequestHandlerUtil;
import com.apex.scaffold.office.notify.application.NotifyApplicationService;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.web.reactive.function.server.ServerRequest;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * 通知入口使用 WebFlux Security 的实际主体包装，不调用通知渠道。
 *
 * @author Apex Team
 * @since 1.3.2
 */
class OfficeNotifyHandlerTest {
    private final NotifyApplicationService service = mock(NotifyApplicationService.class);
    private final OfficeNotifyHandler handler = new OfficeNotifyHandler(
            service, mock(NotifyAssembler.class), new RequestHandlerUtil(mock(Validator.class)));

    @Test
    void usesTenantFromAuthenticatedOfficePrincipal() {
        var auth = UsernamePasswordAuthenticationToken.authenticated(
                new AuthenticatedUser(100L, null, "tenant-fixture"), null, List.of());
        when(service.deleteTemplate("tenant-fixture", 9L)).thenReturn(Mono.just(true));

        StepVerifier.create(handler.deleteTemplate(deleteRequest())
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth)))
                .assertNext(response -> assertThat(response.statusCode()).isEqualTo(HttpStatus.OK))
                .verifyComplete();
        verify(service).deleteTemplate("tenant-fixture", 9L);
    }

    @Test
    void missingIdentityDoesNotTouchService() {
        StepVerifier.create(handler.deleteTemplate(deleteRequest()))
                .assertNext(response -> assertThat(response.statusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
                .verifyComplete();
        verifyNoInteractions(service);
    }

    private static ServerRequest deleteRequest() {
        var request = mock(ServerRequest.class);
        when(request.pathVariable("templateId")).thenReturn("9");
        return request;
    }
}
