package com.apex.scaffold.interfaces.monitor.dashboard;

import com.alibaba.csp.sentinel.slots.block.authority.AuthorityRuleManager;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRule;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRuleManager;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import com.alibaba.csp.sentinel.slots.block.flow.param.ParamFlowRuleManager;
import com.apex.scaffold.interfaces.dto.monitor.MonitorGovernanceResponse;
import java.util.Collections;
import java.util.List;

/**
 * 在 Sentinel 可用的档位读取规则，避免普通采集器链接可选库的方法类型。
 *
 * @author Apex Team
 * @since 1.3.2
 */
final class SentinelRuleMetrics {
    private SentinelRuleMetrics() {}

    static MonitorGovernanceResponse.SentinelStats snapshot() {
        return new MonitorGovernanceResponse.SentinelStats(
                sentinelEnabled(), flowRules(), degradeRules(), authorityRules(), paramFlowRules());
    }

    /**
     * Sentinel 是否启用（存在任意规则即视为启用）。
     *
     * @return 是否启用
     */
    private static boolean sentinelEnabled() {
        try {
            return !FlowRuleManager.getRules().isEmpty()
                    || !DegradeRuleManager.getRules().isEmpty()
                    || !AuthorityRuleManager.getRules().isEmpty()
                    || !ParamFlowRuleManager.getRules().isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 采集 Sentinel 限流规则。
     *
     * @return 规则列表
     */
    private static List<MonitorGovernanceResponse.SentinelRule> flowRules() {
        try {
            return FlowRuleManager.getRules().stream()
                    .map(rule -> new MonitorGovernanceResponse.SentinelRule(
                            rule.getResource(),
                            "限流",
                            rule.getCount(),
                            flowStrategyText(rule),
                            flowControlBehaviorText(rule),
                            null,
                            true))
                    .toList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /**
     * 采集 Sentinel 熔断降级规则。
     *
     * @return 规则列表
     */
    private static List<MonitorGovernanceResponse.SentinelRule> degradeRules() {
        try {
            return DegradeRuleManager.getRules().stream()
                    .map(rule -> new MonitorGovernanceResponse.SentinelRule(
                            rule.getResource(),
                            "熔断降级",
                            rule.getCount(),
                            degradeGradeText(rule),
                            null,
                            rule.getTimeWindow(),
                            true))
                    .toList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /**
     * 采集 Sentinel 授权规则。
     *
     * @return 规则列表
     */
    private static List<MonitorGovernanceResponse.SentinelRule> authorityRules() {
        try {
            return AuthorityRuleManager.getRules().stream()
                    .map(rule -> new MonitorGovernanceResponse.SentinelRule(
                            rule.getResource(), "授权", rule.getStrategy(), rule.getLimitApp(), null, null, true))
                    .toList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /**
     * 采集 Sentinel 热点参数规则。
     *
     * @return 规则列表
     */
    private static List<MonitorGovernanceResponse.SentinelRule> paramFlowRules() {
        try {
            return ParamFlowRuleManager.getRules().stream()
                    .map(rule -> new MonitorGovernanceResponse.SentinelRule(
                            rule.getResource(),
                            "热点参数",
                            rule.getCount(),
                            "参数索引 " + rule.getParamIdx(),
                            null,
                            null,
                            true))
                    .toList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /**
     * 限流规则策略描述。
     *
     * @param rule 限流规则
     * @return 策略描述
     */
    private static String flowStrategyText(FlowRule rule) {
        return switch (rule.getStrategy()) {
            case 0 -> "直接";
            case 1 -> "关联";
            case 2 -> "链路";
            default -> String.valueOf(rule.getStrategy());
        };
    }

    /**
     * 限流规则控制行为描述。
     *
     * @param rule 限流规则
     * @return 控制行为描述
     */
    private static String flowControlBehaviorText(FlowRule rule) {
        return switch (rule.getControlBehavior()) {
            case 0 -> "快速失败";
            case 1 -> "Warm Up";
            case 2 -> "匀速排队";
            default -> String.valueOf(rule.getControlBehavior());
        };
    }

    /**
     * 熔断降级规则维度描述。
     *
     * @param rule 降级规则
     * @return 维度描述
     */
    private static String degradeGradeText(DegradeRule rule) {
        return switch (rule.getGrade()) {
            case 0 -> "RT 慢调用";
            case 1 -> "异常比例";
            case 2 -> "异常数";
            default -> String.valueOf(rule.getGrade());
        };
    }
}
