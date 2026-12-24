package com.apex.scaffold.infrastructure.persistence.repository;

import com.apex.scaffold.domain.log.UnifiedBusinessLogQueryPort;
import com.apex.scaffold.domain.log.UnifiedBusinessLogRecord;
import com.apex.scaffold.infrastructure.persistence.mapper.ApiCallLogMapper;
import com.apex.scaffold.infrastructure.persistence.mapper.LoginLogMapper;
import com.apex.scaffold.infrastructure.persistence.mapper.OperationLogMapper;
import com.apex.scaffold.infrastructure.persistence.po.ApiCallLogPO;
import com.apex.scaffold.infrastructure.persistence.po.LoginLogPO;
import com.apex.scaffold.infrastructure.persistence.po.OperationLogPO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * {@link UnifiedBusinessLogQueryPort} 的 MyBatis-Plus 实现（基础设施层）。
 *
 * <p>分别查询登录日志、操作日志与 API 调用日志表，并将持久化对象归一化为
 * {@link UnifiedBusinessLogRecord}。本实现为同步调用，由应用层在 JDBC 调度器内执行。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Repository
@RequiredArgsConstructor
public class UnifiedBusinessLogQueryPortImpl implements UnifiedBusinessLogQueryPort {

    /** 登录日志 Mapper。 */
    private final LoginLogMapper loginLogMapper;

    /** 操作日志 Mapper。 */
    private final OperationLogMapper operationLogMapper;

    /** API 调用日志 Mapper。 */
    private final ApiCallLogMapper apiCallLogMapper;

    /** {@inheritDoc} */
    @Override
    public List<UnifiedBusinessLogRecord> findLoginLogs(
            LocalDateTime startTime, LocalDateTime endTime, String username, int limit) {
        LambdaQueryWrapper<LoginLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(LoginLogPO::getLoginTime, startTime)
                .le(LoginLogPO::getLoginTime, endTime)
                .orderByDesc(LoginLogPO::getLoginTime)
                .last("LIMIT " + limit);

        if (username != null && !username.isEmpty()) {
            wrapper.like(LoginLogPO::getUsername, username);
        }

        List<LoginLogPO> logs = loginLogMapper.selectList(wrapper);

        return logs.stream()
                .map(log -> UnifiedBusinessLogRecord.builder()
                        .id(log.getId().toString())
                        .logType(LOG_TYPE_LOGIN)
                        .timestamp(log.getLoginTime())
                        .username(log.getUsername())
                        .module("用户登录")
                        .operation(Integer.valueOf(1).equals(log.getStatus()) ? "登录成功" : "登录失败")
                        .ipAddress(log.getIp())
                        .browser(log.getBrowser())
                        .operatingSystem(log.getOs())
                        .message(log.getMessage())
                        .build())
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    public List<UnifiedBusinessLogRecord> findOperationLogs(
            LocalDateTime startTime, LocalDateTime endTime, String username, String module, int limit) {
        LambdaQueryWrapper<OperationLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(OperationLogPO::getCreateTime, startTime)
                .le(OperationLogPO::getCreateTime, endTime)
                .orderByDesc(OperationLogPO::getCreateTime)
                .last("LIMIT " + limit);

        if (username != null && !username.isEmpty()) {
            wrapper.like(OperationLogPO::getUserName, username);
        }

        if (module != null && !module.isEmpty()) {
            wrapper.like(OperationLogPO::getModule, module);
        }

        List<OperationLogPO> logs = operationLogMapper.selectList(wrapper);

        return logs.stream()
                .map(log -> UnifiedBusinessLogRecord.builder()
                        .id(log.getId().toString())
                        .logType(LOG_TYPE_OPERATION)
                        .timestamp(log.getCreateTime())
                        .username(log.getUserName())
                        .module(log.getModule())
                        .operation(log.getDescription())
                        .ipAddress(log.getIp())
                        .duration(null)
                        .status(log.getStatus())
                        .message(log.getErrorMsg())
                        .build())
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    public List<UnifiedBusinessLogRecord> findApiCallLogs(LocalDateTime startTime, LocalDateTime endTime, int limit) {
        LambdaQueryWrapper<ApiCallLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(ApiCallLogPO::getCallTime, startTime)
                .le(ApiCallLogPO::getCallTime, endTime)
                .orderByDesc(ApiCallLogPO::getCallTime)
                .last("LIMIT " + limit);

        List<ApiCallLogPO> logs = apiCallLogMapper.selectList(wrapper);

        return logs.stream()
                .map(log -> UnifiedBusinessLogRecord.builder()
                        .id(log.getId().toString())
                        .logType(LOG_TYPE_API)
                        .timestamp(log.getCallTime())
                        .username("")
                        .module("API调用")
                        .operation(log.getMethod() + " " + log.getPath())
                        .ipAddress("")
                        .duration(log.getExecutionTime())
                        .status(log.getStatus())
                        .message(log.getErrorMsg())
                        .build())
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    public long countLoginLogs(LocalDateTime startTime, LocalDateTime endTime) {
        LambdaQueryWrapper<LoginLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(LoginLogPO::getLoginTime, startTime).le(LoginLogPO::getLoginTime, endTime);
        return loginLogMapper.selectCount(wrapper);
    }

    /** {@inheritDoc} */
    @Override
    public long countOperationLogs(LocalDateTime startTime, LocalDateTime endTime) {
        LambdaQueryWrapper<OperationLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(OperationLogPO::getCreateTime, startTime).le(OperationLogPO::getCreateTime, endTime);
        return operationLogMapper.selectCount(wrapper);
    }

    /** {@inheritDoc} */
    @Override
    public long countApiCallLogs(LocalDateTime startTime, LocalDateTime endTime) {
        LambdaQueryWrapper<ApiCallLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(ApiCallLogPO::getCallTime, startTime).le(ApiCallLogPO::getCallTime, endTime);
        return apiCallLogMapper.selectCount(wrapper);
    }
}
