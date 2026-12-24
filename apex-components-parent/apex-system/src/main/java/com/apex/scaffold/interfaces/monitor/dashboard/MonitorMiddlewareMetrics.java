package com.apex.scaffold.interfaces.monitor.dashboard;

import com.apex.scaffold.interfaces.dto.monitor.MonitorMiddlewareResponse;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 监控大盘中间件指标采集器。
 *
 * <p>负责 MySQL 连接池（Druid 优先，HikariCP 兜底）、Redis（Redisson 探针与安全响应计数）、
 * 消息中间件（RocketMQ）与链路追踪（SkyWalking Agent 配置）状态采集。</p>
 *
 * @author Apex Team
 * @version 1.2.0
 * @since 1.2.0
 */
final class MonitorMiddlewareMetrics {

    /** Micrometer 指标注册表。 */
    private final MeterRegistry meterRegistry;

    /** RocketMQ 模板（可能未接入）。 */
    private final ObjectProvider<RocketMQTemplate> rocketMqTemplateProvider;

    /** RocketMQ NameServer 地址，未配置时按未接入处理。 */
    private final String rocketMqNameServer;

    /** SkyWalking OAP 后端地址，未配置时链路追踪状态降级。 */
    private final String skywalkingBackend;

    /** 链路采样率（0.0-1.0），默认 1.0。 */
    private final float samplingRate;

    /**
     * 构造中间件指标采集器。
     *
     * @param meterRegistry Micrometer 指标注册表
     * @param rocketMqTemplateProvider RocketMQ 模板提供器
     * @param rocketMqNameServer RocketMQ NameServer 地址
     * @param skywalkingBackend SkyWalking OAP 后端地址
     * @param samplingRate 链路采样率
     */
    MonitorMiddlewareMetrics(
            MeterRegistry meterRegistry,
            ObjectProvider<RocketMQTemplate> rocketMqTemplateProvider,
            String rocketMqNameServer,
            String skywalkingBackend,
            float samplingRate) {
        this.meterRegistry = meterRegistry;
        this.rocketMqTemplateProvider = rocketMqTemplateProvider;
        this.rocketMqNameServer = rocketMqNameServer;
        this.skywalkingBackend = skywalkingBackend;
        this.samplingRate = samplingRate;
    }

    /**
     * 采集 MySQL 连接池指标（Druid 优先，Hikari 兜底）。
     *
     * @return MySQL 指标
     */
    MonitorMiddlewareResponse.MysqlStats mysqlStats() {
        double active = gauge(MonitorMetricNames.M_DRUID_ACTIVE);
        double max = gauge(MonitorMetricNames.M_DRUID_MAX);
        double idle = gauge(MonitorMetricNames.M_DRUID_IDLE);
        String driver = "Druid";
        if (Double.isNaN(active) && Double.isNaN(max)) {
            active = gauge(MonitorMetricNames.M_HIKARI_ACTIVE);
            max = gauge(MonitorMetricNames.M_HIKARI_MAX);
            idle = gauge(MonitorMetricNames.M_HIKARI_IDLE);
            driver = "HikariCP";
        }
        boolean available = !Double.isNaN(active) || !Double.isNaN(max);
        return new MonitorMiddlewareResponse.MysqlStats(
                available,
                available ? driver : null,
                active,
                max,
                idle,
                safeRatio(active, max),
                counter("druid.statistics.connect"),
                counter("druid.statistics.error"),
                gauge("druid.statistics.slow.sql.count"));
    }

    /**
     * 采集 Redis 指标（Redisson 探针 + 派生键数）。
     *
     * @return Redis 指标
     */
    MonitorMiddlewareResponse.RedisStats redisStats() {
        double nodes = gauge(MonitorMetricNames.M_REDISSON_NODES);
        double healthy = gauge(MonitorMetricNames.M_REDISSON_HEALTHY);
        double up = gauge(MonitorMetricNames.M_REDIS_UP);
        boolean available = !Double.isNaN(nodes) || !Double.isNaN(healthy) || up >= 1;
        return new MonitorMiddlewareResponse.RedisStats(
                available,
                healthy >= 1,
                nodes,
                up >= 1,
                gauge(MonitorMetricNames.M_ACTIVE_SESSIONS),
                gauge(MonitorMetricNames.M_IP_BLACKLIST),
                gauge(MonitorMetricNames.M_TOKEN_BLACKLIST),
                gauge(MonitorMetricNames.M_REDIS_LAST_SUCCESS));
    }

    /**
     * 采集消息中间件（RocketMQ）状态。
     *
     * @return 消息中间件指标
     */
    MonitorMiddlewareResponse.MqStats mqStats() {
        RocketMQTemplate template = rocketMqTemplateProvider.getIfAvailable();
        if (template == null || template.getProducer() == null) {
            return new MonitorMiddlewareResponse.MqStats(false, "RocketMQ", rocketMqNameServer, null, "未接入", 0);
        }
        return new MonitorMiddlewareResponse.MqStats(
                true, "RocketMQ", rocketMqNameServer, template.getProducer().getProducerGroup(), "RUNNING", 0);
    }

    /**
     * 采集链路追踪（SkyWalking）状态。
     *
     * <p>当前提供 Agent 级信息（OAP 后端地址、采样率）；Agent 不暴露待上报
     * Segment 队列读取 API，积压/丢弃计数暂置 0。</p>
     *
     * @return 链路追踪指标
     */
    MonitorMiddlewareResponse.TracingStats tracingStats() {
        boolean available = skywalkingBackend != null && !skywalkingBackend.isBlank();
        return new MonitorMiddlewareResponse.TracingStats(
                available, "SkyWalking", available ? skywalkingBackend : null, samplingRate, 0, 0);
    }

    /**
     * 读取 Gauge 值（找不到返回 NaN）。
     *
     * @param name 指标名
     * @param tags 标签键值对
     * @return 指标值
     */
    private double gauge(String name, String... tags) {
        Gauge gauge = meterRegistry.find(name).tags(tags).gauge();
        return gauge == null ? Double.NaN : gauge.value();
    }

    /**
     * 读取 Counter 值（找不到返回 0）。
     *
     * @param name 指标名
     * @return 计数值
     */
    private double counter(String name) {
        return meterRegistry.find(name).counters().stream()
                .mapToDouble(io.micrometer.core.instrument.Counter::count)
                .sum();
    }

    /**
     * 计算安全比例（除数为 0 或非法时返回 NaN）。
     *
     * @param numerator 分子
     * @param denominator 分母
     * @return 比例 0~1
     */
    private static double safeRatio(double numerator, double denominator) {
        if (Double.isNaN(numerator) || Double.isNaN(denominator) || denominator <= 0) {
            return Double.NaN;
        }
        return Math.min(1, Math.max(0, numerator / denominator));
    }
}
