package com.apex.scaffold.domain.log;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一业务日志只读记录。
 *
 * <p>承载登录日志、操作日志与 API 调用日志归一化后的只读字段，
 * 供应用层汇总排序并转换为对外 DTO，隔离持久化对象。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnifiedBusinessLogRecord {

    /** 日志主键文本。 */
    private String id;

    /** 日志类型：{@code login}/{@code operation}/{@code api}。 */
    private String logType;

    /** 日志发生时间。 */
    private LocalDateTime timestamp;

    /** 操作人账号。 */
    private String username;

    /** 所属模块。 */
    private String module;

    /** 操作描述。 */
    private String operation;

    /** 客户端 IP 地址。 */
    private String ipAddress;

    /** 浏览器信息。 */
    private String browser;

    /** 操作系统信息。 */
    private String operatingSystem;

    /** 消息或错误信息。 */
    private String message;

    /** 执行耗时（毫秒）。 */
    private Long duration;

    /** 执行状态。 */
    private Integer status;
}
