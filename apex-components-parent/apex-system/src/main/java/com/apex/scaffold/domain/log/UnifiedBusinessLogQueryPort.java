package com.apex.scaffold.domain.log;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 统一业务日志只读查询端口。
 *
 * <p>为统一业务日志查询服务提供登录日志、操作日志与 API 调用日志的只读查询能力，
 * 应用层不直接依赖持久化 Mapper/PO。所有方法均为同步调用，调度隔离由应用层负责。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public interface UnifiedBusinessLogQueryPort {

    /** 登录日志类型。 */
    String LOG_TYPE_LOGIN = "login";

    /** 操作日志类型。 */
    String LOG_TYPE_OPERATION = "operation";

    /** API 调用日志类型。 */
    String LOG_TYPE_API = "api";

    /**
     * 查询时间区间内的登录日志。
     *
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param username 用户名（可选，模糊匹配）
     * @param limit 最大返回条数
     * @return 登录日志记录，按登录时间倒序
     */
    List<UnifiedBusinessLogRecord> findLoginLogs(
            LocalDateTime startTime, LocalDateTime endTime, String username, int limit);

    /**
     * 查询时间区间内的操作日志。
     *
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param username 用户名（可选，模糊匹配）
     * @param module 模块名（可选，模糊匹配）
     * @param limit 最大返回条数
     * @return 操作日志记录，按创建时间倒序
     */
    List<UnifiedBusinessLogRecord> findOperationLogs(
            LocalDateTime startTime, LocalDateTime endTime, String username, String module, int limit);

    /**
     * 查询时间区间内的 API 调用日志。
     *
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param limit 最大返回条数
     * @return API 调用日志记录，按调用时间倒序
     */
    List<UnifiedBusinessLogRecord> findApiCallLogs(LocalDateTime startTime, LocalDateTime endTime, int limit);

    /**
     * 统计时间区间内的登录日志数量。
     *
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 登录日志数量
     */
    long countLoginLogs(LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 统计时间区间内的操作日志数量。
     *
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 操作日志数量
     */
    long countOperationLogs(LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 统计时间区间内的 API 调用日志数量。
     *
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return API 调用日志数量
     */
    long countApiCallLogs(LocalDateTime startTime, LocalDateTime endTime);
}
