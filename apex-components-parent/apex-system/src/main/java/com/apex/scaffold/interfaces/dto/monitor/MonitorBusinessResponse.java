package com.apex.scaffold.interfaces.dto.monitor;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * 核心业务监控响应（/admin-api/v1/monitor/business）。
 *
 *
 *<p>提供核心业务指标快照与近 10 分钟趋势（按 1 分钟窗口聚合）。</p>
 *
 *@param timestamp 采集时间戳（毫秒）
 *@param metrics 业务指标快照列表
 *@param trends 业务指标趋势列表
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Schema(description = "核心业务监控")
public record MonitorBusinessResponse(
        @Schema(description = "采集时间戳（毫秒，兼容旧客户端）", deprecated = true)
        long timestamp,

        @Schema(description = "业务指标快照") List<MetricPoint> metrics,
        @Schema(description = "业务指标趋势") List<BusinessTrend> trends) {

    /**
     * 以 UTC 日期时间表示同一采样时刻。
     *
     * @return ISO 8601 采样时间
     */
    @JsonProperty("datetime")
    @Schema(name = "datetime", description = "采集日期时间（UTC）", format = "date-time")
    public String datetime() {
        return Instant.ofEpochMilli(timestamp).toString();
    }

    /**
     * 业务指标点。
     *
     * @param key 指标键
     * @param name 指标名称
     * @param value 指标值
     * @param unit 单位
     */
    @Schema(description = "业务指标点")
    public record MetricPoint(
            @Schema(description = "指标键") String key,
            @Schema(description = "指标名称") String name,
            @Schema(description = "指标值") double value,
            @Schema(description = "单位") String unit) {}

    /**
     * 业务趋势。
     *
     * @param name 指标名称
     * @param key 指标键
     * @param points 趋势点列表
     */
    @Schema(description = "业务趋势")
    public record BusinessTrend(
            @Schema(description = "指标名称") String name,
            @Schema(description = "指标键") String key,
            @Schema(description = "趋势点列表") List<TrendPoint> points) {}

    /**
     * 趋势点。
     *
     * @param time 时间（HH:mm:ss）
     * @param value 指标值
     */
    @Schema(description = "趋势点")
    public record TrendPoint(
            @Schema(description = "时间（HH:mm:ss）") String time,
            @Schema(description = "指标值") double value) {}
}
