package com.apex.scaffold.application.service.lowcode;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 低代码平台运行指标记录器。
 *
 * <p>指标统一以 {@code apex.lowcode.} 为前缀，用于发布、回滚、运行期加载、
 * 数据源代理与校验失败观测；不记录租户、编码等业务标签，避免指标基数膨胀。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Component
@RequiredArgsConstructor
public class LowCodeMetrics {

    /** 指标注册表。 */
    private final MeterRegistry meterRegistry;

    /**
     * 记录发布成功次数。
     *
     * @param type 资产类型（form/page/data-model/data-source）
     */
    public void recordPublish(String type) {
        Counter.builder("apex.lowcode.publish")
                .description("低代码资产发布成功次数")
                .tag("type", type)
                .register(meterRegistry)
                .increment();
    }

    /**
     * 记录回滚成功次数。
     *
     * @param type 资产类型
     */
    public void recordRollback(String type) {
        Counter.builder("apex.lowcode.rollback")
                .description("低代码资产回滚成功次数")
                .tag("type", type)
                .register(meterRegistry)
                .increment();
    }

    /**
     * 记录运行期只读加载次数。
     *
     * @param type 资产类型
     * @param success 是否命中
     */
    public void recordRuntimeLoad(String type, boolean success) {
        Counter.builder("apex.lowcode.runtime.load")
                .description("低代码运行期只读加载次数")
                .tag("type", type)
                .tag("result", success ? "success" : "miss")
                .register(meterRegistry)
                .increment();
    }

    /**
     * 记录数据源代理调用结果。
     *
     * @param result 结果（success/error）
     */
    public void recordProxy(String result) {
        Counter.builder("apex.lowcode.datasource.proxy")
                .description("低代码数据源服务端代理调用次数")
                .tag("result", result)
                .register(meterRegistry)
                .increment();
    }

    /**
     * 记录校验失败次数。
     *
     * @param type 资产类型
     */
    public void recordValidationFailure(String type) {
        Counter.builder("apex.lowcode.validation.failure")
                .description("低代码 Schema 校验失败次数")
                .tag("type", type)
                .register(meterRegistry)
                .increment();
    }
}
