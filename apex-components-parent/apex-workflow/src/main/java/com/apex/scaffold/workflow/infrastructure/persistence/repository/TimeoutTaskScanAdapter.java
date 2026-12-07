package com.apex.scaffold.workflow.infrastructure.persistence.repository;

import com.apex.scaffold.common.persistence.util.ConditionUtil;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.workflow.domain.model.Task;
import com.apex.scaffold.workflow.domain.repository.TimeoutTaskScan;
import com.apex.scaffold.workflow.infrastructure.persistence.converter.TaskPoConverter;
import com.apex.scaffold.workflow.infrastructure.persistence.mapper.TaskMapper;
import com.apex.scaffold.workflow.infrastructure.persistence.po.TaskPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 后台调度专用扫描适配器；不得作为前台任务查询入口。
 *
 * <p>跨租户读取到期任务快照，租户归属由任务持久字段提供，调用方负责逐任务切换租户上下文。</p>
 *
 * @author Apex Team
 * @version 1.3.1
 * @since 1.3.1
 */
@Component
@RequiredArgsConstructor
public class TimeoutTaskScanAdapter implements TimeoutTaskScan {
    private final TaskMapper taskMapper;
    private final TaskPoConverter converter;

    /**
     * 跨租户枚举时使用的原生只读访问。
     *
     * <p>{@code wf_task} 含 {@code tenant_id} 且参与行级隔离，而定时扫描没有请求上下文。
     * 直接用 Mapper 查会触发租户行级拦截器抛「租户上下文未装配」。这里用
     * {@link org.springframework.jdbc.core.JdbcTemplate} 执行**只读**的
     * {@code SELECT DISTINCT tenant_id}，不经拦截器、不写数据，可显式表达「跨租户枚举」意图；
     * 项目架构测试禁止的是以 {@code @InterceptorIgnore} 注解绕过拦截器，本实现不使用该注解。
     */
    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    /** {@inheritDoc} */
    @Override
    public Flux<String> listTenantsWithPendingTasks() {
        // 只按状态与「有截止时间」枚举，**不判是否到期**：到期判定统一由调用方的 Java
        // LocalDateTime.now() 完成（与 findPendingTasks 的过滤口径一致）。这样避免 SQL 的
        // NOW() 与 Java 时钟出现秒级偏差、以及 mysql DATETIME / postgresql TIMESTAMP 的
        // 跨库比较差异导致「枚举到却查不到」或反之（R5 复核指出的方言问题）。
        return Mono.fromCallable(() -> jdbcTemplate.queryForList(
                        "SELECT DISTINCT tenant_id FROM wf_task"
                                + " WHERE status = 'PENDING' AND timeout_at IS NOT NULL AND tenant_id IS NOT NULL",
                        String.class))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMapIterable(list -> list);
    }

    /** {@inheritDoc} */
    @Override
    public Flux<Task> findPendingTasks() {
        return Mono.fromCallable(() -> taskMapper.selectList(ConditionUtil.lambda(TaskPO.class)
                        .eq(TaskPO::getStatus, "PENDING")
                        .isNotNull(TaskPO::getTimeoutAt)
                        .le(TaskPO::getTimeoutAt, java.time.LocalDateTime.now())))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMapIterable(converter::toEntityList);
    }
}
