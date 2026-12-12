package com.apex.scaffold.office.infrastructure.repository;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.office.context.TrustedTenant;
import com.apex.scaffold.office.domain.approval.ApprovalCancelOperation;
import com.apex.scaffold.office.domain.approval.ApprovalCancelOperationRepository;
import com.apex.scaffold.office.domain.approval.ApprovalCancelStatus;
import com.apex.scaffold.office.infrastructure.converter.ApprovalCancelOperationConverter;
import com.apex.scaffold.office.infrastructure.mapper.ApprovalCancelOperationMapper;
import com.apex.scaffold.office.infrastructure.mapper.ApprovalProcessMapper;
import com.apex.scaffold.office.infrastructure.po.ApprovalCancelOperationPO;
import com.apex.scaffold.office.infrastructure.po.ApprovalProcessPO;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.time.LocalDateTime;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Mono;

/**
 * 审批撤销编排状态仓储实现。
 *
 * <p>负责撤销编排记录的持久化，以及「远端撤销成功后本地落库」的补偿事务。
 *
 * <p>关键实现：
 * <ul>
 *   <li>租户隔离：全部访问显式按 Reactor Context 中的可信租户编码（{@code tenant_code}）限定，
 *       历史数值列 {@code tenant_id} 仅为兼容保留、不参与查询</li>
 *   <li>阻塞隔离：全部JDBC操作在jdbc阻塞池执行</li>
 *   <li>补偿事务：{@code completeCancel} 在同一同步事务内更新审批流程与编排记录，
 *       审批流程更新使用乐观锁，版本冲突时整体回滚并返回false，由调用方按远端已撤销状态重试</li>
 * </ul>
 *
 * @author Apex Team
 * @since 1.3.2
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ApprovalCancelOperationRepositoryImpl implements ApprovalCancelOperationRepository {

    private final ApprovalCancelOperationMapper operationMapper;
    private final ApprovalProcessMapper approvalProcessMapper;
    private final ApprovalCancelOperationConverter converter;
    private final PlatformTransactionManager transactionManager;
    private final BlockingIoSchedulers blockingIoSchedulers;

    @Override
    public Mono<ApprovalCancelOperation> findByTenantAndKey(String idempotencyKey) {
        return scoped(tenantCode -> {
                    ApprovalCancelOperationPO po = operationMapper.selectByTenantAndKey(tenantCode, idempotencyKey);
                    return po != null ? converter.toEntity(po) : null;
                })
                .doOnSuccess(found -> {
                    if (found != null) {
                        log.debug("查询撤销编排记录成功，幂等键：{}，状态：{}", idempotencyKey, found.getStatus());
                    }
                });
    }

    @Override
    public Mono<ApprovalCancelOperation> save(ApprovalCancelOperation operation) {
        return scoped(tenantCode -> {
                    requireOwned(tenantCode, operation);
                    ApprovalCancelOperationPO po = converter.toPO(operation);
                    // 新写入只带字符串租户编码；历史数值列保持为空。
                    po.setTenantCode(tenantCode);
                    po.setTenantId(null);
                    operationMapper.insert(po);
                    return converter.toEntity(po);
                })
                .doOnSuccess(saved -> log.debug("撤销编排记录已保存，ID：{}，状态：{}", saved.getId(), saved.getStatus()));
    }

    @Override
    public Mono<ApprovalCancelOperation> update(ApprovalCancelOperation operation) {
        return scoped(tenantCode -> {
                    requireOwned(tenantCode, operation);
                    ApprovalCancelOperationPO po = converter.toPO(operation);
                    // 显式刷新 update_time：填充器仅填 null，PO 带回旧值时会写入旧时间。
                    po.setUpdateTime(LocalDateTime.now());
                    // 更新语句同时限定当前租户与主键，归属不符或已不存在时不写入任何行。
                    operationMapper.update(
                            po,
                            new QueryWrapper<ApprovalCancelOperationPO>()
                                    .eq("tenant_code", tenantCode)
                                    .eq("id", po.getId()));
                    ApprovalCancelOperationPO current =
                            operationMapper.selectOne(new QueryWrapper<ApprovalCancelOperationPO>()
                                    .eq("tenant_code", tenantCode)
                                    .eq("id", po.getId()));
                    if (current == null) {
                        throw new BusinessException(ResultCode.NOT_FOUND);
                    }
                    return converter.toEntity(current);
                })
                .doOnSuccess(updated -> log.debug("撤销编排记录已更新，ID：{}，状态：{}", updated.getId(), updated.getStatus()));
    }

    @Override
    public Mono<Boolean> completeCancel(String processInstanceId, Long operationId) {
        return scoped(tenantCode -> {
                    TransactionTemplate template = new TransactionTemplate(transactionManager);
                    Boolean completed = template.execute(status -> {
                        ApprovalProcessPO process =
                                approvalProcessMapper.selectByProcessInstanceId(processInstanceId, tenantCode);
                        if (process == null) {
                            throw new IllegalStateException("审批流程不存在: " + processInstanceId);
                        }
                        // 更新语句显式带 tenant_code（本类的租户隔离口径不依赖「行已在事务内查过」），
                        // 并显式带原 version 与 version+1：update(entity, wrapper) 不会经 @Version 追加条件，
                        // 漏掉会失去乐观锁，并发审批推进后仍会覆盖。
                        int processRows = approvalProcessMapper.update(
                                null,
                                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<ApprovalProcessPO>()
                                        .eq("tenant_code", tenantCode)
                                        .eq("id", process.getId())
                                        .eq("version", process.getVersion())
                                        .set("status", "CANCELLED")
                                        .set("completed_at", LocalDateTime.now())
                                        .setSql("version = version + 1"));
                        if (processRows == 0) {
                            return false;
                        }
                        ApprovalCancelOperationPO operation =
                                operationMapper.selectOne(new QueryWrapper<ApprovalCancelOperationPO>()
                                        .eq("tenant_code", tenantCode)
                                        .eq("id", operationId));
                        if (operation == null) {
                            throw new IllegalStateException("撤销编排记录不存在: " + operationId);
                        }
                        int operationRows = operationMapper.update(
                                null,
                                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<
                                                ApprovalCancelOperationPO>()
                                        .eq("tenant_code", tenantCode)
                                        .eq("id", operation.getId())
                                        .eq("version", operation.getVersion())
                                        .set("status", ApprovalCancelStatus.COMPLETED.name())
                                        .set("error_message", null)
                                        .set("update_time", LocalDateTime.now())
                                        .setSql("version = version + 1"));
                        if (operationRows == 0) {
                            return false;
                        }
                        return true;
                    });
                    return Boolean.TRUE.equals(completed);
                })
                .doOnSuccess(
                        result -> log.debug("撤销补偿事务完成，流程实例：{}，编排记录：{}，结果：{}", processInstanceId, operationId, result));
    }

    /**
     * 取 Reactor Context 中的可信租户编码，并在 JDBC callable 内安装为线程上下文，完成或异常时恢复。
     *
     * @param operation 阻塞操作
     * @param <T> 结果类型
     * @return 租户范围内的操作结果；租户缺失或格式无效时拒绝
     */
    private <T> Mono<T> scoped(Function<String, T> operation) {
        return TrustedTenant.requireCurrent()
                .flatMap(tenantCode -> Mono.fromCallable(
                                () -> TenantContext.callWithTenant(tenantCode, () -> operation.apply(tenantCode)))
                        .subscribeOn(blockingIoSchedulers.jdbc()));
    }

    private static void requireOwned(String tenantCode, ApprovalCancelOperation operation) {
        if (operation == null || !tenantCode.equals(operation.getTenantCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
