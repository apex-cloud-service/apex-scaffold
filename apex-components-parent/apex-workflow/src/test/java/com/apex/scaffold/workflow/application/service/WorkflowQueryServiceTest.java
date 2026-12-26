package com.apex.scaffold.workflow.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.workflow.application.dto.WorkflowDefinitionDTO;
import com.apex.scaffold.workflow.application.query.WorkflowQueryService;
import com.apex.scaffold.workflow.domain.query.PageSlice;
import com.apex.scaffold.workflow.domain.query.WorkflowDefinitionView;
import com.apex.scaffold.workflow.domain.query.WorkflowInstanceView;
import com.apex.scaffold.workflow.domain.query.WorkflowQueryPort;
import com.apex.scaffold.workflow.domain.query.WorkflowTaskView;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * 工作流查询服务的租户与 DTO 契约测试。
 *
 * @author Apex Team
 * @version 1.1.0
 * @since 1.3.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WorkflowQueryService 单元测试")
class WorkflowQueryServiceTest {

    /** 测试租户。 */
    private static final String TENANT = "tenant-a";

    @Mock
    private WorkflowQueryPort queryPort;

    private WorkflowQueryService queryService;

    private WorkflowInstanceView testInstance;
    private WorkflowTaskView testTask;
    private WorkflowDefinitionView testDefinition;

    @BeforeEach
    void setUp() {
        queryService = new WorkflowQueryService(queryPort, new ObjectMapper());
        testInstance = new WorkflowInstanceView(
                1L,
                100L,
                "张三的请假申请",
                "RUNNING",
                false,
                10L,
                "LEAVE-2026-001",
                "node_2",
                LocalDateTime.now().minusHours(2),
                null,
                LocalDateTime.now().minusHours(2),
                null);
        testTask = new WorkflowTaskView(
                1L,
                1L,
                "node_2",
                "部门主管审批",
                "PENDING",
                20L,
                null,
                LocalDateTime.now().minusHours(1),
                null);
        testDefinition = new WorkflowDefinitionView(
                100L, "leave_approval", "请假审批流程", null, null, 1, 1, "DRAFT", null, null, "{\"nodes\":[],\"edges\":[]}");
    }

    static Stream<String> queries() {
        return Stream.of(
                "instances", "instancesFiltered", "instance", "tasks", "task", "definitionId", "definitionCode");
    }

    private Mono<?> query(String name) {
        return switch (name) {
            case "instances" -> queryService.listInstances(null, 1, 10);
            case "instancesFiltered" -> queryService.listInstances(1, 10, "RUNNING", 10L);
            case "instance" -> queryService.getInstanceDetail(1L);
            case "tasks" -> queryService.listMyTasks(20L, 1, 10);
            case "task" -> queryService.getTaskById(1L);
            case "definitionId" -> queryService.getDefinitionDetail(100L);
            case "definitionCode" -> queryService.getDefinitionDetail("leave_approval");
            default -> throw new IllegalArgumentException(name);
        };
    }

    @ParameterizedTest
    @MethodSource("queries")
    void rejectsMissingTenantWithoutPortAccess(String name) {
        String previous = TenantContext.setTenantId("thread-local-must-not-authorize");
        try {
            StepVerifier.create(query(name)).expectErrorMessage("当前请求未包含有效租户").verify();
            verifyNoInteractions(queryPort);
        } finally {
            TenantContext.restoreTenantId(previous);
        }
    }

    @ParameterizedTest
    @MethodSource("queries")
    void rejectsBlankTenantWithoutPortAccess(String name) {
        StepVerifier.create(query(name).contextWrite(context -> context.put(TenantContext.REACTOR_CONTEXT_KEY, " ")))
                .expectErrorMessage("当前请求未包含有效租户")
                .verify();
        verifyNoInteractions(queryPort);
    }

    @Test
    void testListInstances_Success() {
        when(queryPort.pageInstances(TENANT, "RUNNING", 10L, 1, 10))
                .thenReturn(new PageSlice<>(List.of(testInstance), 1));
        when(queryPort.findDefinitionById(TENANT, 100L)).thenReturn(testDefinition);
        StepVerifier.create(queryService
                        .listInstances(1, 10, "RUNNING", 10L)
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(result -> {
                    assertThat(result.getTotal()).isEqualTo(1);
                    assertThat(result.getRecords()).hasSize(1);
                    var dto = result.getRecords().get(0);
                    assertThat(dto.getProcessCode()).isEqualTo("leave_approval");
                    assertThat(dto.getTitle()).isEqualTo("张三的请假申请");
                    assertThat(dto.getCurrentNodeId()).isEqualTo("node_2");
                })
                .verifyComplete();
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {true, false})
    void testListInstances_Suspended(boolean persisted) {
        WorkflowInstanceView instance = new WorkflowInstanceView(
                1L,
                100L,
                null,
                persisted ? "RUNNING" : "SUSPENDED",
                persisted,
                10L,
                "LEAVE-2026-001",
                "node_2",
                LocalDateTime.now().minusHours(2),
                null,
                LocalDateTime.now().minusHours(2),
                null);
        when(queryPort.pageInstances(TENANT, null, null, 1, 10)).thenReturn(new PageSlice<>(List.of(instance), 1));
        when(queryPort.findDefinitionById(TENANT, 100L)).thenReturn(null);
        StepVerifier.create(queryService.listInstances(null, 1, 10).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(result -> {
                    assertThat(result.getRecords().get(0).getSuspended()).isTrue();
                    assertThat(result.getRecords().get(0).getProcessCode()).isNull();
                })
                .verifyComplete();
    }

    @Test
    void testGetInstanceDetail_Success() {
        when(queryPort.findInstance(TENANT, 1L)).thenReturn(testInstance);
        when(queryPort.findDefinitionById(TENANT, 100L)).thenReturn(testDefinition);
        when(queryPort.listInstanceTasks(TENANT, 1L)).thenReturn(List.of(testTask));
        StepVerifier.create(queryService.getInstanceDetail(1L).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(dto -> {
                    assertThat(dto.getInstance().getId()).isEqualTo(1L);
                    assertThat(dto.getDefinition().getCode()).isEqualTo("leave_approval");
                    assertThat(dto.getTasks()).hasSize(1);
                    assertThat(dto.getTasks().get(0).getTaskName()).isEqualTo("部门主管审批");
                    assertThat(dto.getCurrentNodeId()).isEqualTo("node_2");
                })
                .verifyComplete();
    }

    @Test
    void testListMyTasks_Success() {
        when(queryPort.pagePendingTasks(TENANT, 20L, 1, 10)).thenReturn(new PageSlice<>(List.of(testTask), 1));
        StepVerifier.create(queryService.listMyTasks(20L, 1, 10).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(result -> {
                    assertThat(result.getTotal()).isEqualTo(1);
                    assertThat(result.getRecords().get(0).getAssigneeId()).isEqualTo(20L);
                })
                .verifyComplete();
    }

    @Test
    void testGetTaskById_Success() {
        when(queryPort.findTask(TENANT, 1L)).thenReturn(testTask);
        StepVerifier.create(queryService.getTaskById(1L).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(dto -> {
                    assertThat(dto.getId()).isEqualTo(1L);
                    assertThat(dto.getInstanceId()).isEqualTo(1L);
                    assertThat(dto.getNodeId()).isEqualTo("node_2");
                    assertThat(dto.getStatus()).isEqualTo("PENDING");
                })
                .verifyComplete();
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"definitionId", "definitionCode"})
    void testGetDefinitionDetail_Success(String name) {
        if ("definitionId".equals(name)) {
            when(queryPort.findDefinitionById(TENANT, 100L)).thenReturn(testDefinition);
        } else {
            when(queryPort.findLatestDefinitionByCode(TENANT, "leave_approval")).thenReturn(testDefinition);
        }
        StepVerifier.create(
                        query(name).cast(WorkflowDefinitionDTO.class).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(dto -> {
                    assertThat(dto.getId()).isEqualTo(100L);
                    assertThat(dto.getName()).isEqualTo("请假审批流程");
                    assertThat(dto.getVersion()).isEqualTo(1);
                    assertThat(dto.getEnabled()).isTrue();
                    assertThat(dto.getNodes()).isEmpty();
                    assertThat(dto.getEdges()).isEmpty();
                })
                .verifyComplete();
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"instance", "task", "definitionId", "definitionCode"})
    void returnsEmptyWhenNotFound(String name) {
        StepVerifier.create(query(name).contextWrite(TenantContext.withTenant(TENANT)))
                .verifyComplete();
    }

    @Test
    void testListDefinitions_PassesStatusAndUsesPort() {
        WorkflowDefinitionView published = new WorkflowDefinitionView(
                100L,
                "leave_approval",
                "请假审批流程",
                null,
                null,
                1,
                1,
                "PUBLISHED",
                null,
                null,
                "{\"nodes\":[],\"edges\":[]}");
        when(queryPort.pageDefinitions(eq(TENANT), eq("leave"), eq("PUBLISHED"), eq(1), eq(10)))
                .thenReturn(new PageSlice<>(List.of(published), 1));
        StepVerifier.create(queryService
                        .listDefinitions("leave", "published", 1, 10)
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(result -> {
                    assertThat(result.getTotal()).isEqualTo(1);
                    assertThat(result.getRecords().get(0).getStatus()).isEqualTo("PUBLISHED");
                })
                .verifyComplete();
        verify(queryPort).pageDefinitions(TENANT, "leave", "PUBLISHED", 1, 10);
    }

    @Test
    void testListDefinitionVersions_UsesPortAndTenant() {
        when(queryPort.findDefinitionById(TENANT, 100L)).thenReturn(testDefinition);
        when(queryPort.listDefinitionVersions(TENANT, "leave_approval")).thenReturn(List.of(testDefinition));
        StepVerifier.create(queryService.listDefinitionVersions(100L).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(list -> {
                    assertThat(list).hasSize(1);
                    assertThat(list.get(0).getId()).isEqualTo(100L);
                })
                .verifyComplete();
    }

    @Test
    void testInvalidStatusRejectedBeforePortAccess() {
        assertThatThrownBy(() -> queryService
                        .listDefinitions(null, "unknown", 1, 10)
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .hasMessageContaining("不支持的生命周期状态");
        verifyNoInteractions(queryPort);
    }
}
