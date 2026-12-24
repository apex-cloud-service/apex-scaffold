package com.apex.scaffold.workflow.domain.query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 工作流只读统计端口。
 *
 * <p>为工作流看板统计与内部统计端点提供租户维度的聚合指标查询，
 * 应用层不直接依赖持久化 Mapper。所有方法均为同步调用，租户标识由调用方传入可信值。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public interface WorkflowStatisticsPort {

    /**
     * 统计指定租户在时间区间内发起的流程实例数量。
     *
     * @param tenantId 可信租户标识
     * @param start 区间起点（含）
     * @param end 区间终点（不含）
     * @return 发起数量
     */
    int countStartedInstances(String tenantId, LocalDateTime start, LocalDateTime end);

    /**
     * 按状态统计指定租户的流程实例数量。
     *
     * @param tenantId 可信租户标识
     * @param status 流程实例状态
     * @return 指定状态的实例数量
     */
    int countInstancesByStatus(String tenantId, String status);

    /**
     * 统计指定租户处于挂起状态的流程实例数量。
     *
     * @param tenantId 可信租户标识
     * @return 挂起实例数量
     */
    int countSuspendedInstances(String tenantId);

    /**
     * 统计指定租户已结束流程实例的平均处理耗时（秒）。
     *
     * @param tenantId 可信租户标识
     * @return 平均耗时（秒）；无数据时返回 0
     */
    long avgCompletionSeconds(String tenantId);

    /**
     * 按状态统计指定租户的流程实例分布。
     *
     * @param tenantId 可信租户标识
     * @return 状态到数量的映射
     */
    Map<String, Integer> instanceStatusDistribution(String tenantId);

    /**
     * 按日统计指定租户在时间区间内每日发起的流程实例数量。
     *
     * @param tenantId 可信租户标识
     * @param start 区间起点（含）
     * @param end 区间终点（不含）
     * @return 日期到数量的映射
     */
    Map<LocalDate, Integer> countStartedByDate(String tenantId, LocalDateTime start, LocalDateTime end);

    /**
     * 按日统计指定租户在时间区间内每日完成的流程实例数量。
     *
     * @param tenantId 可信租户标识
     * @param start 区间起点（含）
     * @param end 区间终点（不含）
     * @return 日期到数量的映射
     */
    Map<LocalDate, Integer> countCompletedByDate(String tenantId, LocalDateTime start, LocalDateTime end);

    /**
     * 统计指定租户处于待处理状态的任务数量。
     *
     * @param tenantId 可信租户标识
     * @return 待处理任务数量
     */
    int countPendingTasks(String tenantId);

    /**
     * 统计指定租户截至指定时刻已超时且尚未处理的任务数量。
     *
     * @param tenantId 可信租户标识
     * @param now 当前时刻
     * @return 超时未处理任务数量
     */
    int countTimeoutTasks(String tenantId, LocalDateTime now);

    /**
     * 统计指定租户发生转办的任务数量。
     *
     * @param tenantId 可信租户标识
     * @return 转办任务数量
     */
    int countTransferredTasks(String tenantId);
}
