package com.apex.scaffold.workflow.infrastructure.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.apex.scaffold.workflow.domain.query.PageSlice;
import com.apex.scaffold.workflow.domain.query.WorkflowDefinitionView;
import com.apex.scaffold.workflow.domain.query.WorkflowInstanceView;
import com.apex.scaffold.workflow.domain.query.WorkflowTaskView;
import com.apex.scaffold.workflow.infrastructure.persistence.mapper.ProcessInstanceMapper;
import com.apex.scaffold.workflow.infrastructure.persistence.mapper.TaskMapper;
import com.apex.scaffold.workflow.infrastructure.persistence.mapper.WorkflowDefinitionMapper;
import com.apex.scaffold.workflow.infrastructure.persistence.po.ProcessInstancePO;
import com.apex.scaffold.workflow.infrastructure.persistence.po.TaskPO;
import com.apex.scaffold.workflow.infrastructure.persistence.po.WorkflowDefinitionPO;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 工作流只读查询适配器的租户过滤与视图转换测试。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WorkflowQueryAdapter 单元测试")
class WorkflowQueryAdapterTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private ProcessInstanceMapper processInstanceMapper;

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private WorkflowDefinitionMapper workflowDefinitionMapper;

    @InjectMocks
    private WorkflowQueryAdapter adapter;

    @BeforeEach
    void setUp() {
        for (Class<?> type : List.of(ProcessInstancePO.class, TaskPO.class, WorkflowDefinitionPO.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), type);
        }
    }

    @Test
    @DisplayName("pageInstances - 查询条件限定租户/状态/发起人并转换视图")
    void pageInstancesFiltersTenantAndMapsView() {
        ProcessInstancePO po = new ProcessInstancePO();
        po.setId(1L);
        po.setWorkflowDefinitionId(100L);
        po.setRemark("请假");
        po.setStatus("RUNNING");
        po.setSuspended(false);
        po.setInitiatorId(10L);
        po.setBusinessKey("LEAVE-1");
        po.setCurrentNodeCode("node_2");
        po.setCreateTime(LocalDateTime.of(2026, 12, 24, 10, 0));
        Page<ProcessInstancePO> page = new Page<>(1, 10);
        page.setRecords(List.of(po));
        page.setTotal(1);
        when(processInstanceMapper.selectPage(any(), any(LambdaQueryWrapper.class)))
                .thenAnswer(call -> {
                    LambdaQueryWrapper<?> wrapper = call.getArgument(1);
                    assertThat(wrapper.getSqlSegment()).contains("tenant_id", "status", "initiator_id");
                    assertThat(wrapper.getParamNameValuePairs()).containsValue(TENANT);
                    return page;
                });

        PageSlice<WorkflowInstanceView> slice = adapter.pageInstances(TENANT, "RUNNING", 10L, 1, 10);

        assertThat(slice.total()).isEqualTo(1);
        WorkflowInstanceView view = slice.records().get(0);
        assertThat(view.id()).isEqualTo(1L);
        assertThat(view.workflowDefinitionId()).isEqualTo(100L);
        assertThat(view.remark()).isEqualTo("请假");
        assertThat(view.currentNodeCode()).isEqualTo("node_2");
        assertThat(view.createTime()).isEqualTo(LocalDateTime.of(2026, 12, 24, 10, 0));
    }

    @Test
    @DisplayName("listInstanceTasks - 查询条件限定租户与实例并转换视图")
    void listInstanceTasksFiltersTenant() {
        TaskPO po = new TaskPO();
        po.setId(2L);
        po.setProcessInstanceId(1L);
        po.setNodeCode("node_2");
        po.setTaskName("主管审批");
        po.setStatus("PENDING");
        po.setAssigneeId(20L);
        po.setRemark("同意");
        po.setCreateTime(LocalDateTime.of(2026, 12, 24, 11, 0));
        when(taskMapper.selectList(any(LambdaQueryWrapper.class))).thenAnswer(call -> {
            LambdaQueryWrapper<?> wrapper = call.getArgument(0);
            assertThat(wrapper.getSqlSegment()).contains("tenant_id", "process_instance_id");
            assertThat(wrapper.getParamNameValuePairs()).containsValue(TENANT);
            return List.of(po);
        });

        List<WorkflowTaskView> tasks = adapter.listInstanceTasks(TENANT, 1L);

        assertThat(tasks).hasSize(1);
        assertThat(tasks.get(0).taskName()).isEqualTo("主管审批");
        assertThat(tasks.get(0).nodeCode()).isEqualTo("node_2");
    }

    @Test
    @DisplayName("pagePendingTasks - 只查询当前租户的 PENDING 任务")
    void pagePendingTasksFiltersTenantAndPendingStatus() {
        Page<TaskPO> page = new Page<>(1, 10);
        page.setRecords(List.of());
        when(taskMapper.selectPage(any(), any(LambdaQueryWrapper.class))).thenAnswer(call -> {
            LambdaQueryWrapper<?> wrapper = call.getArgument(1);
            assertThat(wrapper.getSqlSegment()).contains("tenant_id", "status", "assignee_id");
            assertThat(wrapper.getParamNameValuePairs()).containsValue(TENANT).containsValue("PENDING");
            return page;
        });

        PageSlice<WorkflowTaskView> slice = adapter.pagePendingTasks(TENANT, 20L, 1, 10);

        assertThat(slice.records()).isEmpty();
        assertThat(slice.total()).isZero();
    }

    @Test
    @DisplayName("findLatestDefinitionByCode - 查询条件限定租户与流程编码")
    void findLatestDefinitionFiltersTenant() {
        WorkflowDefinitionPO po = new WorkflowDefinitionPO();
        po.setId(100L);
        po.setWorkflowCode("leave_approval");
        po.setWorkflowName("请假审批");
        po.setVersion(2);
        po.setEnabled(1);
        po.setStatus("PUBLISHED");
        po.setNodeDefinition("{\"nodes\":[],\"edges\":[]}");
        when(workflowDefinitionMapper.selectOne(any(LambdaQueryWrapper.class))).thenAnswer(call -> {
            LambdaQueryWrapper<?> wrapper = call.getArgument(0);
            assertThat(wrapper.getSqlSegment()).contains("tenant_id", "workflow_code");
            assertThat(wrapper.getParamNameValuePairs()).containsValue(TENANT);
            return po;
        });

        WorkflowDefinitionView view = adapter.findLatestDefinitionByCode(TENANT, "leave_approval");

        assertThat(view.id()).isEqualTo(100L);
        assertThat(view.workflowCode()).isEqualTo("leave_approval");
        assertThat(view.version()).isEqualTo(2);
        assertThat(view.nodeDefinition()).contains("nodes");
    }

    @Test
    @DisplayName("findTask - 任务不存在时返回 null")
    void findTaskReturnsNullWhenAbsent() {
        when(taskMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        assertThat(adapter.findTask(TENANT, 99L)).isNull();
    }
}
