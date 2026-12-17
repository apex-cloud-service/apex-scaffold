package com.apex.scaffold.officeservice.interfaces.handler.office;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apex.scaffold.office.application.OfficeApprovalService;
import com.apex.scaffold.office.domain.OfficePlatform;
import com.apex.scaffold.office.domain.approval.ApprovalAction;
import com.apex.scaffold.office.domain.approval.ApprovalProcess;
import com.apex.scaffold.office.domain.approval.ApprovalStatus;
import com.apex.scaffold.office.interfaces.assembler.office.ApprovalProcessAssembler;
import com.apex.scaffold.office.interfaces.dto.office.approval.ApprovalProcessResponse;
import com.apex.scaffold.office.interfaces.dto.office.approval.ApproveRequest;
import com.apex.scaffold.office.interfaces.dto.office.approval.InitiateApprovalRequest;
import com.apex.scaffold.office.interfaces.handler.office.OfficeApprovalHandler;
import com.apex.scaffold.office.interfaces.security.AuthenticatedUser;
import com.apex.scaffold.office.interfaces.util.RequestHandlerUtil;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.reactive.function.server.MockServerRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.util.context.Context;

@DisplayName("OfficeApprovalHandler 单元测试")
class OfficeApprovalHandlerTest {

    /** 登录用户 ID：自助入口的操作人只能是它。 */
    private static final long USER_ID = 42L;

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();
    private final RequestHandlerUtil requestHandlerUtil = new RequestHandlerUtil(validator);

    private OfficeApprovalService approvalService;
    private ApprovalProcessAssembler assembler;
    private OfficeApprovalHandler handler;

    @BeforeEach
    void setUp() {
        approvalService = mock(OfficeApprovalService.class);
        assembler = mock(ApprovalProcessAssembler.class);
        handler = new OfficeApprovalHandler(approvalService, assembler, requestHandlerUtil);
    }

    private ApprovalProcess process() {
        return ApprovalProcess.builder()
                .id(1L)
                .tenantId(1L)
                .platform("FEISHU")
                .platformInstanceId("pinst_1")
                .processInstanceId("inst_1")
                .templateId("tpl_1")
                .title("请假申请")
                .initiatorId("u1")
                .initiatorName("张三")
                .status(ApprovalStatus.PENDING)
                .build();
    }

    private ApprovalProcessResponse response() {
        return new ApprovalProcessResponse();
    }

    /** 以指定用户建立已验证的认证上下文。 */
    private static Context asUser(long userId) {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                new AuthenticatedUser(userId, "open-" + userId, "1"), null, List.of());
        return ReactiveSecurityContextHolder.withAuthentication(authentication);
    }

    /**
     * 断言请求被处理器拒绝为 HTTP 400，且没有触达应用服务。
     *
     * <p>拒绝原因只体现在响应体业务码上，业务码由路由级用例
     * {@code OfficeIdentityRejectionRouterTest} 经真实响应写出路径断言；这里只断言状态码与服务未被调用。
     *
     * @param response 处理器返回的响应
     */
    private void expectRejected(Mono<ServerResponse> response) {
        StepVerifier.create(response)
                .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(400))
                .verifyComplete();

        verifyNoInteractions(approvalService);
    }

    @Nested
    @DisplayName("initiateApproval")
    class InitiateApprovalTest {
        private InitiateApprovalRequest body(String initiatorId) {
            return InitiateApprovalRequest.builder()
                    .platform(OfficePlatform.FEISHU)
                    .appId(1L)
                    .processDefinitionId("tpl_1")
                    .initiatorId(initiatorId)
                    .formData("{\"days\":3}")
                    .build();
        }

        private Mono<ServerResponse> call(InitiateApprovalRequest body, Context user) {
            Mono<ServerResponse> response =
                    handler.initiateApproval(MockServerRequest.builder().body(Mono.just(body)));
            return user == null ? response : response.contextWrite(user);
        }

        @Test
        @DisplayName("声明本人时返回 HTTP 200 并以登录用户发起")
        void happyPath() {
            when(approvalService.initiateApproval(OfficePlatform.FEISHU, 1L, "tpl_1", "42", "{\"days\":3}"))
                    .thenReturn(Mono.just(process()));
            when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(response());

            StepVerifier.create(call(body("42"), asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(approvalService).initiateApproval(OfficePlatform.FEISHU, 1L, "tpl_1", "42", "{\"days\":3}");
        }

        @Test
        @DisplayName("省略发起人时以登录用户发起")
        void omittedInitiatorUsesLoginUser() {
            when(approvalService.initiateApproval(OfficePlatform.FEISHU, 1L, "tpl_1", "42", "{\"days\":3}"))
                    .thenReturn(Mono.just(process()));
            when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(response());

            StepVerifier.create(call(body(null), asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(approvalService).initiateApproval(OfficePlatform.FEISHU, 1L, "tpl_1", "42", "{\"days\":3}");
        }

        @Test
        @DisplayName("缺少认证主体时业务码为未授权且不触达服务")
        void rejectsMissingPrincipal() {
            expectRejected(call(body("42"), null));
        }

        @Test
        @DisplayName("声明他人时业务码为禁止访问且不触达服务")
        void rejectsDeclaredOther() {
            expectRejected(call(body("43"), asUser(USER_ID)));
        }

        @Test
        @DisplayName("服务异常时返回 HTTP 400")
        void serviceError() {
            when(approvalService.initiateApproval(OfficePlatform.FEISHU, 1L, "tpl_1", "42", "{}"))
                    .thenReturn(Mono.error(new IllegalStateException("boom")));

            StepVerifier.create(call(
                            InitiateApprovalRequest.builder()
                                    .platform(OfficePlatform.FEISHU)
                                    .appId(1L)
                                    .processDefinitionId("tpl_1")
                                    .formData("{}")
                                    .build(),
                            asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(400))
                    .verifyComplete();
        }

        @Test
        @DisplayName("参数校验失败返回 HTTP 400")
        void validationError() {
            InitiateApprovalRequest body = InitiateApprovalRequest.builder().build();

            StepVerifier.create(call(body, asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(400))
                    .verifyComplete();

            verifyNoInteractions(approvalService);
        }
    }

    @Nested
    @DisplayName("getApprovalDetail")
    class GetApprovalDetailTest {
        @Test
        @DisplayName("happy path 返回 HTTP 200")
        void happyPath() {
            when(approvalService.getApprovalDetail("inst_1")).thenReturn(Mono.just(process()));
            when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(response());

            StepVerifier.create(handler.getApprovalDetail(MockServerRequest.builder()
                            .pathVariable("processInstanceId", "inst_1")
                            .build()))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
        }

        @Test
        @DisplayName("服务异常时返回 HTTP 400")
        void serviceError() {
            when(approvalService.getApprovalDetail("inst_1")).thenReturn(Mono.error(new IllegalStateException("boom")));

            StepVerifier.create(handler.getApprovalDetail(MockServerRequest.builder()
                            .pathVariable("processInstanceId", "inst_1")
                            .build()))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(400))
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("approveProcess")
    class ApproveProcessTest {
        private ApproveRequest body(String approverId) {
            return ApproveRequest.builder()
                    .approverId(approverId)
                    .action(ApprovalAction.APPROVE)
                    .comment("同意")
                    .build();
        }

        private Mono<ServerResponse> call(ApproveRequest body, Context user) {
            Mono<ServerResponse> response = handler.approveProcess(MockServerRequest.builder()
                    .pathVariable("processInstanceId", "inst_1")
                    .body(Mono.just(body)));
            return user == null ? response : response.contextWrite(user);
        }

        @Test
        @DisplayName("声明本人时返回 HTTP 200 并以登录用户审批")
        void happyPath() {
            when(approvalService.approveProcess("inst_1", "42", ApprovalAction.APPROVE, "同意"))
                    .thenReturn(Mono.just(process()));
            when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(response());

            StepVerifier.create(call(body("42"), asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(approvalService).approveProcess("inst_1", "42", ApprovalAction.APPROVE, "同意");
        }

        @Test
        @DisplayName("省略审批人时以登录用户审批")
        void omittedApproverUsesLoginUser() {
            when(approvalService.approveProcess("inst_1", "42", ApprovalAction.APPROVE, "同意"))
                    .thenReturn(Mono.just(process()));
            when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(response());

            StepVerifier.create(call(body(null), asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(approvalService).approveProcess("inst_1", "42", ApprovalAction.APPROVE, "同意");
        }

        @Test
        @DisplayName("缺少认证主体时业务码为未授权且不触达服务")
        void rejectsMissingPrincipal() {
            expectRejected(call(body("42"), null));
        }

        @Test
        @DisplayName("声明他人时业务码为禁止访问且不触达服务")
        void rejectsDeclaredOther() {
            expectRejected(call(body("43"), asUser(USER_ID)));
        }

        @Test
        @DisplayName("服务异常时返回 HTTP 400")
        void serviceError() {
            when(approvalService.approveProcess("inst_1", "42", ApprovalAction.REJECT, null))
                    .thenReturn(Mono.error(new IllegalStateException("boom")));

            StepVerifier.create(call(
                            ApproveRequest.builder()
                                    .action(ApprovalAction.REJECT)
                                    .build(),
                            asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(400))
                    .verifyComplete();
        }

        @Test
        @DisplayName("参数校验失败返回 HTTP 400")
        void validationError() {
            ApproveRequest body = ApproveRequest.builder().build();

            StepVerifier.create(call(body, asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(400))
                    .verifyComplete();

            verifyNoInteractions(approvalService);
        }
    }

    @Nested
    @DisplayName("cancelApproval")
    class CancelApprovalTest {
        @Test
        @DisplayName("happy path 以登录用户撤销并返回 HTTP 200")
        void happyPath() {
            when(approvalService.cancelApproval(eq("inst_1"), nullable(String.class), eq("42")))
                    .thenReturn(Mono.just(true));

            StepVerifier.create(handler.cancelApproval(MockServerRequest.builder()
                                    .pathVariable("processInstanceId", "inst_1")
                                    .build())
                            .contextWrite(asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(approvalService).cancelApproval("inst_1", null, "42");
        }

        @Test
        @DisplayName("缺少认证主体时拒绝且不触达服务")
        void rejectsMissingPrincipal() {
            StepVerifier.create(handler.cancelApproval(MockServerRequest.builder()
                            .pathVariable("processInstanceId", "inst_1")
                            .build()))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(400))
                    .verifyComplete();

            verifyNoInteractions(approvalService);
        }

        @Test
        @DisplayName("服务异常时返回 HTTP 400")
        void serviceError() {
            when(approvalService.cancelApproval(eq("inst_1"), nullable(String.class), eq("42")))
                    .thenReturn(Mono.error(new IllegalStateException("boom")));

            StepVerifier.create(handler.cancelApproval(MockServerRequest.builder()
                                    .pathVariable("processInstanceId", "inst_1")
                                    .build())
                            .contextWrite(asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(400))
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("getPendingApprovals")
    class GetPendingApprovalsTest {
        private Mono<ServerResponse> call(String declared, Context user) {
            var builder = MockServerRequest.builder();
            if (declared != null) {
                builder.queryParam("approverId", declared);
            }
            Mono<ServerResponse> response = handler.getPendingApprovals(builder.build());
            return user == null ? response : response.contextWrite(user);
        }

        @Test
        @DisplayName("省略 approverId 时按登录用户查询")
        void omittedApproverUsesLoginUser() {
            when(approvalService.getPendingApprovals("42")).thenReturn(Flux.just(process()));
            when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(response());

            StepVerifier.create(call(null, asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(approvalService).getPendingApprovals("42");
        }

        @Test
        @DisplayName("声明本人或空白时按登录用户查询")
        void declaredSelfOrBlankUsesLoginUser() {
            when(approvalService.getPendingApprovals("42")).thenReturn(Flux.just(process()));
            when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(response());

            StepVerifier.create(call("42", asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            StepVerifier.create(call("  ", asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(approvalService, org.mockito.Mockito.times(2)).getPendingApprovals("42");
        }

        @Test
        @DisplayName("缺少认证主体时业务码为未授权且不触达服务")
        void rejectsMissingPrincipal() {
            expectRejected(call("42", null));
        }

        @Test
        @DisplayName("声明他人时业务码为禁止访问且不触达服务")
        void rejectsDeclaredOther() {
            expectRejected(call("43", asUser(USER_ID)));
        }

        @Test
        @DisplayName("服务异常时返回 HTTP 400")
        void serviceError() {
            when(approvalService.getPendingApprovals("42")).thenReturn(Flux.error(new IllegalStateException("boom")));

            StepVerifier.create(call("42", asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(400))
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("getCompletedApprovals")
    class GetCompletedApprovalsTest {
        @Test
        @DisplayName("使用认证用户 ID 查询已办列表")
        void usesAuthenticatedUserId() {
            ServerRequest request = mock(ServerRequest.class);
            when(approvalService.getCompletedApprovals("42")).thenReturn(Flux.just(process()));
            when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(response());

            StepVerifier.create(handler.getCompletedApprovals(request).contextWrite(asUser(USER_ID)))
                    .assertNext(
                            result -> assertThat(result.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(approvalService).getCompletedApprovals("42");
        }

        @Test
        @DisplayName("缺少认证用户时业务码为未授权且不触达服务")
        void rejectsMissingPrincipal() {
            ServerRequest request = mock(ServerRequest.class);

            expectRejected(handler.getCompletedApprovals(request));
        }
    }

    @Nested
    @DisplayName("getMyInitiatedApprovals")
    class GetMyInitiatedApprovalsTest {
        private Mono<ServerResponse> call(String declared, Context user) {
            var builder = MockServerRequest.builder();
            if (declared != null) {
                builder.queryParam("initiatorId", declared);
            }
            Mono<ServerResponse> response = handler.getMyInitiatedApprovals(builder.build());
            return user == null ? response : response.contextWrite(user);
        }

        @Test
        @DisplayName("省略 initiatorId 时按登录用户查询")
        void omittedInitiatorUsesLoginUser() {
            when(approvalService.getMyInitiatedApprovals("42")).thenReturn(Flux.just(process()));
            when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(response());

            StepVerifier.create(call(null, asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(approvalService).getMyInitiatedApprovals("42");
        }

        @Test
        @DisplayName("声明本人时按登录用户查询")
        void declaredSelfUsesLoginUser() {
            when(approvalService.getMyInitiatedApprovals("42")).thenReturn(Flux.just(process()));
            when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(response());

            StepVerifier.create(call("42", asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(approvalService).getMyInitiatedApprovals("42");
        }

        @Test
        @DisplayName("缺少认证主体时业务码为未授权且不触达服务")
        void rejectsMissingPrincipal() {
            expectRejected(call("42", null));
        }

        @Test
        @DisplayName("声明他人时业务码为禁止访问且不触达服务")
        void rejectsDeclaredOther() {
            expectRejected(call("43", asUser(USER_ID)));
        }

        @Test
        @DisplayName("服务异常时返回 HTTP 400")
        void serviceError() {
            when(approvalService.getMyInitiatedApprovals("42"))
                    .thenReturn(Flux.error(new IllegalStateException("boom")));

            StepVerifier.create(call("42", asUser(USER_ID)))
                    .assertNext(r -> assertThat(r.statusCode().value()).isEqualTo(400))
                    .verifyComplete();
        }
    }
}
