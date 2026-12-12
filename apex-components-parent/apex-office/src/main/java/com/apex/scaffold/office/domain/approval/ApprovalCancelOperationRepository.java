package com.apex.scaffold.office.domain.approval;

import reactor.core.publisher.Mono;

/**
 * 审批撤销操作编排状态仓储接口。
 *
 * <p>记录撤销操作的幂等键与编排状态，用于重复请求重放、远端已撤销但本地落库失败时的补偿，
 * 以及失败后的审计追溯。所有方法返回 Mono，实现类需要使用 {@code BlockingIoSchedulers} 隔离阻塞 I/O。
 * 每次访问都以 Reactor Context 中的可信租户编码限定范围，端口不接收租户参数；记录的
 * {@code tenantCode} 是权威归属，{@code tenantId} 仅为兼容读取。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public interface ApprovalCancelOperationRepository {

    /**
     * 按当前租户与幂等键查询编排记录。
     *
     * <p>幂等键的租户内唯一性以 {@code tenant_code} 为准。
     *
     * @param idempotencyKey 幂等键
     * @return 编排记录，不存在时返回空 Mono
     */
    Mono<ApprovalCancelOperation> findByTenantAndKey(String idempotencyKey);

    /**
     * 新增编排记录。
     *
     * <p>记录的租户编码必须与当前可信租户一致，否则拒绝且不写入。
     *
     * @param operation 编排记录
     * @return 保存后的编排记录（包含生成的ID）
     */
    Mono<ApprovalCancelOperation> save(ApprovalCancelOperation operation);

    /**
     * 更新当前租户的编排记录。
     *
     * <p>记录的租户编码必须与当前可信租户一致，否则拒绝且不写入。
     *
     * @param operation 编排记录
     * @return 更新后的编排记录
     */
    Mono<ApprovalCancelOperation> update(ApprovalCancelOperation operation);

    /**
     * 完成撤销：同一同步事务内将审批流程置为已撤销，并将编排记录置为完成。
     *
     * <p>审批流程与编排记录都必须属于当前租户。
     *
     * @param processInstanceId 业务流程实例ID
     * @param operationId 编排记录ID
     * @return 事务内是否全部更新成功（乐观锁冲突返回 false）
     */
    Mono<Boolean> completeCancel(String processInstanceId, Long operationId);
}
