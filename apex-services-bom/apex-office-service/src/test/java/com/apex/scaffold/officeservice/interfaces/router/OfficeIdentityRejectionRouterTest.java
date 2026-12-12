package com.apex.scaffold.officeservice.interfaces.router;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.office.application.OfficeApprovalService;
import com.apex.scaffold.office.application.OfficeOrganizationSyncService;
import com.apex.scaffold.office.domain.OfficePlatform;
import com.apex.scaffold.office.domain.approval.ApprovalAction;
import com.apex.scaffold.office.domain.approval.ApprovalProcess;
import com.apex.scaffold.office.domain.approval.ApprovalStatus;
import com.apex.scaffold.office.notify.application.NotifyApplicationService;
import com.apex.scaffold.officeservice.interfaces.assembler.office.ApprovalProcessAssembler;
import com.apex.scaffold.officeservice.interfaces.assembler.office.NotifyAssembler;
import com.apex.scaffold.officeservice.interfaces.dto.office.approval.ApprovalProcessResponse;
import com.apex.scaffold.officeservice.interfaces.handler.office.OfficeApprovalHandler;
import com.apex.scaffold.officeservice.interfaces.handler.office.OfficeNotifyHandler;
import com.apex.scaffold.officeservice.interfaces.handler.office.OfficeSyncWizardHandler;
import com.apex.scaffold.officeservice.interfaces.router.office.OfficeApprovalRouter;
import com.apex.scaffold.officeservice.interfaces.router.office.OfficeNotifyRouter;
import com.apex.scaffold.officeservice.interfaces.router.office.OfficeSyncWizardRouter;
import com.apex.scaffold.officeservice.interfaces.security.AuthenticatedUser;
import com.apex.scaffold.officeservice.interfaces.util.RequestHandlerUtil;
import jakarta.validation.Validation;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 通知、同步向导与审批自助入口经真实路由匹配后的认证主体回归。
 *
 * <p>处理器级用例直接调用方法，只能断言状态码。这里单独绑定三组 Router，经真实响应写出路径同时断言
 * HTTP 400 与响应体业务码，并确认未触达应用服务。通知与同步预检在缺少认证主体时拒绝；审批的待办、
 * 发起列表、发起审批、审批动作与已办列表把操作人绑定到登录用户：缺少主体返回 {@code UNAUTHORIZED}，
 * 声明他人返回 {@code FORBIDDEN}，省略或声明本人时以登录用户调用应用服务。
 *
 * @author Apex Team
 * @since 1.3.2
 */
@DisplayName("办公同根认证入口身份回归")
class OfficeIdentityRejectionRouterTest {

    /** 登录用户 ID：审批自助入口的操作人只能是它。 */
    private static final long USER_ID = 42L;

    private NotifyApplicationService notifyService;
    private OfficeOrganizationSyncService syncService;
    private OfficeApprovalService approvalService;
    private ApprovalProcessAssembler assembler;
    private WebTestClient anonymous;
    private WebTestClient authenticated;

    @BeforeEach
    void setUp() {
        RequestHandlerUtil requestHandlerUtil =
                new RequestHandlerUtil(Validation.buildDefaultValidatorFactory().getValidator());
        notifyService = mock(NotifyApplicationService.class);
        syncService = mock(OfficeOrganizationSyncService.class);
        approvalService = mock(OfficeApprovalService.class);
        assembler = mock(ApprovalProcessAssembler.class);
        RouterFunction<ServerResponse> routes = new OfficeNotifyRouter(
                        new OfficeNotifyHandler(notifyService, mock(NotifyAssembler.class), requestHandlerUtil))
                .officeNotifyRoutes()
                .and(new OfficeSyncWizardRouter(new OfficeSyncWizardHandler(syncService, requestHandlerUtil))
                        .officeSyncWizardRoutes())
                .and(new OfficeApprovalRouter()
                        .approvalRoutes(new OfficeApprovalHandler(approvalService, assembler, requestHandlerUtil)));
        anonymous = WebTestClient.bindToRouterFunction(routes).build();
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                new AuthenticatedUser(USER_ID, "open-" + USER_ID, "1"), null, List.of());
        authenticated = WebTestClient.bindToRouterFunction(routes)
                .webFilter((exchange, chain) -> chain.filter(exchange)
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication)))
                .build();
    }

    /**
     * 断言请求被拒绝，且响应体业务码等于给定结果码。
     *
     * <p>路由器单独绑定时没有安全过滤器，处理器兜底逻辑经 {@code RequestHandlerUtil handleError}
     * 收敛为 HTTP 400，拒绝原因只体现在响应体的业务码上。
     *
     * @param request 待发送的请求
     * @param expected 处理器约定的拒绝业务码
     */
    private void expectRejected(WebTestClient.RequestHeadersSpec<?> request, ResultCode expected) {
        request.exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo(expected.getCode());
    }

    /** 通知模板删除在缺少认证主体时拒绝，不触达通知服务。 */
    @Test
    @DisplayName("通知模板删除缺少认证主体时返回 400 且业务码为未授权")
    void notifyTemplateDeleteRejectsMissingIdentity() {
        expectRejected(anonymous.delete().uri("/api/v2/office/notify/templates/9"), ResultCode.UNAUTHORIZED);

        verifyNoInteractions(notifyService);
    }

    /** 同步预检先取可信租户再读请求体，缺少认证主体时不解析请求体也不触达同步服务。 */
    @Test
    @DisplayName("同步预检缺少认证主体时返回 400 且业务码为未授权")
    void syncPreflightRejectsMissingIdentity() {
        expectRejected(
                anonymous
                        .post()
                        .uri("/api/v2/office/sync/preflight")
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue("{\"platform\":\"FEISHU\"}"),
                ResultCode.UNAUTHORIZED);

        verifyNoInteractions(syncService);
    }

    /** 审批的五个自助入口在缺少认证主体时全部拒绝，不触达审批服务。 */
    @Test
    @DisplayName("审批自助入口缺少认证主体时返回 400 且业务码为未授权")
    void approvalSelfServiceEntriesRejectMissingIdentity() {
        String user = String.valueOf(USER_ID);
        expectRejected(anonymous.get().uri("/api/office/approvals/completed"), ResultCode.UNAUTHORIZED);
        expectRejected(anonymous.get().uri("/api/office/approvals/pending"), ResultCode.UNAUTHORIZED);
        expectRejected(
                anonymous.get().uri("/api/office/approvals/pending?approverId=" + user), ResultCode.UNAUTHORIZED);
        expectRejected(
                anonymous.get().uri("/api/office/approvals/initiated?initiatorId=" + user), ResultCode.UNAUTHORIZED);
        expectRejected(
                anonymous
                        .post()
                        .uri("/api/office/approvals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue("{\"platform\":\"FEISHU\",\"appId\":1,\"processDefinitionId\":\"tpl_1\","
                                + "\"initiatorId\":\"" + user + "\",\"formData\":\"{}\"}"),
                ResultCode.UNAUTHORIZED);
        expectRejected(
                anonymous
                        .post()
                        .uri("/api/office/approvals/inst-1/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue("{\"approverId\":\"" + user + "\",\"action\":\"APPROVE\"}"),
                ResultCode.UNAUTHORIZED);
        // 撤销同样绑定登录用户（只有发起人可撤销），缺少主体时同样是未授权。
        expectRejected(anonymous.delete().uri("/api/office/approvals/inst-1"), ResultCode.UNAUTHORIZED);

        verifyNoInteractions(approvalService);
    }

    /** 审批自助入口声明他人时拒绝：查询参数与请求体两种声明方式都覆盖。 */
    @Test
    @DisplayName("审批自助入口声明他人时返回 400 且业务码为禁止访问")
    void approvalSelfServiceEntriesRejectDeclaredOtherIdentity() {
        String other = String.valueOf(USER_ID + 1);
        expectRejected(
                authenticated.get().uri("/api/office/approvals/pending?approverId=" + other), ResultCode.FORBIDDEN);
        expectRejected(
                authenticated.get().uri("/api/office/approvals/initiated?initiatorId=" + other), ResultCode.FORBIDDEN);
        expectRejected(
                authenticated
                        .post()
                        .uri("/api/office/approvals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue("{\"platform\":\"FEISHU\",\"appId\":1,\"processDefinitionId\":\"tpl_1\","
                                + "\"initiatorId\":\"" + other + "\",\"formData\":\"{}\"}"),
                ResultCode.FORBIDDEN);
        expectRejected(
                authenticated
                        .post()
                        .uri("/api/office/approvals/inst-1/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue("{\"approverId\":\"" + other + "\",\"action\":\"APPROVE\"}"),
                ResultCode.FORBIDDEN);

        verifyNoInteractions(approvalService);
    }

    /** 省略声明或声明本人时都以登录用户调用应用服务，已登录请求正常返回。 */
    @Test
    @DisplayName("审批自助入口省略或声明本人时以登录用户调用应用服务")
    void approvalSelfServiceEntriesUseAuthenticatedUser() {
        String user = String.valueOf(USER_ID);
        ApprovalProcess process = ApprovalProcess.builder()
                .id(1L)
                .tenantCode("1")
                .platform("FEISHU")
                .platformInstanceId("pinst_1")
                .processInstanceId("inst-1")
                .templateId("tpl_1")
                .initiatorId(user)
                .status(ApprovalStatus.PENDING)
                .build();
        when(approvalService.getPendingApprovals(user)).thenReturn(Flux.just(process));
        when(approvalService.getCompletedApprovals(user)).thenReturn(Flux.just(process));
        when(approvalService.getMyInitiatedApprovals(user)).thenReturn(Flux.just(process));
        when(approvalService.initiateApproval(OfficePlatform.FEISHU, 1L, "tpl_1", user, "{}"))
                .thenReturn(Mono.just(process));
        when(approvalService.approveProcess("inst-1", user, ApprovalAction.APPROVE, null))
                .thenReturn(Mono.just(process));
        // 装配器返回真实响应对象：响应式流不允许映射结果为 null。
        when(assembler.toResponse(any(ApprovalProcess.class))).thenReturn(new ApprovalProcessResponse());

        authenticated
                .get()
                .uri("/api/office/approvals/pending")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo(ResultCode.SUCCESS.getCode())
                .jsonPath("$.data.length()")
                .isEqualTo(1);
        authenticated
                .get()
                .uri("/api/office/approvals/pending?approverId=" + user)
                .exchange()
                .expectStatus()
                .isOk();
        authenticated
                .get()
                .uri("/api/office/approvals/initiated")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo(ResultCode.SUCCESS.getCode())
                .jsonPath("$.data.length()")
                .isEqualTo(1);
        authenticated
                .get()
                .uri("/api/office/approvals/initiated?initiatorId=" + user)
                .exchange()
                .expectStatus()
                .isOk();
        authenticated
                .get()
                .uri("/api/office/approvals/completed")
                .exchange()
                .expectStatus()
                .isOk();
        authenticated
                .post()
                .uri("/api/office/approvals")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"platform\":\"FEISHU\",\"appId\":1,\"processDefinitionId\":\"tpl_1\","
                        + "\"initiatorId\":\"" + user + "\",\"formData\":\"{}\"}")
                .exchange()
                .expectStatus()
                .isOk();
        authenticated
                .post()
                .uri("/api/office/approvals")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"platform\":\"FEISHU\",\"appId\":1,\"processDefinitionId\":\"tpl_1\","
                        + "\"formData\":\"{}\"}")
                .exchange()
                .expectStatus()
                .isOk();
        authenticated
                .post()
                .uri("/api/office/approvals/inst-1/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"approverId\":\"" + user + "\",\"action\":\"APPROVE\"}")
                .exchange()
                .expectStatus()
                .isOk();
        authenticated
                .post()
                .uri("/api/office/approvals/inst-1/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"action\":\"APPROVE\"}")
                .exchange()
                .expectStatus()
                .isOk();

        verify(approvalService, org.mockito.Mockito.times(2)).getPendingApprovals(user);
        verify(approvalService).getCompletedApprovals(user);
        verify(approvalService, org.mockito.Mockito.times(2)).getMyInitiatedApprovals(user);
        verify(approvalService, org.mockito.Mockito.times(2))
                .initiateApproval(OfficePlatform.FEISHU, 1L, "tpl_1", user, "{}");
        verify(approvalService, org.mockito.Mockito.times(2))
                .approveProcess("inst-1", user, ApprovalAction.APPROVE, null);
    }
}
