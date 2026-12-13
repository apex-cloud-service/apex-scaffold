package com.apex.scaffold.office.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.office.domain.OfficePlatform;
import com.apex.scaffold.office.domain.approval.ApprovalAction;
import com.apex.scaffold.office.domain.approval.ApprovalCancelOperation;
import com.apex.scaffold.office.domain.approval.ApprovalCancelOperationRepository;
import com.apex.scaffold.office.domain.approval.ApprovalCancelStatus;
import com.apex.scaffold.office.domain.approval.ApprovalProcess;
import com.apex.scaffold.office.domain.approval.ApprovalProcessRepository;
import com.apex.scaffold.office.domain.approval.ApprovalRecord;
import com.apex.scaffold.office.domain.approval.ApprovalStatus;
import com.apex.scaffold.office.domain.port.ApprovalPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class OfficeApprovalServiceTest {
    private static final String TENANT = "1";

    @Mock
    private ApprovalProcessRepository repository;

    @Mock
    private ApprovalCancelOperationRepository cancelOperationRepository;

    @Mock
    private ApprovalPort client;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private OfficeApprovalService service;

    @BeforeEach
    void setUp() {
        service = new OfficeApprovalService(
                repository,
                cancelOperationRepository,
                new HashMap<>(Map.of(
                        "feishuApprovalClient", client,
                        "dingtalkApprovalClient", client,
                        "wecomApprovalClient", client)),
                objectMapper);
    }

    @Test
    void initiateApproval_savesProcess() {
        when(client.createApproval(anyString(), anyString(), any(), anyMap(), anyString()))
                .thenReturn(Mono.just("remote-1"));
        ApprovalProcess saved = ApprovalProcess.builder()
                .processInstanceId("local-1")
                .platform("FEISHU")
                .platformInstanceId("remote-1")
                .build();
        when(repository.save(any())).thenReturn(Mono.just(saved));
        StepVerifier.create(service.initiateApproval(OfficePlatform.FEISHU, 1L, "tpl", "user", "{}")
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(saved)
                .verifyComplete();

        ArgumentCaptor<ApprovalProcess> processCaptor = ArgumentCaptor.forClass(ApprovalProcess.class);
        verify(repository).save(processCaptor.capture());
        assertThat(processCaptor.getValue().getFormData()).isEqualTo("{}");
        assertThat(processCaptor.getValue().getCurrentApproverIds()).isEqualTo("[]");
        assertThat(processCaptor.getValue().getTenantCode()).isEqualTo(TENANT);
        assertThat(processCaptor.getValue().getTenantId()).isNull();
    }

    @Test
    void initiateApproval_missingTenantNeverCallsPlatformOrRepository() {
        StepVerifier.create(service.initiateApproval(OfficePlatform.FEISHU, 1L, "tpl", "user", "{}"))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BusinessException.class)
                        .extracting(e -> ((BusinessException) e).getCode())
                        .isEqualTo(ResultCode.FORBIDDEN.getCode()))
                .verify();

        verifyNoInteractions(client, repository, cancelOperationRepository);
    }

    @Test
    void initiateApproval_bindsProcessToTheExactTrustedTenantCode() {
        when(client.createApproval(anyString(), anyString(), any(), anyMap(), anyString()))
                .thenReturn(Mono.just("remote-1"));
        when(repository.save(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        StepVerifier.create(service.initiateApproval(OfficePlatform.FEISHU, 1L, "tpl", "user", "{}")
                        .contextWrite(TenantContext.withTenant("Acme_01")))
                .assertNext(process -> {
                    assertThat(process.getTenantCode()).isEqualTo("Acme_01");
                    assertThat(process.getTenantId()).isNull();
                })
                .verifyComplete();
    }

    @Test
    void cancelApproval_missingTenantNeverTouchesRepositoriesOrPlatform() {
        StepVerifier.create(service.cancelApproval("inst-1", "key-1"))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BusinessException.class)
                        .extracting(e -> ((BusinessException) e).getCode())
                        .isEqualTo(ResultCode.FORBIDDEN.getCode()))
                .verify();

        verifyNoInteractions(client, repository, cancelOperationRepository);
    }

    @Test
    void getCompletedApprovals_delegatesToRepository() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("completed-1")
                .status(ApprovalStatus.APPROVED)
                .build();
        when(repository.findCompletedByApprover("42")).thenReturn(Mono.just(java.util.List.of(process)));

        StepVerifier.create(service.getCompletedApprovals("42"))
                .expectNext(process)
                .verifyComplete();

        verify(repository).findCompletedByApprover("42");
    }

    @Test
    void getApprovalDetail_missingProcessErrors() {
        when(repository.findByProcessInstanceId("missing")).thenReturn(Mono.empty());
        StepVerifier.create(service.getApprovalDetail("missing"))
                .expectError(RuntimeException.class)
                .verify();
    }

    @Test
    void getApprovalDetail_parsesFeishuTaskList() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("local-1")
                .platform("FEISHU")
                .platformInstanceId("remote-1")
                .build();
        when(repository.findByProcessInstanceId("local-1")).thenReturn(Mono.just(process));
        when(client.getApprovalDetail("remote-1"))
                .thenReturn(Mono.just(Map.of(
                        "task_list",
                        java.util.List.of(
                                Map.of(
                                        "user_id", "u1",
                                        "action", "APPROVED",
                                        "comment", "ok",
                                        "create_time", "1700000000000"),
                                Map.of(
                                        "user_id", "u2",
                                        "action", "REJECT",
                                        "comment", "no",
                                        "create_time", 1700000001000L)))));

        StepVerifier.create(service.getApprovalDetail("local-1"))
                .assertNext(detail -> {
                    assertThat(detail.getRecords()).hasSize(2);
                    ApprovalRecord first = detail.getRecords().get(0);
                    assertThat(first.getApproverId()).isEqualTo("u1");
                    assertThat(first.getAction()).isEqualTo(ApprovalAction.APPROVE);
                    assertThat(first.getComment()).isEqualTo("ok");
                    assertThat(first.getApprovalTime()).isNotNull();
                    assertThat(first.getNodeOrder()).isEqualTo(1);
                    ApprovalRecord second = detail.getRecords().get(1);
                    assertThat(second.getApproverId()).isEqualTo("u2");
                    assertThat(second.getAction()).isEqualTo(ApprovalAction.REJECT);
                    assertThat(second.getNodeOrder()).isEqualTo(2);
                })
                .verifyComplete();
    }

    @Test
    void getApprovalDetail_parsesWecomApproverAttr() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("local-2")
                .platform("WECOM")
                .platformInstanceId("remote-2")
                .build();
        when(repository.findByProcessInstanceId("local-2")).thenReturn(Mono.just(process));
        when(client.getApprovalDetail("remote-2"))
                .thenReturn(Mono.just(Map.of(
                        "info",
                        Map.of(
                                "record",
                                java.util.List.of(Map.of(
                                        "sp_status",
                                        "2",
                                        "approverattr",
                                        java.util.List.of(Map.of(
                                                "userid", "w1",
                                                "approve_name", "张三",
                                                "speech", "同意",
                                                "sp_time", "1700000000"))))))));

        StepVerifier.create(service.getApprovalDetail("local-2"))
                .assertNext(detail -> {
                    assertThat(detail.getRecords()).hasSize(1);
                    ApprovalRecord record = detail.getRecords().get(0);
                    assertThat(record.getApproverId()).isEqualTo("w1");
                    assertThat(record.getApproverName()).isEqualTo("张三");
                    assertThat(record.getAction()).isEqualTo(ApprovalAction.APPROVE);
                    assertThat(record.getComment()).isEqualTo("同意");
                    assertThat(record.getApprovalTime()).isNotNull();
                })
                .verifyComplete();
    }

    @Test
    void getApprovalDetail_parsesDingtalkTasks() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("local-3")
                .platform("DINGTALK")
                .platformInstanceId("remote-3")
                .build();
        when(repository.findByProcessInstanceId("local-3")).thenReturn(Mono.just(process));
        when(client.getApprovalDetail("remote-3"))
                .thenReturn(Mono.just(Map.of(
                        "tasks",
                        java.util.List.of(Map.of(
                                "userid", "d1", "action", "AGREE", "remark", "fine", "createTime", 1700000000000L)))));

        StepVerifier.create(service.getApprovalDetail("local-3"))
                .assertNext(detail -> {
                    assertThat(detail.getRecords()).hasSize(1);
                    ApprovalRecord record = detail.getRecords().get(0);
                    assertThat(record.getApproverId()).isEqualTo("d1");
                    assertThat(record.getAction()).isEqualTo(ApprovalAction.APPROVE);
                    assertThat(record.getComment()).isEqualTo("fine");
                    assertThat(record.getApprovalTime()).isNotNull();
                })
                .verifyComplete();
    }

    @Test
    void getApprovalDetail_unknownStructureDegradesToEmptyRecords() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("local-4")
                .platform("FEISHU")
                .platformInstanceId("remote-4")
                .build();
        when(repository.findByProcessInstanceId("local-4")).thenReturn(Mono.just(process));
        when(client.getApprovalDetail("remote-4")).thenReturn(Mono.just(Map.of("foo", "bar")));

        StepVerifier.create(service.getApprovalDetail("local-4"))
                .assertNext(detail -> assertThat(detail.getRecords()).isEmpty())
                .verifyComplete();
    }

    @Test
    void cancelApproval_completedOperationReplaysSuccess() {
        ApprovalCancelOperation operation = ApprovalCancelOperation.builder()
                .id(9L)
                .tenantCode(TENANT)
                .processInstanceId("inst-1")
                .idempotencyKey("key-1")
                .status(ApprovalCancelStatus.COMPLETED)
                .build();
        when(cancelOperationRepository.findByTenantAndKey("key-1")).thenReturn(Mono.just(operation));

        StepVerifier.create(service.cancelApproval("inst-1", "key-1").contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(true)
                .verifyComplete();

        verify(client, never()).cancelApproval(anyString(), anyString());
        verify(cancelOperationRepository, never()).update(any());
    }

    @Test
    void cancelApproval_remoteCancelledReplaysLocalCompensation() {
        ApprovalCancelOperation operation = ApprovalCancelOperation.builder()
                .id(7L)
                .tenantCode(TENANT)
                .processInstanceId("inst-2")
                .idempotencyKey("key-2")
                .status(ApprovalCancelStatus.REMOTE_CANCELLED)
                .build();
        when(cancelOperationRepository.findByTenantAndKey("key-2")).thenReturn(Mono.just(operation));
        when(cancelOperationRepository.completeCancel("inst-2", 7L)).thenReturn(Mono.just(true));

        StepVerifier.create(service.cancelApproval("inst-2", "key-2").contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(true)
                .verifyComplete();

        verify(client, never()).cancelApproval(anyString(), anyString());
        verify(cancelOperationRepository).completeCancel("inst-2", 7L);
    }

    @Test
    void cancelApproval_pendingOperationRejectsReplay() {
        ApprovalCancelOperation operation = ApprovalCancelOperation.builder()
                .id(3L)
                .tenantCode(TENANT)
                .processInstanceId("inst-3")
                .idempotencyKey("key-3")
                .status(ApprovalCancelStatus.PENDING)
                .build();
        when(cancelOperationRepository.findByTenantAndKey("key-3")).thenReturn(Mono.just(operation));

        StepVerifier.create(service.cancelApproval("inst-3", "key-3").contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorMessage("撤销操作正在处理中，请稍后重试")
                .verify();

        verify(client, never()).cancelApproval(anyString(), anyString());
    }

    @Test
    void cancelApproval_failedOperationRetriesFromScratch() {
        ApprovalCancelOperation operation = ApprovalCancelOperation.builder()
                .id(5L)
                .tenantCode(TENANT)
                .processInstanceId("inst-4")
                .idempotencyKey("key-4")
                .status(ApprovalCancelStatus.FAILED)
                .errorMessage("前一次失败")
                .build();
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("inst-4")
                .platform("FEISHU")
                .platformInstanceId("remote-4")
                .initiatorId("u1")
                .status(ApprovalStatus.PENDING)
                .build();
        when(cancelOperationRepository.findByTenantAndKey("key-4")).thenReturn(Mono.just(operation));
        when(cancelOperationRepository.update(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(repository.findByProcessInstanceId("inst-4")).thenReturn(Mono.just(process));
        when(client.cancelApproval("remote-4", "u1")).thenReturn(Mono.just(true));
        when(cancelOperationRepository.completeCancel("inst-4", 5L)).thenReturn(Mono.just(true));

        StepVerifier.create(service.cancelApproval("inst-4", "key-4").contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(true)
                .verifyComplete();

        verify(cancelOperationRepository, times(2)).update(any());
        assertThat(operation.getStatus()).isEqualTo(ApprovalCancelStatus.REMOTE_CANCELLED);
        assertThat(operation.getErrorMessage()).isNull();
    }

    @Test
    void cancelApproval_remoteRejectionMarksFailed() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("inst-5")
                .platform("FEISHU")
                .platformInstanceId("remote-5")
                .initiatorId("u5")
                .status(ApprovalStatus.PENDING)
                .build();
        when(cancelOperationRepository.findByTenantAndKey("key-5")).thenReturn(Mono.empty());
        when(repository.findByProcessInstanceId("inst-5")).thenReturn(Mono.just(process));
        when(cancelOperationRepository.save(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(cancelOperationRepository.update(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(client.cancelApproval("remote-5", "u5")).thenReturn(Mono.just(false));

        StepVerifier.create(service.cancelApproval("inst-5", "key-5").contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(false)
                .verifyComplete();

        ArgumentCaptor<ApprovalCancelOperation> saved = ArgumentCaptor.forClass(ApprovalCancelOperation.class);
        verify(cancelOperationRepository).save(saved.capture());
        assertThat(saved.getValue().getTenantCode()).isEqualTo(TENANT);
        assertThat(saved.getValue().getTenantId()).isNull();
        ArgumentCaptor<ApprovalCancelOperation> captor = ArgumentCaptor.forClass(ApprovalCancelOperation.class);
        verify(cancelOperationRepository).update(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(ApprovalCancelStatus.FAILED);
        assertThat(captor.getValue().getErrorMessage()).isEqualTo("远端平台拒绝撤销");
        verify(cancelOperationRepository, never()).completeCancel(anyString(), anyLong());
    }

    @Test
    void cancelApproval_remoteErrorMarksFailed() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("inst-6")
                .platform("FEISHU")
                .platformInstanceId("remote-6")
                .initiatorId("u6")
                .status(ApprovalStatus.PENDING)
                .build();
        when(cancelOperationRepository.findByTenantAndKey("key-6")).thenReturn(Mono.empty());
        when(repository.findByProcessInstanceId("inst-6")).thenReturn(Mono.just(process));
        when(cancelOperationRepository.save(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(cancelOperationRepository.update(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(client.cancelApproval("remote-6", "u6")).thenReturn(Mono.error(new IllegalStateException("远端超时")));

        StepVerifier.create(service.cancelApproval("inst-6", "key-6").contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(false)
                .verifyComplete();

        ArgumentCaptor<ApprovalCancelOperation> captor = ArgumentCaptor.forClass(ApprovalCancelOperation.class);
        verify(cancelOperationRepository).update(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(ApprovalCancelStatus.FAILED);
        assertThat(captor.getValue().getErrorMessage()).isEqualTo("远端超时");
        verify(cancelOperationRepository, never()).completeCancel(anyString(), anyLong());
    }

    @Test
    void cancelApproval_blankIdempotencyKeyDerivesAutoKey() {
        ApprovalCancelOperation operation = ApprovalCancelOperation.builder()
                .id(3L)
                .tenantCode(TENANT)
                .processInstanceId("inst-7")
                .idempotencyKey("auto:inst-7")
                .status(ApprovalCancelStatus.COMPLETED)
                .build();
        when(cancelOperationRepository.findByTenantAndKey("auto:inst-7")).thenReturn(Mono.just(operation));

        StepVerifier.create(service.cancelApproval("inst-7", "   ").contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(true)
                .verifyComplete();
        StepVerifier.create(service.cancelApproval("inst-7").contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(true)
                .verifyComplete();

        verify(cancelOperationRepository, times(2)).findByTenantAndKey("auto:inst-7");
    }

    @Test
    void cancelApproval_localCompensationFailureKeepsRemoteCancelledStage() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("inst-8")
                .platform("FEISHU")
                .platformInstanceId("remote-8")
                .initiatorId("u8")
                .status(ApprovalStatus.PENDING)
                .build();
        when(cancelOperationRepository.findByTenantAndKey("key-8")).thenReturn(Mono.empty());
        when(repository.findByProcessInstanceId("inst-8")).thenReturn(Mono.just(process));
        when(cancelOperationRepository.save(any())).thenAnswer(invocation -> {
            ApprovalCancelOperation pending = invocation.getArgument(0);
            pending.setId(11L);
            return Mono.just(pending);
        });
        when(cancelOperationRepository.update(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(client.cancelApproval("remote-8", "u8")).thenReturn(Mono.just(true));
        when(cancelOperationRepository.completeCancel("inst-8", 11L)).thenReturn(Mono.just(false));

        StepVerifier.create(service.cancelApproval("inst-8", "key-8").contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(true)
                .verifyComplete();

        ArgumentCaptor<ApprovalCancelOperation> captor = ArgumentCaptor.forClass(ApprovalCancelOperation.class);
        verify(cancelOperationRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(ApprovalCancelStatus.REMOTE_CANCELLED);
        verify(cancelOperationRepository).completeCancel("inst-8", 11L);
    }

    @Test
    void cancelApproval_rejectsOperatorThatIsNotInitiator() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("inst-9")
                .platform("FEISHU")
                .platformInstanceId("remote-9")
                .initiatorId("100")
                .status(ApprovalStatus.PENDING)
                .build();
        when(repository.findByProcessInstanceId("inst-9")).thenReturn(Mono.just(process));

        StepVerifier.create(
                        service.cancelApproval("inst-9", "key-9", "200").contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                e -> assertThat(e.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                .verify();

        // 越权请求不得产生编排记录或触发远端撤销。
        verifyNoInteractions(client, cancelOperationRepository);
    }

    @Test
    void cancelApproval_allowsInitiator() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("inst-10")
                .platform("FEISHU")
                .platformInstanceId("remote-10")
                .initiatorId("100")
                .status(ApprovalStatus.PENDING)
                .build();
        when(repository.findByProcessInstanceId("inst-10")).thenReturn(Mono.just(process));
        when(cancelOperationRepository.findByTenantAndKey("key-10")).thenReturn(Mono.empty());
        when(cancelOperationRepository.save(any())).thenAnswer(call -> {
            ApprovalCancelOperation op = call.getArgument(0);
            op.setId(31L);
            return Mono.just(op);
        });
        when(cancelOperationRepository.update(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(client.cancelApproval("remote-10", "100")).thenReturn(Mono.just(true));
        when(cancelOperationRepository.completeCancel("inst-10", 31L)).thenReturn(Mono.just(true));

        StepVerifier.create(service.cancelApproval("inst-10", "key-10", "100")
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void approveProcess_rejectsOperatorOutsideCurrentApprovers() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("inst-11")
                .platform("FEISHU")
                .platformInstanceId("remote-11")
                .currentApproverIds("[\"100\",\"101\"]")
                .status(ApprovalStatus.PENDING)
                .build();
        when(repository.findByProcessInstanceId("inst-11")).thenReturn(Mono.just(process));

        StepVerifier.create(service.approveProcess("inst-11", "999", ApprovalAction.APPROVE, "ok"))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                e -> assertThat(e.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                .verify();

        verifyNoInteractions(client);
    }

    @Test
    void approveProcess_allowsListedApprover() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("inst-12")
                .platform("FEISHU")
                .platformInstanceId("remote-12")
                .currentApproverIds("[\"100\",\"101\"]")
                .status(ApprovalStatus.PENDING)
                .build();
        when(repository.findByProcessInstanceId("inst-12")).thenReturn(Mono.just(process));
        when(client.approveProcess("remote-12", "101", "APPROVE", "ok")).thenReturn(Mono.just(true));
        when(repository.update(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));

        StepVerifier.create(service.approveProcess("inst-12", "101", ApprovalAction.APPROVE, "ok"))
                .assertNext(result -> assertThat(result.getStatus()).isEqualTo(ApprovalStatus.APPROVED))
                .verifyComplete();
    }

    @Test
    void approveProcess_allowsAnyOperatorWhenApproverListIsEmpty() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("inst-13")
                .platform("FEISHU")
                .platformInstanceId("remote-13")
                .currentApproverIds("[]")
                .status(ApprovalStatus.PENDING)
                .build();
        when(repository.findByProcessInstanceId("inst-13")).thenReturn(Mono.just(process));
        when(client.approveProcess("remote-13", "999", "APPROVE", null)).thenReturn(Mono.just(true));
        when(repository.update(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));

        StepVerifier.create(service.approveProcess("inst-13", "999", ApprovalAction.APPROVE, null))
                .assertNext(result -> assertThat(result.getStatus()).isEqualTo(ApprovalStatus.APPROVED))
                .verifyComplete();
    }

    @Test
    void cancelApproval_rejectsMissingProcessInsteadOfSkippingOwnershipCheck() {
        // 流程不存在且带操作人：必须显式报不存在，不能因为归属校验流为空而放行。
        when(repository.findByProcessInstanceId("missing-with-operator")).thenReturn(Mono.empty());

        StepVerifier.create(service.cancelApproval("missing-with-operator", "key-m", "100")
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                e -> assertThat(e.getCode()).isEqualTo(ResultCode.NOT_FOUND.getCode())))
                .verify();

        verifyNoInteractions(client, cancelOperationRepository);
    }

    @Test
    void cancelApproval_rejectsIdempotencyKeyBoundToAnotherProcess() {
        // 归属校验查的是请求的流程（本人是发起人），但幂等键命中的记录属于他人的流程：
        // 必须拒绝，不能按记录内的流程继续重放。
        ApprovalProcess ownProcess = ApprovalProcess.builder()
                .processInstanceId("inst-mine")
                .platform("FEISHU")
                .platformInstanceId("remote-mine")
                .initiatorId("100")
                .status(ApprovalStatus.PENDING)
                .build();
        ApprovalCancelOperation foreignOperation = ApprovalCancelOperation.builder()
                .id(77L)
                .tenantCode(TENANT)
                .processInstanceId("inst-others")
                .idempotencyKey("shared-key")
                .status(ApprovalCancelStatus.REMOTE_CANCELLED)
                .build();
        when(repository.findByProcessInstanceId("inst-mine")).thenReturn(Mono.just(ownProcess));
        when(cancelOperationRepository.findByTenantAndKey("shared-key")).thenReturn(Mono.just(foreignOperation));

        StepVerifier.create(service.cancelApproval("inst-mine", "shared-key", "100")
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                e -> assertThat(e.getCode()).isEqualTo(ResultCode.NOT_FOUND.getCode())))
                .verify();

        // 不得推进他人流程的本地状态，也不得调用远端。
        verify(cancelOperationRepository, never()).completeCancel(anyString(), anyLong());
        verifyNoInteractions(client);
    }

    @Test
    void approveProcess_rejectsWhenApproverListIsMalformed() {
        ApprovalProcess process = ApprovalProcess.builder()
                .processInstanceId("inst-bad-json")
                .platform("FEISHU")
                .platformInstanceId("remote-bad")
                .currentApproverIds("not-a-json-array")
                .status(ApprovalStatus.PENDING)
                .build();
        when(repository.findByProcessInstanceId("inst-bad-json")).thenReturn(Mono.just(process));

        StepVerifier.create(service.approveProcess("inst-bad-json", "100", ApprovalAction.APPROVE, null))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                e -> assertThat(e.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                .verify();

        verifyNoInteractions(client);
    }
}
