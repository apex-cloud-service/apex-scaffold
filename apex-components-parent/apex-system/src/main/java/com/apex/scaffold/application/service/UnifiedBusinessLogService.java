package com.apex.scaffold.application.service;

import com.apex.scaffold.application.dto.log.UnifiedBusinessLogDTO;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.domain.log.UnifiedBusinessLogQueryPort;
import com.apex.scaffold.domain.log.UnifiedBusinessLogRecord;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 业务日志统一查询服务
 *
 * <p>整合多个业务日志源，提供统一查询接口。
 *
 * @author Apex Team
 * @since 1.3.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UnifiedBusinessLogService {

    private static final int DEFAULT_CAPACITY = 16;

    /** 统一业务日志只读查询端口，隔离持久化 Mapper。 */
    private final UnifiedBusinessLogQueryPort unifiedBusinessLogQueryPort;

    /**
     * 统一查询业务日志
     *
     * <p>订阅时在 {@link BlockingIoSchedulers#jdbc()} 执行同步查询和结果聚合，
     * 避免占用请求线程；查询失败沿用空分页降级。
     *
     * @param logType   日志类型（login/operation/api，null表示全部）
     * @param startTime 开始时间
     * @param endTime   结束时间
     * @param username  用户名（可选）
     * @param module    模块名（可选）
     * @param pageNum   页码
     * @param pageSize  每页大小
     * @return 日志分页数据
     */
    public Mono<PageResponse<UnifiedBusinessLogDTO>> queryLogs(
            String logType,
            LocalDateTime startTime,
            LocalDateTime endTime,
            String username,
            String module,
            int pageNum,
            int pageSize) {

        return Mono.fromCallable(() -> {
                    List<UnifiedBusinessLogRecord> allLogs = new ArrayList<>(DEFAULT_CAPACITY);

                    if (logType == null || UnifiedBusinessLogQueryPort.LOG_TYPE_LOGIN.equals(logType)) {
                        allLogs.addAll(
                                unifiedBusinessLogQueryPort.findLoginLogs(startTime, endTime, username, pageSize));
                    }

                    if (logType == null || UnifiedBusinessLogQueryPort.LOG_TYPE_OPERATION.equals(logType)) {
                        allLogs.addAll(unifiedBusinessLogQueryPort.findOperationLogs(
                                startTime, endTime, username, module, pageSize));
                    }

                    if (logType == null || UnifiedBusinessLogQueryPort.LOG_TYPE_API.equals(logType)) {
                        allLogs.addAll(unifiedBusinessLogQueryPort.findApiCallLogs(startTime, endTime, pageSize));
                    }

                    // 按时间倒序排序
                    allLogs.sort(Comparator.comparing(UnifiedBusinessLogRecord::getTimestamp)
                            .reversed());

                    int start = (pageNum - 1) * pageSize;
                    int end = Math.min(start + pageSize, allLogs.size());
                    List<UnifiedBusinessLogDTO> pagedLogs = start < allLogs.size()
                            ? allLogs.subList(start, end).stream()
                                    .map(UnifiedBusinessLogService::toDto)
                                    .collect(Collectors.toList())
                            : new ArrayList<>(DEFAULT_CAPACITY);

                    return PageResponse.of(pagedLogs, (long) allLogs.size(), pageNum, pageSize);
                })
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .doOnError(e -> log.error("Query unified business logs failed", e))
                .onErrorReturn(PageResponse.of(new ArrayList<>(DEFAULT_CAPACITY), 0L, pageNum, pageSize));
    }

    /**
     * 统计业务日志数量
     *
     * <p>订阅时将同步统计隔离至 {@link BlockingIoSchedulers#jdbc()}，
     * 保持按日志类型累加及异常返回零的既有语义。
     *
     * @param logType   日志类型
     * @param startTime 开始时间
     * @param endTime   结束时间
     * @return 日志数量
     */
    public Mono<Long> countLogs(String logType, LocalDateTime startTime, LocalDateTime endTime) {

        return Mono.fromCallable(() -> {
                    long total = 0;

                    if (logType == null || UnifiedBusinessLogQueryPort.LOG_TYPE_LOGIN.equals(logType)) {
                        total += unifiedBusinessLogQueryPort.countLoginLogs(startTime, endTime);
                    }

                    if (logType == null || UnifiedBusinessLogQueryPort.LOG_TYPE_OPERATION.equals(logType)) {
                        total += unifiedBusinessLogQueryPort.countOperationLogs(startTime, endTime);
                    }

                    if (logType == null || UnifiedBusinessLogQueryPort.LOG_TYPE_API.equals(logType)) {
                        total += unifiedBusinessLogQueryPort.countApiCallLogs(startTime, endTime);
                    }

                    return total;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .doOnError(e -> log.error("Count unified business logs failed", e))
                .onErrorReturn(0L);
    }

    /**
     * 将领域只读记录转换为统一业务日志 DTO。
     *
     * @param record 只读记录
     * @return 统一业务日志 DTO
     */
    private static UnifiedBusinessLogDTO toDto(UnifiedBusinessLogRecord record) {
        return UnifiedBusinessLogDTO.builder()
                .id(record.getId())
                .logType(record.getLogType())
                .timestamp(record.getTimestamp())
                .username(record.getUsername())
                .module(record.getModule())
                .operation(record.getOperation())
                .ipAddress(record.getIpAddress())
                .browser(record.getBrowser())
                .operatingSystem(record.getOperatingSystem())
                .message(record.getMessage())
                .duration(record.getDuration())
                .status(record.getStatus())
                .build();
    }
}
