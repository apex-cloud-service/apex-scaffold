package com.apex.scaffold.workflow.application.query;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.workflow.application.dto.WorkflowDefinitionDTO;
import com.apex.scaffold.workflow.application.dto.WorkflowInstanceDTO;
import com.apex.scaffold.workflow.application.dto.WorkflowInstanceDetailDTO;
import com.apex.scaffold.workflow.application.dto.WorkflowTaskDTO;
import com.apex.scaffold.workflow.domain.model.WorkflowDefinitionStatus;
import com.apex.scaffold.workflow.domain.query.PageSlice;
import com.apex.scaffold.workflow.domain.query.WorkflowDefinitionView;
import com.apex.scaffold.workflow.domain.query.WorkflowInstanceView;
import com.apex.scaffold.workflow.domain.query.WorkflowQueryPort;
import com.apex.scaffold.workflow.domain.query.WorkflowTaskView;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 工作流查询服务。
 *
 * <p>提供流程实例查询、任务查询、详情查询等功能。</p>
 *
 * <p>该服务基于响应式编程模型，所有查询方法均返回 {@link Mono}，
 * 内部对 MyBatis-Plus 的阻塞式 Mapper 调用统一通过
 * {@link BlockingIoSchedulers#jdbc()} 调度器承载，避免阻塞 Netty 事件循环线程。
 *
 * <h2>职责范围</h2>
 * <ul>
 *   <li>流程实例分页查询与状态过滤</li>
 *   <li>流程实例详情聚合查询（定义 + 任务 + 当前节点）</li>
 *   <li>用户待办任务分页查询</li>
 *   <li>流程定义详情查询（用于设计器加载）</li>
 *   <li>数据库持久化对象向应用 DTO 的转换</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowQueryService {

    /** 工作流只读查询端口，隔离持久化 Mapper 与 PO */
    private final WorkflowQueryPort workflowQueryPort;

    /** Jackson JSON 解析器，用于解析流程定义的 DAG JSON 结构 */
    private final ObjectMapper objectMapper;

    /**
     * 分页查询流程实例列表。
     *
     * <p>按状态过滤流程实例，按创建时间倒序排列。该方法仅为便捷重载，
     * 内部委托给携带发起人过滤参数的完整版本。
     *
     * @param status 状态过滤（可选）
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    public Mono<PageResponse<WorkflowInstanceDTO>> listInstances(String status, int pageNum, int pageSize) {
        return listInstances(pageNum, pageSize, status, null);
    }

    /**
     * 分页查询流程实例列表（完整版本）。
     *
     * <p>支持按状态与发起人双重过滤，查询结果按创建时间倒序排列。
     * 每条实例记录会额外查询其所属工作流定义以补充流程编码信息。
     *
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @param status 状态过滤（可选）
     * @param initiatorId 发起人过滤（可选）
     * @return 分页结果
     */
    public Mono<PageResponse<WorkflowInstanceDTO>> listInstances(
            int pageNum, int pageSize, String status, Long initiatorId) {
        return queryForTenant(tenantId -> {
                    log.info(
                            "开始查询工作流实例列表: pageNum={}, pageSize={}, status={}, initiatorId={}",
                            pageNum,
                            pageSize,
                            status,
                            initiatorId);

                    PageSlice<WorkflowInstanceView> page =
                            workflowQueryPort.pageInstances(tenantId, status, initiatorId, pageNum, pageSize);
                    log.info("查询到 {} 条记录，总数: {}", page.records().size(), page.total());

                    // 转换为 DTO，需要查询工作流定义获取 processCode
                    List<WorkflowInstanceDTO> dtoList = page.records().stream()
                            .map(view -> {
                                WorkflowDefinitionView definition =
                                        workflowQueryPort.findDefinitionById(tenantId, view.workflowDefinitionId());
                                return convertToInstanceDTO(view, definition);
                            })
                            .collect(Collectors.toList());

                    log.info("转换完成，返回 {} 条 DTO", dtoList.size());
                    return PageResponse.of(dtoList, page.total(), pageNum, pageSize);
                })
                .doOnError(error -> log.error("查询工作流实例列表失败", error));
    }

    /**
     * 获取流程实例详情（包含定义和任务）。
     *
     * <p>聚合流程实例基本信息、流程定义、任务列表与当前节点，
     * 用于详情页完整渲染。若实例不存在则返回 null。
     *
     * @param instanceId 流程实例 ID
     * @return 流程详情 DTO
     */
    public Mono<WorkflowInstanceDetailDTO> getInstanceDetail(Long instanceId) {
        return queryForTenant(tenantId -> {
            WorkflowInstanceDetailDTO detail = new WorkflowInstanceDetailDTO();

            WorkflowInstanceView processInstance = workflowQueryPort.findInstance(tenantId, instanceId);
            if (processInstance == null) {
                return null;
            }

            WorkflowDefinitionView workflowDefinition =
                    workflowQueryPort.findDefinitionById(tenantId, processInstance.workflowDefinitionId());
            detail.setInstance(convertToInstanceDTO(processInstance, workflowDefinition));
            detail.setCurrentNodeId(processInstance.currentNodeCode());

            if (workflowDefinition != null) {
                detail.setDefinition(convertToDefinitionDTO(workflowDefinition));
            }
            detail.setFormCode(workflowDefinition != null ? workflowDefinition.formCode() : null);
            detail.setFormData(processInstance.formData());

            List<WorkflowTaskDTO> tasks = workflowQueryPort.listInstanceTasks(tenantId, instanceId).stream()
                    .map(view -> {
                        WorkflowTaskDTO dto = convertToTaskDTO(view);
                        enrichTaskForm(dto, workflowDefinition, processInstance);
                        return dto;
                    })
                    .collect(Collectors.toList());
            detail.setTasks(tasks);

            return detail;
        });
    }

    /**
     * 查询用户待办任务。
     *
     * <p>按办理人 ID 查询状态为 PENDING 的待办任务，按创建时间倒序分页返回。
     *
     * @param assigneeId 办理人 ID
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    public Mono<PageResponse<WorkflowTaskDTO>> listMyTasks(Long assigneeId, int pageNum, int pageSize) {
        return queryForTenant(tenantId -> {
            PageSlice<WorkflowTaskView> page =
                    workflowQueryPort.pagePendingTasks(tenantId, assigneeId, pageNum, pageSize);

            List<WorkflowTaskDTO> dtoList = page.records().stream()
                    .map(view -> {
                        WorkflowTaskDTO dto = convertToTaskDTO(view);
                        WorkflowInstanceView instance =
                                workflowQueryPort.findInstance(tenantId, view.processInstanceId());
                        WorkflowDefinitionView definition = instance == null
                                ? null
                                : workflowQueryPort.findDefinitionById(tenantId, instance.workflowDefinitionId());
                        enrichTaskForm(dto, definition, instance);
                        return dto;
                    })
                    .collect(Collectors.toList());

            return PageResponse.of(dtoList, page.total(), pageNum, pageSize);
        });
    }

    /**
     * 按任务 ID 查询任务详情。
     *
     * <p>用于在工作流事件发布等场景补充任务信息（所属流程实例、节点编码等）。
     * 主键不存在时返回空 {@link Mono}。
     *
     * @param taskId 任务 ID
     * @return 任务 DTO；任务不存在时返回 {@link Mono#empty()}
     */
    public Mono<WorkflowTaskDTO> getTaskById(Long taskId) {
        return queryForTenant(tenantId -> {
            WorkflowTaskView view = workflowQueryPort.findTask(tenantId, taskId);
            if (view == null) {
                return null;
            }
            WorkflowTaskDTO dto = convertToTaskDTO(view);
            WorkflowInstanceView instance = workflowQueryPort.findInstance(tenantId, view.processInstanceId());
            WorkflowDefinitionView definition = instance == null
                    ? null
                    : workflowQueryPort.findDefinitionById(tenantId, instance.workflowDefinitionId());
            enrichTaskForm(dto, definition, instance);
            return dto;
        });
    }

    /**
     * 为任务 DTO 补充关联表单编码与流程实例表单数据。
     *
     * @param dto 任务 DTO
     * @param definition 所属流程定义视图（可空）
     * @param instance 所属流程实例视图（可空）
     */
    private void enrichTaskForm(WorkflowTaskDTO dto, WorkflowDefinitionView definition, WorkflowInstanceView instance) {
        dto.setFormCode(resolveTaskFormCode(definition, dto.getNodeId()));
        dto.setFormData(instance != null ? instance.formData() : null);
    }

    /**
     * 解析任务关联表单编码：优先取任务所在节点的 {@code formCode}，未配置时回退流程定义级表单。
     *
     * @param definition 所属流程定义视图（可空）
     * @param nodeId 任务节点编码（可空）
     * @return 关联表单编码，未配置返回 {@code null}
     */
    private String resolveTaskFormCode(WorkflowDefinitionView definition, String nodeId) {
        if (definition == null) {
            return null;
        }
        if (nodeId != null
                && !nodeId.isBlank()
                && definition.nodeDefinition() != null
                && !definition.nodeDefinition().isBlank()) {
            try {
                Map<String, Object> dag = objectMapper.readValue(
                        definition.nodeDefinition(), new TypeReference<Map<String, Object>>() {});
                Object nodesObj = dag.get("nodes");
                if (nodesObj instanceof List<?> nodes) {
                    for (Object item : nodes) {
                        if (item instanceof Map<?, ?> node && nodeId.equals(node.get("nodeId"))) {
                            Object nodeFormCode = node.get("formCode");
                            if (nodeFormCode instanceof String text && !text.isBlank()) {
                                return text.trim();
                            }
                            break;
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("解析流程定义 DAG 节点表单失败，回退流程级表单，nodeId={}", nodeId, ex);
            }
        }
        return definition.formCode();
    }

    /**
     * 获取流程定义详情（用于设计器加载）。
     *
     * <p>根据流程编码查询唯一的流程定义，并解析其 DAG JSON 结构。
     *
     * @param workflowCode 流程编码
     * @return 流程定义 DTO
     */
    public Mono<WorkflowDefinitionDTO> getDefinitionDetail(String workflowCode) {
        return queryForTenant(tenantId -> {
            WorkflowDefinitionView workflowDefinition =
                    workflowQueryPort.findLatestDefinitionByCode(tenantId, workflowCode);
            if (workflowDefinition == null) {
                return null;
            }
            return convertToDefinitionDTO(workflowDefinition);
        });
    }

    /**
     * 获取流程定义详情（根据定义 ID）。
     *
     * <p>根据流程定义主键 ID 查询流程定义，并解析其 DAG JSON 结构。
     *
     * @param definitionId 流程定义 ID
     * @return 流程定义 DTO
     */
    public Mono<WorkflowDefinitionDTO> getDefinitionDetail(Long definitionId) {
        return queryForTenant(tenantId -> {
            WorkflowDefinitionView workflowDefinition = workflowQueryPort.findDefinitionById(tenantId, definitionId);
            if (workflowDefinition == null) {
                return null;
            }
            return convertToDefinitionDTO(workflowDefinition);
        });
    }

    /**
     * 分页查询流程定义（用于定义管理列表）。
     *
     * <p>按流程编码与生命周期状态过滤，最近更新的记录排在前面。
     * 列表项同样解析 DAG JSON，便于设计器直接渲染缩略图。</p>
     *
     * @param workflowCode 流程编码过滤条件，为空表示不过滤
     * @param status       生命周期状态过滤条件，为空表示不过滤
     * @param pageNum      页码
     * @param pageSize     每页大小
     * @return 分页结果
     */
    public Mono<PageResponse<WorkflowDefinitionDTO>> listDefinitions(
            String workflowCode, String status, int pageNum, int pageSize) {
        WorkflowDefinitionStatus parsedStatus = parseStatus(status);
        return queryForTenant(tenantId -> {
            PageSlice<WorkflowDefinitionView> page = workflowQueryPort.pageDefinitions(
                    tenantId, workflowCode, parsedStatus == null ? null : parsedStatus.name(), pageNum, pageSize);
            List<WorkflowDefinitionDTO> dtoList =
                    page.records().stream().map(this::convertToDefinitionDTO).collect(Collectors.toList());
            return PageResponse.of(dtoList, page.total(), pageNum, pageSize);
        });
    }

    /**
     * 查询指定定义所属流程编码的全部版本。
     *
     * <p>定义不存在或不属于当前租户时返回空列表，由接口层按 404 处理，
     * 避免跨租户探测定义是否存在。</p>
     *
     * @param definitionId 流程定义 ID
     * @return 版本列表，按版本号降序
     */
    public Mono<List<WorkflowDefinitionDTO>> listDefinitionVersions(Long definitionId) {
        return queryForTenant(tenantId -> {
            WorkflowDefinitionView definition = workflowQueryPort.findDefinitionById(tenantId, definitionId);
            if (definition == null) {
                return List.<WorkflowDefinitionDTO>of();
            }
            List<WorkflowDefinitionView> versions =
                    workflowQueryPort.listDefinitionVersions(tenantId, definition.workflowCode());
            return versions.stream().map(this::convertToDefinitionDTO).collect(Collectors.toList());
        });
    }

    private WorkflowDefinitionStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return WorkflowDefinitionStatus.from(status);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "不支持的生命周期状态：" + status);
        }
    }

    private <T> Mono<T> queryForTenant(Function<String, T> query) {
        return Mono.deferContextual(context -> {
            String tenantId = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, null);
            if (tenantId == null || tenantId.isBlank()) {
                return Mono.error(new IllegalStateException("当前请求未包含有效租户"));
            }
            return Mono.fromCallable(() -> query.apply(tenantId)).subscribeOn(BlockingIoSchedulers.jdbc());
        });
    }

    /**
     * 将流程实例持久化对象转换为流程实例 DTO。
     *
     * <p>流程编码取自关联的工作流定义而非业务键；发起人姓名暂采用简化规则拼接。
     *
     * @param view 流程实例只读视图
     * @param definition 关联的流程定义只读视图（可能为 null）
     * @return 流程实例 DTO
     */
    private WorkflowInstanceDTO convertToInstanceDTO(WorkflowInstanceView view, WorkflowDefinitionView definition) {
        WorkflowInstanceDTO dto = new WorkflowInstanceDTO();
        dto.setId(view.id());
        dto.setDefinitionId(view.workflowDefinitionId());
        // 从工作流定义获取 processCode，而不是使用 businessKey
        dto.setProcessCode(definition != null ? definition.workflowCode() : null);
        dto.setTitle(view.remark() != null ? view.remark() : "流程实例-" + view.id());
        dto.setStatus(view.status());
        dto.setSuspended(Boolean.TRUE.equals(view.suspended()) || "SUSPENDED".equals(view.status()));
        dto.setInitiatorId(view.initiatorId());
        // 简化映射，实际应关联用户表
        dto.setInitiatorName("用户-" + view.initiatorId());
        dto.setBusinessKey(view.businessKey());
        dto.setCurrentNodeId(view.currentNodeCode());
        dto.setStartTime(view.startTime());
        dto.setEndTime(view.endTime());
        dto.setCreateTime(view.createTime());
        return dto;
    }

    /**
     * 将任务持久化对象转换为任务 DTO。
     *
     * <p>任务类型暂固定为 USER_TASK，办理人姓名采用简化规则拼接。
     *
     * @param view 任务只读视图
     * @return 任务 DTO
     */
    private WorkflowTaskDTO convertToTaskDTO(WorkflowTaskView view) {
        WorkflowTaskDTO dto = new WorkflowTaskDTO();
        dto.setId(view.id());
        dto.setInstanceId(view.processInstanceId());
        dto.setTaskName(view.taskName());
        // 简化映射
        dto.setTaskType("USER_TASK");
        dto.setStatus(view.status());
        dto.setAssigneeId(view.assigneeId());
        // 简化映射
        dto.setAssigneeName("用户-" + view.assigneeId());
        dto.setComment(view.remark());
        dto.setNodeId(view.nodeCode());
        dto.setStartTime(view.createTime());
        dto.setCompletedTime(view.completeTime());
        dto.setCreateTime(view.createTime());
        return dto;
    }

    /**
     * 将工作流定义持久化对象转换为定义 DTO。
     *
     * <p>会解析 {@code node_definition} 字段中的 DAG JSON 结构，
     * 提取其中节点列表与连线列表。解析失败时返回空的节点与连线列表。
     *
     * @param view 流程定义只读视图
     * @return 流程定义 DTO
     */
    private WorkflowDefinitionDTO convertToDefinitionDTO(WorkflowDefinitionView view) {
        WorkflowDefinitionDTO dto = new WorkflowDefinitionDTO();
        dto.setId(view.id());
        dto.setCode(view.workflowCode());
        dto.setName(view.workflowName());
        dto.setDescription(view.description());
        dto.setFormCode(view.formCode());
        dto.setVersion(view.version());
        dto.setEnabled(Integer.valueOf(1).equals(view.enabled()));
        dto.setStatus(WorkflowDefinitionStatus.from(view.status()).name());
        dto.setPublishedAt(view.publishedAt());
        dto.setPublishedBy(view.publishedBy());

        // 解析 DAG JSON，增加 null 防护
        try {
            if (view.nodeDefinition() != null && !view.nodeDefinition().isEmpty()) {
                Map<String, Object> dag =
                        objectMapper.readValue(view.nodeDefinition(), new TypeReference<Map<String, Object>>() {});

                // 解析节点，增加 null 检查
                if (dag != null) {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> nodesJson = (List<Map<String, Object>>) dag.get("nodes");
                    if (nodesJson != null) {
                        List<WorkflowDefinitionDTO.WorkflowNodeDTO> nodes =
                                nodesJson.stream().map(this::convertToNodeDTO).collect(Collectors.toList());
                        dto.setNodes(nodes);
                    } else {
                        dto.setNodes(new ArrayList<>(16));
                    }

                    // 解析连线
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> edgesJson = (List<Map<String, Object>>) dag.get("edges");
                    if (edgesJson != null) {
                        List<WorkflowDefinitionDTO.WorkflowEdgeDTO> edges =
                                edgesJson.stream().map(this::convertToEdgeDTO).collect(Collectors.toList());
                        dto.setEdges(edges);
                    } else {
                        dto.setEdges(new ArrayList<>(16));
                    }
                } else {
                    dto.setNodes(new ArrayList<>(16));
                    dto.setEdges(new ArrayList<>(16));
                }
            } else {
                dto.setNodes(new ArrayList<>(16));
                dto.setEdges(new ArrayList<>(16));
            }
        } catch (Exception e) {
            log.error("解析 DAG JSON 失败", e);
            dto.setNodes(new ArrayList<>(16));
            dto.setEdges(new ArrayList<>(16));
        }

        return dto;
    }

    /**
     * 将节点 JSON 数据转换为节点 DTO。
     *
     * <p>从 JSON 中提取节点的标识、类型、名称、审批人配置、超时配置与坐标位置等字段。
     * 坐标与超时时长按容忍类型漂移的方式提取：单节点字段异常只降级该字段，
     * 不沿外层兜底扩散成整图丢失。
     *
     * @param json 节点 JSON 数据
     * @return 节点 DTO
     */
    private WorkflowDefinitionDTO.WorkflowNodeDTO convertToNodeDTO(Map<String, Object> json) {
        WorkflowDefinitionDTO.WorkflowNodeDTO node = new WorkflowDefinitionDTO.WorkflowNodeDTO();
        node.setNodeId((String) json.get("nodeId"));
        node.setNodeType((String) json.get("nodeType"));
        node.setNodeName((String) json.get("nodeName"));
        node.setApproverType((String) json.get("approverType"));
        node.setApproverValue((String) json.get("approverValue"));
        node.setApprovalStrategy((String) json.get("approvalStrategy"));
        node.setTimeoutHours(asInteger(json.get("timeoutHours")));
        node.setTimeoutAction((String) json.get("timeoutAction"));
        node.setPosition(extractPosition(json));
        return node;
    }

    /**
     * 提取节点坐标信息，容忍历史数据中的类型漂移。
     *
     * <p>position 在历史定义中可能被序列化为字符串或其他非对象结构（例如早期设计器
     * 直接存 JSON 字符串）。此时保留节点其余字段并返回空坐标并记录告警，
     * 而不是让单节点的类型异常把整张定义图收敛为空。
     *
     * @param json 节点 JSON 数据
     * @return 坐标映射；无法按对象解析时返回空映射
     */
    private Map<String, Object> extractPosition(Map<String, Object> json) {
        Object raw = json.get("position");
        if (raw instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> position = (Map<String, Object>) raw;
            return position;
        }
        if (raw != null) {
            log.warn(
                    "节点 position 字段类型异常，已忽略坐标: nodeId={}, actualType={}",
                    json.get("nodeId"),
                    raw.getClass().getSimpleName());
        }
        return new HashMap<>(16);
    }

    /**
     * 以数值方式提取整型字段，容忍 Jackson 将大数值解析为 Long、小数解析为 Double。
     *
     * @param raw 原始 JSON 值
     * @return 整型值；非数值时返回 {@code null}
     */
    private Integer asInteger(Object raw) {
        if (raw instanceof Number number) {
            return number.intValue();
        }
        return null;
    }

    /**
     * 将连线 JSON 数据转换为连线 DTO。
     *
     * <p>从 JSON 中提取连线的标识、源节点、目标节点与流转条件字段。
     *
     * @param json 连线 JSON 数据
     * @return 连线 DTO
     */
    private WorkflowDefinitionDTO.WorkflowEdgeDTO convertToEdgeDTO(Map<String, Object> json) {
        WorkflowDefinitionDTO.WorkflowEdgeDTO edge = new WorkflowDefinitionDTO.WorkflowEdgeDTO();
        edge.setEdgeId((String) json.get("edgeId"));
        edge.setSourceNodeId((String) json.get("sourceNodeId"));
        edge.setTargetNodeId((String) json.get("targetNodeId"));
        edge.setCondition((String) json.get("condition"));
        return edge;
    }
}
