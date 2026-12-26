package com.apex.scaffold.workflow.infrastructure.query;

import com.apex.scaffold.workflow.domain.query.PageSlice;
import com.apex.scaffold.workflow.domain.query.WorkflowDefinitionView;
import com.apex.scaffold.workflow.domain.query.WorkflowInstanceView;
import com.apex.scaffold.workflow.domain.query.WorkflowQueryPort;
import com.apex.scaffold.workflow.domain.query.WorkflowTaskView;
import com.apex.scaffold.workflow.infrastructure.persistence.mapper.ProcessInstanceMapper;
import com.apex.scaffold.workflow.infrastructure.persistence.mapper.TaskMapper;
import com.apex.scaffold.workflow.infrastructure.persistence.mapper.WorkflowDefinitionMapper;
import com.apex.scaffold.workflow.infrastructure.persistence.po.ProcessInstancePO;
import com.apex.scaffold.workflow.infrastructure.persistence.po.TaskPO;
import com.apex.scaffold.workflow.infrastructure.persistence.po.WorkflowDefinitionPO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * 工作流只读查询端口的 MyBatis-Plus 适配器。
 *
 * <p>将持久化 Mapper 查询结果转换为领域只读视图，查询条件显式限定可信租户，
 * 避免跨租户读取。本适配器为同步实现，由应用层在 JDBC 调度器内调用。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Repository
@RequiredArgsConstructor
public class WorkflowQueryAdapter implements WorkflowQueryPort {

    /** 流程实例 Mapper。 */
    private final ProcessInstanceMapper processInstanceMapper;

    /** 任务 Mapper。 */
    private final TaskMapper taskMapper;

    /** 工作流定义 Mapper。 */
    private final WorkflowDefinitionMapper workflowDefinitionMapper;

    /** {@inheritDoc} */
    @Override
    public PageSlice<WorkflowInstanceView> pageInstances(
            String tenantId, String status, Long initiatorId, int pageNum, int pageSize) {
        Page<ProcessInstancePO> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ProcessInstancePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProcessInstancePO::getTenantId, tenantId);
        if (status != null && !status.isEmpty()) {
            wrapper.eq(ProcessInstancePO::getStatus, status);
        }
        if (initiatorId != null) {
            wrapper.eq(ProcessInstancePO::getInitiatorId, initiatorId);
        }
        wrapper.orderByDesc(ProcessInstancePO::getCreateTime);

        IPage<ProcessInstancePO> poPage = processInstanceMapper.selectPage(page, wrapper);
        List<WorkflowInstanceView> records = poPage.getRecords().stream()
                .map(WorkflowQueryAdapter::toInstanceView)
                .collect(Collectors.toList());
        return new PageSlice<>(records, poPage.getTotal());
    }

    /** {@inheritDoc} */
    @Override
    public WorkflowInstanceView findInstance(String tenantId, Long instanceId) {
        ProcessInstancePO po = processInstanceMapper.selectOne(new LambdaQueryWrapper<ProcessInstancePO>()
                .eq(ProcessInstancePO::getId, instanceId)
                .eq(ProcessInstancePO::getTenantId, tenantId));
        return po == null ? null : toInstanceView(po);
    }

    /** {@inheritDoc} */
    @Override
    public List<WorkflowTaskView> listInstanceTasks(String tenantId, Long instanceId) {
        List<TaskPO> taskList = taskMapper.selectList(new LambdaQueryWrapper<TaskPO>()
                .eq(TaskPO::getProcessInstanceId, instanceId)
                .eq(TaskPO::getTenantId, tenantId)
                .orderByDesc(TaskPO::getCreateTime));
        return taskList.stream().map(WorkflowQueryAdapter::toTaskView).collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    public PageSlice<WorkflowTaskView> pagePendingTasks(String tenantId, Long assigneeId, int pageNum, int pageSize) {
        Page<TaskPO> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<TaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TaskPO::getAssigneeId, assigneeId)
                .eq(TaskPO::getStatus, "PENDING")
                .eq(TaskPO::getTenantId, tenantId)
                .orderByDesc(TaskPO::getCreateTime);
        IPage<TaskPO> poPage = taskMapper.selectPage(page, wrapper);
        List<WorkflowTaskView> records = poPage.getRecords().stream()
                .map(WorkflowQueryAdapter::toTaskView)
                .collect(Collectors.toList());
        return new PageSlice<>(records, poPage.getTotal());
    }

    /** {@inheritDoc} */
    @Override
    public WorkflowTaskView findTask(String tenantId, Long taskId) {
        TaskPO po = taskMapper.selectOne(
                new LambdaQueryWrapper<TaskPO>().eq(TaskPO::getId, taskId).eq(TaskPO::getTenantId, tenantId));
        return po == null ? null : toTaskView(po);
    }

    /** {@inheritDoc} */
    @Override
    public WorkflowDefinitionView findDefinitionById(String tenantId, Long definitionId) {
        WorkflowDefinitionPO po = workflowDefinitionMapper.selectOne(new LambdaQueryWrapper<WorkflowDefinitionPO>()
                .eq(WorkflowDefinitionPO::getId, definitionId)
                .eq(WorkflowDefinitionPO::getTenantId, tenantId));
        return po == null ? null : toDefinitionView(po);
    }

    /** {@inheritDoc} */
    @Override
    public WorkflowDefinitionView findLatestDefinitionByCode(String tenantId, String workflowCode) {
        WorkflowDefinitionPO po = workflowDefinitionMapper.selectOne(new LambdaQueryWrapper<WorkflowDefinitionPO>()
                .eq(WorkflowDefinitionPO::getWorkflowCode, workflowCode)
                .eq(WorkflowDefinitionPO::getTenantId, tenantId)
                .orderByDesc(WorkflowDefinitionPO::getVersion)
                .last("LIMIT 1"));
        return po == null ? null : toDefinitionView(po);
    }

    /** {@inheritDoc} */
    @Override
    public PageSlice<WorkflowDefinitionView> pageDefinitions(
            String tenantId, String workflowCode, String status, int pageNum, int pageSize) {
        Page<WorkflowDefinitionPO> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WorkflowDefinitionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WorkflowDefinitionPO::getTenantId, tenantId)
                .eq(
                        workflowCode != null && !workflowCode.isBlank(),
                        WorkflowDefinitionPO::getWorkflowCode,
                        workflowCode)
                .eq(status != null, WorkflowDefinitionPO::getStatus, status)
                .orderByDesc(WorkflowDefinitionPO::getUpdateTime);

        IPage<WorkflowDefinitionPO> poPage = workflowDefinitionMapper.selectPage(page, wrapper);
        List<WorkflowDefinitionView> records = poPage.getRecords().stream()
                .map(WorkflowQueryAdapter::toDefinitionView)
                .collect(Collectors.toList());
        return new PageSlice<>(records, poPage.getTotal());
    }

    /** {@inheritDoc} */
    @Override
    public List<WorkflowDefinitionView> listDefinitionVersions(String tenantId, String workflowCode) {
        List<WorkflowDefinitionPO> versions =
                workflowDefinitionMapper.selectList(new LambdaQueryWrapper<WorkflowDefinitionPO>()
                        .eq(WorkflowDefinitionPO::getWorkflowCode, workflowCode)
                        .eq(WorkflowDefinitionPO::getTenantId, tenantId)
                        .orderByDesc(WorkflowDefinitionPO::getVersion));
        return versions.stream().map(WorkflowQueryAdapter::toDefinitionView).collect(Collectors.toList());
    }

    /**
     * 将流程实例持久化对象转换为领域只读视图。
     *
     * @param po 流程实例持久化对象
     * @return 流程实例视图
     */
    private static WorkflowInstanceView toInstanceView(ProcessInstancePO po) {
        return new WorkflowInstanceView(
                po.getId(),
                po.getWorkflowDefinitionId(),
                po.getRemark(),
                po.getStatus(),
                po.getSuspended(),
                po.getInitiatorId(),
                po.getBusinessKey(),
                po.getCurrentNodeCode(),
                po.getStartTime(),
                po.getEndTime(),
                po.getCreateTime(),
                po.getFormData());
    }

    /**
     * 将任务持久化对象转换为领域只读视图。
     *
     * @param po 任务持久化对象
     * @return 任务视图
     */
    private static WorkflowTaskView toTaskView(TaskPO po) {
        return new WorkflowTaskView(
                po.getId(),
                po.getProcessInstanceId(),
                po.getNodeCode(),
                po.getTaskName(),
                po.getStatus(),
                po.getAssigneeId(),
                po.getRemark(),
                po.getCreateTime(),
                po.getCompleteTime());
    }

    /**
     * 将工作流定义持久化对象转换为领域只读视图。
     *
     * @param po 工作流定义持久化对象
     * @return 流程定义视图
     */
    private static WorkflowDefinitionView toDefinitionView(WorkflowDefinitionPO po) {
        return new WorkflowDefinitionView(
                po.getId(),
                po.getWorkflowCode(),
                po.getWorkflowName(),
                po.getDescription(),
                po.getFormCode(),
                po.getVersion(),
                po.getEnabled(),
                po.getStatus(),
                po.getPublishedAt(),
                po.getPublishedBy(),
                po.getNodeDefinition());
    }
}
