package com.apex.scaffold.workflow.infrastructure.query;

import com.apex.scaffold.workflow.domain.query.WorkflowStatisticsPort;
import com.apex.scaffold.workflow.infrastructure.persistence.mapper.ProcessInstanceMapper;
import com.apex.scaffold.workflow.infrastructure.persistence.mapper.TaskMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * 工作流只读统计端口的 MyBatis-Plus 适配器。
 *
 * <p>封装聚合 SQL 结果到领域指标的转换（含空值归零、数据库日期与计数值类型兼容），
 * 统计条件显式限定可信租户。本适配器为同步实现，由应用层在 JDBC 调度器内调用。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Repository
@RequiredArgsConstructor
public class WorkflowStatisticsAdapter implements WorkflowStatisticsPort {

    /** 流程实例 Mapper。 */
    private final ProcessInstanceMapper processInstanceMapper;

    /** 任务 Mapper。 */
    private final TaskMapper taskMapper;

    /** {@inheritDoc} */
    @Override
    public int countStartedInstances(String tenantId, LocalDateTime start, LocalDateTime end) {
        return nullToZero(processInstanceMapper.countTodayStarted(tenantId, start, end));
    }

    /** {@inheritDoc} */
    @Override
    public int countInstancesByStatus(String tenantId, String status) {
        return nullToZero(processInstanceMapper.countByStatus(tenantId, status));
    }

    /** {@inheritDoc} */
    @Override
    public int countSuspendedInstances(String tenantId) {
        return nullToZero(processInstanceMapper.countSuspended(tenantId));
    }

    /** {@inheritDoc} */
    @Override
    public long avgCompletionSeconds(String tenantId) {
        Long avgSeconds = processInstanceMapper.avgCompletionSeconds(tenantId);
        return avgSeconds == null ? 0L : avgSeconds;
    }

    /** {@inheritDoc} */
    @Override
    public Map<String, Integer> instanceStatusDistribution(String tenantId) {
        List<Map<String, Object>> statusList = processInstanceMapper.statusDistribution(tenantId);
        Map<String, Integer> statusMap = new HashMap<>(16);
        if (statusList != null) {
            for (Map<String, Object> row : statusList) {
                String status = (String) row.get("status");
                Object countObj = row.get("count");
                Integer count = countObj instanceof Number number ? number.intValue() : (Integer) countObj;
                statusMap.put(status, count);
            }
        }
        return statusMap;
    }

    /** {@inheritDoc} */
    @Override
    public Map<LocalDate, Integer> countStartedByDate(String tenantId, LocalDateTime start, LocalDateTime end) {
        return convertToDateMap(processInstanceMapper.countStartedByDateRange(tenantId, start, end));
    }

    /** {@inheritDoc} */
    @Override
    public Map<LocalDate, Integer> countCompletedByDate(String tenantId, LocalDateTime start, LocalDateTime end) {
        return convertToDateMap(processInstanceMapper.countCompletedByDateRange(tenantId, start, end));
    }

    /** {@inheritDoc} */
    @Override
    public int countPendingTasks(String tenantId) {
        return nullToZero(taskMapper.countPendingTasks(tenantId));
    }

    /** {@inheritDoc} */
    @Override
    public int countTimeoutTasks(String tenantId, LocalDateTime now) {
        return nullToZero(taskMapper.countTimeoutTasks(tenantId, now));
    }

    /** {@inheritDoc} */
    @Override
    public int countTransferredTasks(String tenantId) {
        return nullToZero(taskMapper.countTransferredTasks(tenantId));
    }

    /**
     * 将可能为空的计数值归零。
     *
     * @param value 数据库返回的计数
     * @return 非空计数
     */
    private static int nullToZero(Integer value) {
        return value == null ? 0 : value;
    }

    /**
     * 转换按日统计查询结果。
     *
     * <p>兼容 MySQL DATE() 返回的 {@link java.sql.Date} 以及直接返回的 {@link LocalDate} 两种类型。</p>
     *
     * @param list 统计查询结果行集合
     * @return 以日期为键、数量为值的映射
     */
    private static Map<LocalDate, Integer> convertToDateMap(List<Map<String, Object>> list) {
        Map<LocalDate, Integer> result = new HashMap<>(16);
        if (list != null) {
            for (Map<String, Object> row : list) {
                Object dateObj = row.get("date");
                Object countObj = row.get("count");

                LocalDate date = null;
                if (dateObj instanceof java.sql.Date sqlDate) {
                    date = sqlDate.toLocalDate();
                } else if (dateObj instanceof LocalDate localDate) {
                    date = localDate;
                }

                Integer count = countObj instanceof Number number ? number.intValue() : (Integer) countObj;

                if (date != null && count != null) {
                    result.put(date, count);
                }
            }
        }
        return result;
    }
}
