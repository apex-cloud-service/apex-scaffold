package com.apex.scaffold.workflow.domain.query;

import java.time.LocalDateTime;

/**
 * 流程任务只读视图。
 *
 * <p>承载查询服务转换为任务 DTO 所需的字段，隔离持久化对象。</p>
 *
 * @param id 任务主键
 * @param processInstanceId 所属流程实例 ID
 * @param nodeCode 节点编码
 * @param taskName 任务名称
 * @param status 任务状态
 * @param assigneeId 办理人用户 ID
 * @param remark 任务备注（用作审批意见）
 * @param createTime 创建时间
 * @param completeTime 完成时间
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public record WorkflowTaskView(
        Long id,
        Long processInstanceId,
        String nodeCode,
        String taskName,
        String status,
        Long assigneeId,
        String remark,
        LocalDateTime createTime,
        LocalDateTime completeTime) {}
