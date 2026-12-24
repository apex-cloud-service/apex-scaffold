package com.apex.scaffold.infrastructure.persistence.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.apex.scaffold.domain.log.UnifiedBusinessLogQueryPort;
import com.apex.scaffold.domain.log.UnifiedBusinessLogRecord;
import com.apex.scaffold.infrastructure.persistence.mapper.ApiCallLogMapper;
import com.apex.scaffold.infrastructure.persistence.mapper.LoginLogMapper;
import com.apex.scaffold.infrastructure.persistence.mapper.OperationLogMapper;
import com.apex.scaffold.infrastructure.persistence.po.ApiCallLogPO;
import com.apex.scaffold.infrastructure.persistence.po.LoginLogPO;
import com.apex.scaffold.infrastructure.persistence.po.OperationLogPO;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 统一业务日志查询端口实现的字段归一切换测试。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UnifiedBusinessLogQueryPortImpl 单元测试")
class UnifiedBusinessLogQueryPortImplTest {

    @Mock
    private LoginLogMapper loginLogMapper;

    @Mock
    private OperationLogMapper operationLogMapper;

    @Mock
    private ApiCallLogMapper apiCallLogMapper;

    @InjectMocks
    private UnifiedBusinessLogQueryPortImpl port;

    @Test
    @DisplayName("登录日志归一化：状态映射为登录成功/失败")
    void mapsLoginLogs() {
        LoginLogPO po = new LoginLogPO();
        po.setId(1L);
        po.setLoginTime(LocalDateTime.of(2026, 12, 24, 9, 0));
        po.setUsername("alice");
        po.setStatus(1);
        po.setIp("10.0.0.1");
        po.setBrowser("Chrome");
        po.setOs("macOS");
        po.setMessage("ok");
        when(loginLogMapper.selectList(any())).thenReturn(List.of(po));

        List<UnifiedBusinessLogRecord> records =
                port.findLoginLogs(LocalDateTime.now(), LocalDateTime.now(), "ali", 10);

        assertThat(records).hasSize(1);
        UnifiedBusinessLogRecord record = records.get(0);
        assertThat(record.getLogType()).isEqualTo(UnifiedBusinessLogQueryPort.LOG_TYPE_LOGIN);
        assertThat(record.getUsername()).isEqualTo("alice");
        assertThat(record.getModule()).isEqualTo("用户登录");
        assertThat(record.getOperation()).isEqualTo("登录成功");
        assertThat(record.getOperatingSystem()).isEqualTo("macOS");
    }

    @Test
    @DisplayName("操作日志归一化：保留模块、描述与错误信息")
    void mapsOperationLogs() {
        OperationLogPO po = new OperationLogPO();
        po.setId(2L);
        po.setCreateTime(LocalDateTime.of(2026, 12, 24, 9, 30));
        po.setUserName("bob");
        po.setModule("用户管理");
        po.setDescription("新增用户");
        po.setIp("10.0.0.2");
        po.setStatus(0);
        po.setErrorMsg(null);
        when(operationLogMapper.selectList(any())).thenReturn(List.of(po));

        List<UnifiedBusinessLogRecord> records =
                port.findOperationLogs(LocalDateTime.now(), LocalDateTime.now(), null, null, 10);

        assertThat(records).hasSize(1);
        UnifiedBusinessLogRecord record = records.get(0);
        assertThat(record.getLogType()).isEqualTo(UnifiedBusinessLogQueryPort.LOG_TYPE_OPERATION);
        assertThat(record.getModule()).isEqualTo("用户管理");
        assertThat(record.getOperation()).isEqualTo("新增用户");
        assertThat(record.getUsername()).isEqualTo("bob");
    }

    @Test
    @DisplayName("API 调用日志归一化：拼接方法与路径并保留耗时")
    void mapsApiCallLogs() {
        ApiCallLogPO po = new ApiCallLogPO();
        po.setId(3L);
        po.setCallTime(LocalDateTime.of(2026, 12, 24, 10, 0));
        po.setMethod("GET");
        po.setPath("/api/v1/users");
        po.setExecutionTime(120L);
        po.setStatus(0);
        when(apiCallLogMapper.selectList(any())).thenReturn(List.of(po));

        List<UnifiedBusinessLogRecord> records = port.findApiCallLogs(LocalDateTime.now(), LocalDateTime.now(), 10);

        assertThat(records).hasSize(1);
        UnifiedBusinessLogRecord record = records.get(0);
        assertThat(record.getLogType()).isEqualTo(UnifiedBusinessLogQueryPort.LOG_TYPE_API);
        assertThat(record.getOperation()).isEqualTo("GET /api/v1/users");
        assertThat(record.getDuration()).isEqualTo(120L);
        assertThat(record.getModule()).isEqualTo("API调用");
    }

    @Test
    @DisplayName("计数查询直接委托对应 Mapper")
    void delegatesCountQueries() {
        when(loginLogMapper.selectCount(any())).thenReturn(1L);
        when(operationLogMapper.selectCount(any())).thenReturn(2L);
        when(apiCallLogMapper.selectCount(any())).thenReturn(3L);
        LocalDateTime now = LocalDateTime.now();

        assertThat(port.countLoginLogs(now, now)).isEqualTo(1L);
        assertThat(port.countOperationLogs(now, now)).isEqualTo(2L);
        assertThat(port.countApiCallLogs(now, now)).isEqualTo(3L);
    }
}
