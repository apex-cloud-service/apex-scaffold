package com.apex.scaffold.workflow.domain.repository;

import com.apex.scaffold.workflow.domain.model.Task;
import reactor.core.publisher.Flux;

/**
 * 后台超时扫描端口。
 *
 * <p>仅供超时调度使用：跨租户读取已到期且仍待处理的任务快照，返回的任务携带其持久租户归属，
 * 由调度器逐任务切换租户上下文后处理。不得作为前台任务查询入口。</p>
 *
 * @author Apex Team
 * @version 1.3.1
 * @since 1.3.1
 */
public interface TimeoutTaskScan {

    /**
     * 枚举存在到期待处理任务的租户。
     *
     * <p>{@code wf_task} 参与行级租户隔离，定时扫描无请求上下文，须先取得租户集合，
     * 再逐个在各自上下文中执行 {@link #findPendingTasks()}，避免无租户时直查被拦截。</p>
     *
     * @return 去重后的租户标识
     */
    Flux<String> listTenantsWithPendingTasks();

    /**
     * 查询**当前租户**中已到期且仍待处理的任务。
     *
     * <p>必须在已装配租户上下文中调用（见 {@link #listTenantsWithPendingTasks()}）。</p>
     *
     * @return 到期任务快照，任务对象包含持久租户标识
     */
    Flux<Task> findPendingTasks();
}
