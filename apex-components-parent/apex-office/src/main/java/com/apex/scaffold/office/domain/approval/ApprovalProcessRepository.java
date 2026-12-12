package com.apex.scaffold.office.domain.approval;

import java.util.List;
import reactor.core.publisher.Mono;

/**
 * 审批流程仓储接口
 *
 * <p>定义审批流程聚合根的持久化操作，遵循DDD仓储模式。
 * 所有方法返回Mono类型以支持响应式编程，实现类需要使用BlockingIoSchedulers隔离阻塞I/O操作。
 * 每次访问都以 Reactor Context 中的可信租户编码限定范围，端口不接收租户参数；实体的
 * {@code tenantCode} 是权威归属，{@code tenantId} 仅为兼容读取。
 *
 * @author Apex Scaffold
 * @since 1.0.0
 */
public interface ApprovalProcessRepository {

    /**
     * 保存审批流程
     *
     * <p>实体的租户编码必须与当前可信租户一致，否则拒绝且不写入。
     *
     * @param process 审批流程聚合根
     * @return 保存后的审批流程（包含生成的ID）
     */
    Mono<ApprovalProcess> save(ApprovalProcess process);

    /**
     * 根据ID查询审批流程
     *
     * @param id 审批流程ID
     * @return 审批流程，如果不存在则返回空Mono
     */
    Mono<ApprovalProcess> findById(Long id);

    /**
     * 根据业务流程实例ID查询审批流程
     *
     * @param processInstanceId 业务流程实例ID
     * @return 审批流程，如果不存在则返回空Mono
     */
    Mono<ApprovalProcess> findByProcessInstanceId(String processInstanceId);

    /**
     * 根据平台实例ID查询审批流程
     *
     * <p>当前仓储实现忽略 platform，仅按当前租户和平台实例ID查询，调用方不能依赖此方法提供平台隔离。
     *
     * @param platform 办公平台类型（当前实现不参与筛选）
     * @param platformInstanceId 平台中的审批实例ID
     * @return 审批流程，如果不存在则返回空Mono
     */
    Mono<ApprovalProcess> findByPlatformAndInstanceId(String platform, String platformInstanceId);

    /**
     * 按条件分页查询当前租户的审批流程
     *
     * @param platform 办公平台类型（可选，为null时不限制）
     * @param status 审批状态（可选，为null时不限制）
     * @param page 页码（从1开始）
     * @param size 每页数量
     * @return 审批流程列表
     */
    Mono<List<ApprovalProcess>> findByConditions(String platform, ApprovalStatus status, int page, int size);

    /**
     * 按条件统计当前租户的审批流程数量
     *
     * @param platform 办公平台类型（可选，为null时不限制）
     * @param status 审批状态（可选，为null时不限制）
     * @return 审批流程数量
     */
    Mono<Long> countByConditions(String platform, ApprovalStatus status);

    /**
     * 查询指定发起人的审批流程列表
     *
     * @param initiatorId 发起人ID
     * @return 审批流程列表
     */
    Mono<List<ApprovalProcess>> findByInitiator(String initiatorId);

    /**
     * 查询指定审批人的待审批流程列表
     *
     * @param approverId 审批人ID
     * @return 待审批流程列表
     */
    Mono<List<ApprovalProcess>> findPendingByApprover(String approverId);

    /**
     * 查询指定审批人已执行审批动作的流程列表
     *
     * @param approverId 审批人ID
     * @return 包含该审批人同意或拒绝记录的流程列表
     */
    Mono<List<ApprovalProcess>> findCompletedByApprover(String approverId);

    /**
     * 更新审批流程
     *
     * @param process 审批流程聚合根
     * @return 更新后的审批流程
     */
    Mono<ApprovalProcess> update(ApprovalProcess process);

    /**
     * 删除审批流程（逻辑删除）
     *
     * @param id 审批流程ID
     * @return 删除成功返回true，否则返回false
     */
    Mono<Boolean> deleteById(Long id);
}
