package com.apex.scaffold.workflowservice.interfaces.handler;

import com.apex.scaffold.workflow.domain.model.Task;
import com.apex.scaffold.workflow.domain.repository.TimeoutTaskScan;
import java.util.List;
import java.util.function.Supplier;
import reactor.core.publisher.Flux;

/**
 * 测试用 {@link TimeoutTaskScan} 适配器。
 *
 * <p>{@code 628d8ea8} 起该端口由「单方法（返回全部到期任务）」改为两方法：先枚举租户
 * （{@code listTenantsWithPendingTasks}），再在各自租户上下文中读取任务
 * （{@code findPendingTasks}）。因此它不再是函数式接口，原先的
 * {@code () -> Flux.fromIterable(...)} 写法无法编译。</p>
 *
 * <p>本适配器把「任务流供应器」包装成新接口：租户枚举恒返回单个固定租户，
 * 任务流由供应器给出。这样既满足新契约，又保持既有测试用例的语义——
 * 那些用例关注的是租约互斥、失败释放、竞争跳过等扫描编排行为，与租户枚举本身无关。</p>
 *
 * @author Apex Team
 * @version 1.3.1
 * @since 1.3.1
 */
final class StubTimeoutTaskScan implements TimeoutTaskScan {

    /** 适配器使用的固定租户标识；调度器会以它为上下文调用 findPendingTasks。 */
    static final String TEST_TENANT = "1";

    /** 提供当前租户的到期任务流。 */
    private final Supplier<Flux<Task>> tasks;

    /**
     * 以任务流供应器构造适配器。
     *
     * @param tasks 提供当前租户到期任务的供应器
     */
    StubTimeoutTaskScan(Supplier<Flux<Task>> tasks) {
        this.tasks = tasks;
    }

    /**
     * 便捷工厂：以固定任务快照构造。
     *
     * @param snapshot 到期任务列表
     * @return 适配器实例
     */
    static StubTimeoutTaskScan of(List<Task> snapshot) {
        return new StubTimeoutTaskScan(() -> Flux.fromIterable(snapshot));
    }

    @Override
    public Flux<String> listTenantsWithPendingTasks() {
        return Flux.just(TEST_TENANT);
    }

    @Override
    public Flux<Task> findPendingTasks() {
        return tasks.get();
    }
}
