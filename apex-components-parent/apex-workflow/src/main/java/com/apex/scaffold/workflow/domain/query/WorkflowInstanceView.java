package com.apex.scaffold.workflow.domain.query;

import java.time.LocalDateTime;

/**
 * 流程实例只读视图。
 *
 * <p>承载查询服务转换为对外 DTO 所需的实例字段，隔离持久化对象。</p>
 *
 * @param id 流程实例主键
 * @param workflowDefinitionId 所属流程定义 ID
 * @param remark 实例备注（用作展示标题）
 * @param status 实例状态
 * @param suspended 是否挂起
 * @param initiatorId 发起人用户 ID
 * @param businessKey 业务主键
 * @param currentNodeCode 当前节点编码
 * @param startTime 开始时间
 * @param endTime 结束时间
 * @param createTime 创建时间
 * @param formData 表单数据 JSON（流程运行期业务变量）
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public record WorkflowInstanceView(
        Long id,
        Long workflowDefinitionId,
        String remark,
        String status,
        Boolean suspended,
        Long initiatorId,
        String businessKey,
        String currentNodeCode,
        LocalDateTime startTime,
        LocalDateTime endTime,
        LocalDateTime createTime,
        String formData) {}
