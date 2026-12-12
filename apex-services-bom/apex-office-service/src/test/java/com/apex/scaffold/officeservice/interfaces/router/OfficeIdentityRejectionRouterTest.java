package com.apex.scaffold.officeservice.interfaces.router;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.office.application.OfficeApprovalService;
import com.apex.scaffold.office.application.OfficeOrganizationSyncService;
import com.apex.scaffold.office.notify.application.NotifyApplicationService;
import com.apex.scaffold.officeservice.interfaces.assembler.office.ApprovalProcessAssembler;
import com.apex.scaffold.officeservice.interfaces.assembler.office.NotifyAssembler;
import com.apex.scaffold.officeservice.interfaces.handler.office.OfficeApprovalHandler;
import com.apex.scaffold.officeservice.interfaces.handler.office.OfficeNotifyHandler;
import com.apex.scaffold.officeservice.interfaces.handler.office.OfficeSyncWizardHandler;
import com.apex.scaffold.officeservice.interfaces.router.office.OfficeApprovalRouter;
import com.apex.scaffold.officeservice.interfaces.router.office.OfficeNotifyRouter;
import com.apex.scaffold.officeservice.interfaces.router.office.OfficeSyncWizardRouter;
import com.apex.scaffold.officeservice.interfaces.util.RequestHandlerUtil;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * 通知、同步向导与已办审批经真实路由匹配后的未认证落点回归。
 *
 * <p>处理器级用例直接调用方法，只能断言状态码。这里单独绑定三组 Router，不设置安全上下文，
 * 经真实响应写出路径同时断言 HTTP 400 与响应体业务码，并确认未触达应用服务。通知与同步预检
 * 的业务码为 {@code UNAUTHORIZED}；已办审批沿用修复前的通用错误语义，本类如实固定现状。
 *
 * @author Apex Team
 * @since 1.3.2
 */
@DisplayName("办公同根认证入口未认证落点回归")
class OfficeIdentityRejectionRouterTest {

    private NotifyApplicationService notifyService;
    private OfficeOrganizationSyncService syncService;
    private OfficeApprovalService approvalService;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        RequestHandlerUtil requestHandlerUtil =
                new RequestHandlerUtil(Validation.buildDefaultValidatorFactory().getValidator());
        notifyService = mock(NotifyApplicationService.class);
        syncService = mock(OfficeOrganizationSyncService.class);
        approvalService = mock(OfficeApprovalService.class);
        RouterFunction<ServerResponse> routes = new OfficeNotifyRouter(
                        new OfficeNotifyHandler(notifyService, mock(NotifyAssembler.class), requestHandlerUtil))
                .officeNotifyRoutes()
                .and(new OfficeSyncWizardRouter(new OfficeSyncWizardHandler(syncService, requestHandlerUtil))
                        .officeSyncWizardRoutes())
                .and(new OfficeApprovalRouter()
                        .approvalRoutes(new OfficeApprovalHandler(
                                approvalService, mock(ApprovalProcessAssembler.class), requestHandlerUtil)));
        client = WebTestClient.bindToRouterFunction(routes).build();
    }

    /**
     * 断言请求被拒绝，且响应体业务码等于给定结果码。
     *
     * <p>路由器单独绑定时没有安全过滤器，处理器兜底逻辑经 {@code RequestHandlerUtil.handleError}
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
        expectRejected(client.delete().uri("/api/v2/office/notify/templates/9"), ResultCode.UNAUTHORIZED);

        verifyNoInteractions(notifyService);
    }

    /** 同步预检先取可信租户再读请求体，缺少认证主体时不解析请求体也不触达同步服务。 */
    @Test
    @DisplayName("同步预检缺少认证主体时返回 400 且业务码为未授权")
    void syncPreflightRejectsMissingIdentity() {
        expectRejected(
                client.post()
                        .uri("/api/v2/office/sync/preflight")
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue("{\"platform\":\"FEISHU\"}"),
                ResultCode.UNAUTHORIZED);

        verifyNoInteractions(syncService);
    }

    /**
     * 已办审批列表缺少认证用户时拒绝，不触达审批服务。
     *
     * <p>该处理器缺少主体时抛的是通用异常而不是未授权业务异常，修复前即如此，业务码因此是
     * {@code ERROR}。这里固定现状；它与通知、同步预检的未授权码不一致，是否对齐另行处理。
     */
    @Test
    @DisplayName("已办审批列表缺少认证主体时返回 400 且业务码为通用错误")
    void completedApprovalsRejectsMissingIdentity() {
        expectRejected(client.get().uri("/api/office/approvals/completed"), ResultCode.ERROR);

        verifyNoInteractions(approvalService);
    }
}
