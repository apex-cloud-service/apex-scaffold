package com.apex.scaffold.workflow.domain.query;

import java.util.List;

/**
 * 工作流只读查询端口。
 *
 * <p>应用层通过该端口读取流程实例、任务与流程定义视图，不直接依赖持久化 Mapper/PO。
 * 所有方法均为同步调用，租户过滤由调用方传入可信租户标识；调度隔离由应用层负责。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public interface WorkflowQueryPort {

    /**
     * 分页查询指定租户的流程实例。
     *
     * @param tenantId 可信租户标识
     * @param status 状态过滤，可为 {@code null} 或空串
     * @param initiatorId 发起人过滤，可为 {@code null}
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @return 流程实例分页切片，按创建时间倒序
     */
    PageSlice<WorkflowInstanceView> pageInstances(
            String tenantId, String status, Long initiatorId, int pageNum, int pageSize);

    /**
     * 按主键查询指定租户的流程实例。
     *
     * @param tenantId 可信租户标识
     * @param instanceId 流程实例 ID
     * @return 流程实例视图；不存在时返回 {@code null}
     */
    WorkflowInstanceView findInstance(String tenantId, Long instanceId);

    /**
     * 查询指定流程实例下的任务列表。
     *
     * @param tenantId 可信租户标识
     * @param instanceId 流程实例 ID
     * @return 任务视图列表，按创建时间倒序
     */
    List<WorkflowTaskView> listInstanceTasks(String tenantId, Long instanceId);

    /**
     * 分页查询指定办理人的待办任务。
     *
     * @param tenantId 可信租户标识
     * @param assigneeId 办理人用户 ID
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @return 待办任务分页切片，按创建时间倒序
     */
    PageSlice<WorkflowTaskView> pagePendingTasks(String tenantId, Long assigneeId, int pageNum, int pageSize);

    /**
     * 按主键查询指定租户的任务。
     *
     * @param tenantId 可信租户标识
     * @param taskId 任务 ID
     * @return 任务视图；不存在时返回 {@code null}
     */
    WorkflowTaskView findTask(String tenantId, Long taskId);

    /**
     * 按主键查询指定租户的流程定义。
     *
     * @param tenantId 可信租户标识
     * @param definitionId 流程定义 ID
     * @return 流程定义视图；不存在时返回 {@code null}
     */
    WorkflowDefinitionView findDefinitionById(String tenantId, Long definitionId);

    /**
     * 按流程编码查询指定租户的最新版本流程定义。
     *
     * @param tenantId 可信租户标识
     * @param workflowCode 流程编码
     * @return 流程定义视图；不存在时返回 {@code null}
     */
    WorkflowDefinitionView findLatestDefinitionByCode(String tenantId, String workflowCode);

    /**
     * 分页查询指定租户的流程定义。
     *
     * @param tenantId 可信租户标识
     * @param workflowCode 流程编码过滤，可为 {@code null}
     * @param status 生命周期状态过滤，可为 {@code null}
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @return 流程定义分页切片，按更新时间倒序
     */
    PageSlice<WorkflowDefinitionView> pageDefinitions(
            String tenantId, String workflowCode, String status, int pageNum, int pageSize);

    /**
     * 查询指定流程编码的全部版本。
     *
     * @param tenantId 可信租户标识
     * @param workflowCode 流程编码
     * @return 流程定义视图列表，按版本号降序
     */
    List<WorkflowDefinitionView> listDefinitionVersions(String tenantId, String workflowCode);
}
