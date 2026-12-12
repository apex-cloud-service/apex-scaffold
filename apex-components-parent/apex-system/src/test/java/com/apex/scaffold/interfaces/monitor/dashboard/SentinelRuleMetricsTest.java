package com.apex.scaffold.interfaces.monitor.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import com.apex.scaffold.interfaces.dto.monitor.MonitorGovernanceResponse;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 验证 Sentinel 可用时采集器仍按原结构展示规则。
 *
 * @author Apex Team
 * @since 1.3.2
 */
class SentinelRuleMetricsTest {
    @Test
    void mapsEnabledFlowRuleWithExistingLabels() {
        var previous = FlowRuleManager.getRules();
        var rule = new FlowRule("metrics-fixture");
        rule.setCount(4);
        try {
            FlowRuleManager.loadRules(List.of(rule));
            var snapshot = SentinelRuleMetrics.snapshot();
            assertThat(snapshot.enabled()).isTrue();
            assertThat(snapshot.flowRules())
                    .containsExactly(new MonitorGovernanceResponse.SentinelRule(
                            "metrics-fixture", "限流", 4, "直接", "快速失败", null, true));
        } finally {
            FlowRuleManager.loadRules(previous);
        }
    }
}
