package com.apex.scaffold.workflow.domain.query;

import java.time.LocalDateTime;

/**
 * 流程定义只读视图。
 *
 * <p>承载定义管理列表与设计器加载所需的字段，隔离持久化对象；
 * DAG JSON 解析仍由应用层完成。</p>
 *
 * @param id 流程定义主键
 * @param workflowCode 流程编码
 * @param workflowName 流程名称
 * @param description 流程描述
 * @param formCode 关联表单编码
 * @param version 版本号
 * @param enabled 启用标志（1 启用，0 停用）
 * @param status 生命周期状态文本
 * @param publishedAt 发布时刻
 * @param publishedBy 发布人用户 ID
 * @param nodeDefinition 节点定义 DAG JSON
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public record WorkflowDefinitionView(
        Long id,
        String workflowCode,
        String workflowName,
        String description,
        String formCode,
        Integer version,
        Integer enabled,
        String status,
        LocalDateTime publishedAt,
        Long publishedBy,
        String nodeDefinition) {}
