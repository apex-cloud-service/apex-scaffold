package com.apex.scaffold.application.service.lowcode;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 低代码运行指标记录器测试。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@DisplayName("LowCodeMetrics 单元测试")
class LowCodeMetricsTest {

    @Test
    @DisplayName("发布、回滚、运行期加载、代理与校验失败指标递增")
    void recordsCounters() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        LowCodeMetrics metrics = new LowCodeMetrics(registry);

        metrics.recordPublish("form");
        metrics.recordPublish("form");
        metrics.recordRollback("page");
        metrics.recordRuntimeLoad("form", true);
        metrics.recordRuntimeLoad("page", false);
        metrics.recordProxy("success");
        metrics.recordProxy("error");
        metrics.recordValidationFailure("form");

        assertThat(registry.get("apex.lowcode.publish")
                        .tag("type", "form")
                        .counter()
                        .count())
                .isEqualTo(2.0);
        assertThat(registry.get("apex.lowcode.rollback")
                        .tag("type", "page")
                        .counter()
                        .count())
                .isEqualTo(1.0);
        assertThat(registry.get("apex.lowcode.runtime.load")
                        .tag("type", "form")
                        .tag("result", "success")
                        .counter()
                        .count())
                .isEqualTo(1.0);
        assertThat(registry.get("apex.lowcode.runtime.load")
                        .tag("type", "page")
                        .tag("result", "miss")
                        .counter()
                        .count())
                .isEqualTo(1.0);
        assertThat(registry.get("apex.lowcode.datasource.proxy")
                        .tag("result", "success")
                        .counter()
                        .count())
                .isEqualTo(1.0);
        assertThat(registry.get("apex.lowcode.validation.failure")
                        .tag("type", "form")
                        .counter()
                        .count())
                .isEqualTo(1.0);
    }
}
