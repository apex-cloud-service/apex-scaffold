package com.apex.scaffold.workflow.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.workflow.application.dto.WorkflowStatisticsDTO;
import com.apex.scaffold.workflow.application.dto.WorkflowTrendDTO;
import com.apex.scaffold.workflow.application.query.WorkflowStatisticsService;
import com.apex.scaffold.workflow.domain.query.WorkflowStatisticsPort;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.util.context.Context;

/**
 * {@link WorkflowStatisticsService} 单元测试
 *
 * <p>测试工作流统计服务的核心功能：统计概览和趋势分析
 *
 * @author Apex Team
 * @version 1.1.0
 * @since 1.3.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WorkflowStatisticsService 单元测试")
class WorkflowStatisticsServiceTest {

    /** 测试租户。 */
    private static final String TENANT = "tenant-a";

    /** 可信租户上下文。 */
    private static final Context TENANT_CONTEXT = Context.of(TenantContext.REACTOR_CONTEXT_KEY, TENANT);

    @Mock
    private WorkflowStatisticsPort statisticsPort;

    private WorkflowStatisticsService statisticsService;

    @BeforeEach
    void setUp() {
        statisticsService = new WorkflowStatisticsService(statisticsPort);
    }

    @Test
    @DisplayName("getStatistics - 成功返回统计概览数据")
    void testGetStatistics_Success() {
        when(statisticsPort.countStartedInstances(eq(TENANT), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(15);
        when(statisticsPort.countInstancesByStatus(TENANT, "RUNNING")).thenReturn(8);
        when(statisticsPort.countSuspendedInstances(TENANT)).thenReturn(2);
        when(statisticsPort.countPendingTasks(TENANT)).thenReturn(23);
        when(statisticsPort.countTimeoutTasks(eq(TENANT), any(LocalDateTime.class)))
                .thenReturn(4);
        when(statisticsPort.countTransferredTasks(TENANT)).thenReturn(6);
        when(statisticsPort.avgCompletionSeconds(TENANT)).thenReturn(7200L);
        when(statisticsPort.instanceStatusDistribution(TENANT))
                .thenReturn(Map.of("RUNNING", 8, "APPROVED", 45, "REJECTED", 3));

        Mono<WorkflowStatisticsDTO> result = statisticsService.getStatistics().contextWrite(TENANT_CONTEXT);

        StepVerifier.create(result)
                .assertNext(dto -> {
                    assertThat(dto.getTodayStarted()).isEqualTo(15);
                    assertThat(dto.getRunningTotal()).isEqualTo(8);
                    assertThat(dto.getPendingTaskTotal()).isEqualTo(23);
                    assertThat(dto.getSuspendedCount()).isEqualTo(2);
                    assertThat(dto.getTimeoutCount()).isEqualTo(4);
                    assertThat(dto.getTransferredCount()).isEqualTo(6);
                    assertThat(dto.getAvgCompletionSeconds()).isEqualTo(7200L);
                    assertThat(dto.getStatusDistribution()).hasSize(3);
                    assertThat(dto.getStatusDistribution().get("RUNNING")).isEqualTo(8);
                    assertThat(dto.getStatusDistribution().get("APPROVED")).isEqualTo(45);
                    assertThat(dto.getStatusDistribution().get("REJECTED")).isEqualTo(3);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("getStatistics - 无租户上下文时失败且不查询数据库")
    void testGetStatistics_MissingTenantFails() {
        StepVerifier.create(statisticsService.getStatistics())
                .expectErrorSatisfies(error -> assertThat(error).hasMessageContaining("缺少有效租户上下文"))
                .verify();

        verifyNoInteractions(statisticsPort);
    }

    @Test
    @DisplayName("getStatistics - 无数据时返回默认值")
    void testGetStatistics_NoData() {
        when(statisticsPort.countStartedInstances(eq(TENANT), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(0);
        when(statisticsPort.countInstancesByStatus(TENANT, "RUNNING")).thenReturn(0);
        when(statisticsPort.countSuspendedInstances(TENANT)).thenReturn(0);
        when(statisticsPort.countPendingTasks(TENANT)).thenReturn(0);
        when(statisticsPort.countTimeoutTasks(eq(TENANT), any(LocalDateTime.class)))
                .thenReturn(0);
        when(statisticsPort.countTransferredTasks(TENANT)).thenReturn(0);
        when(statisticsPort.avgCompletionSeconds(TENANT)).thenReturn(0L);
        when(statisticsPort.instanceStatusDistribution(TENANT)).thenReturn(Map.of());

        Mono<WorkflowStatisticsDTO> result = statisticsService.getStatistics().contextWrite(TENANT_CONTEXT);

        StepVerifier.create(result)
                .assertNext(dto -> {
                    assertThat(dto.getTodayStarted()).isZero();
                    assertThat(dto.getRunningTotal()).isZero();
                    assertThat(dto.getPendingTaskTotal()).isZero();
                    assertThat(dto.getAvgCompletionSeconds()).isZero();
                    assertThat(dto.getStatusDistribution()).isEmpty();
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("getTrend - 7天趋势数据")
    void testGetTrend_7Days() {
        when(statisticsPort.countStartedByDate(eq(TENANT), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    LocalDate date = ((LocalDateTime) invocation.getArgument(1)).toLocalDate();
                    int daysAgo = (int) ChronoUnit.DAYS.between(date, LocalDate.now());
                    return Map.of(date, 5 + daysAgo);
                });
        when(statisticsPort.countCompletedByDate(eq(TENANT), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    LocalDate date = ((LocalDateTime) invocation.getArgument(1)).toLocalDate();
                    int daysAgo = (int) ChronoUnit.DAYS.between(date, LocalDate.now());
                    return Map.of(date, 4 + daysAgo);
                });

        Mono<WorkflowTrendDTO> result = statisticsService.getTrend(7).contextWrite(TENANT_CONTEXT);

        StepVerifier.create(result)
                .assertNext(dto -> {
                    assertThat(dto.getDates()).hasSize(7);
                    assertThat(dto.getStarted()).hasSize(7);
                    assertThat(dto.getCompleted()).hasSize(7);
                    assertThat(dto.getDates().get(0)).matches("\\d{4}-\\d{2}-\\d{2}");
                    assertThat(dto.getStarted().get(0)).isEqualTo(11);
                    assertThat(dto.getStarted().get(6)).isEqualTo(5);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("getTrend - 30天趋势数据")
    void testGetTrend_30Days() {
        when(statisticsPort.countStartedByDate(eq(TENANT), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    LocalDate date = ((LocalDateTime) invocation.getArgument(1)).toLocalDate();
                    return Map.of(date, 10);
                });
        when(statisticsPort.countCompletedByDate(eq(TENANT), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    LocalDate date = ((LocalDateTime) invocation.getArgument(1)).toLocalDate();
                    return Map.of(date, 9);
                });

        Mono<WorkflowTrendDTO> result = statisticsService.getTrend(30).contextWrite(TENANT_CONTEXT);

        StepVerifier.create(result)
                .assertNext(dto -> {
                    assertThat(dto.getDates()).hasSize(30);
                    assertThat(dto.getStarted()).hasSize(30);
                    assertThat(dto.getCompleted()).hasSize(30);
                    assertThat(dto.getStarted()).allMatch(count -> count == 10);
                    assertThat(dto.getCompleted()).allMatch(count -> count == 9);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("getTrend - 部分日期无数据时填充0")
    void testGetTrend_PartialData() {
        LocalDate today = LocalDate.now();
        when(statisticsPort.countStartedByDate(eq(TENANT), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    LocalDate date = ((LocalDateTime) invocation.getArgument(1)).toLocalDate();
                    long daysAgo = ChronoUnit.DAYS.between(date, today);
                    if (daysAgo == 6) {
                        return Map.of(date, 5);
                    }
                    if (daysAgo == 4) {
                        return Map.of(date, 8);
                    }
                    if (daysAgo == 2) {
                        return Map.of(date, 12);
                    }
                    return Map.of();
                });
        when(statisticsPort.countCompletedByDate(eq(TENANT), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Map.of());

        Mono<WorkflowTrendDTO> result = statisticsService.getTrend(7).contextWrite(TENANT_CONTEXT);

        StepVerifier.create(result)
                .assertNext(dto -> {
                    assertThat(dto.getDates()).hasSize(7);
                    assertThat(dto.getStarted()).hasSize(7);
                    assertThat(dto.getCompleted()).hasSize(7);
                    assertThat(dto.getStarted().get(0)).isEqualTo(5);
                    assertThat(dto.getStarted().get(1)).isZero();
                    assertThat(dto.getStarted().get(2)).isEqualTo(8);
                })
                .verifyComplete();
    }
}
