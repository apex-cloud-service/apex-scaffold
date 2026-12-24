package com.apex.scaffold.workflow.infrastructure.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.apex.scaffold.workflow.infrastructure.persistence.mapper.ProcessInstanceMapper;
import com.apex.scaffold.workflow.infrastructure.persistence.mapper.TaskMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 工作流只读统计适配器的空值归零与结果类型兼容测试。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WorkflowStatisticsAdapter 单元测试")
class WorkflowStatisticsAdapterTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private ProcessInstanceMapper processInstanceMapper;

    @Mock
    private TaskMapper taskMapper;

    @InjectMocks
    private WorkflowStatisticsAdapter adapter;

    @Test
    @DisplayName("计数值为 null 时归零")
    void nullCountsMapToZero() {
        when(processInstanceMapper.countTodayStarted(eq(TENANT), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(null);
        when(processInstanceMapper.countByStatus(TENANT, "RUNNING")).thenReturn(null);
        when(processInstanceMapper.countSuspended(TENANT)).thenReturn(null);
        when(processInstanceMapper.avgCompletionSeconds(TENANT)).thenReturn(null);
        when(taskMapper.countPendingTasks(TENANT)).thenReturn(null);
        when(taskMapper.countTimeoutTasks(eq(TENANT), any(LocalDateTime.class))).thenReturn(null);
        when(taskMapper.countTransferredTasks(TENANT)).thenReturn(null);

        assertThat(adapter.countStartedInstances(TENANT, LocalDateTime.now(), LocalDateTime.now()))
                .isZero();
        assertThat(adapter.countInstancesByStatus(TENANT, "RUNNING")).isZero();
        assertThat(adapter.countSuspendedInstances(TENANT)).isZero();
        assertThat(adapter.avgCompletionSeconds(TENANT)).isZero();
        assertThat(adapter.countPendingTasks(TENANT)).isZero();
        assertThat(adapter.countTimeoutTasks(TENANT, LocalDateTime.now())).isZero();
        assertThat(adapter.countTransferredTasks(TENANT)).isZero();
    }

    @Test
    @DisplayName("状态分布兼容 Long 与 Integer 计数")
    void statusDistributionSupportsLongAndInteger() {
        Map<String, Object> running = new HashMap<>();
        running.put("status", "RUNNING");
        running.put("count", 8L);
        Map<String, Object> approved = new HashMap<>();
        approved.put("status", "APPROVED");
        approved.put("count", 45);
        when(processInstanceMapper.statusDistribution(TENANT)).thenReturn(List.of(running, approved));

        Map<String, Integer> distribution = adapter.instanceStatusDistribution(TENANT);

        assertThat(distribution).containsEntry("RUNNING", 8).containsEntry("APPROVED", 45);
    }

    @Test
    @DisplayName("趋势统计兼容 java.sql.Date 与 LocalDate 日期类型")
    void dateRangeSupportsSqlDateAndLocalDate() {
        LocalDate day1 = LocalDate.of(2026, 12, 23);
        LocalDate day2 = LocalDate.of(2026, 12, 24);
        Map<String, Object> sqlDateRow = new HashMap<>();
        sqlDateRow.put("date", java.sql.Date.valueOf(day1));
        sqlDateRow.put("count", 3L);
        Map<String, Object> localDateRow = new HashMap<>();
        localDateRow.put("date", day2);
        localDateRow.put("count", 4);
        when(processInstanceMapper.countStartedByDateRange(
                        eq(TENANT), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(sqlDateRow, localDateRow));

        Map<LocalDate, Integer> result = adapter.countStartedByDate(TENANT, LocalDateTime.now(), LocalDateTime.now());

        assertThat(result).containsEntry(day1, 3).containsEntry(day2, 4);
    }
}
