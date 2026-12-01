package com.apex.scaffold.application.dto.log;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.interfaces.dto.monitor.MonitorBusinessResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 验证业务时间和绝对瞬间的 JSON 表示，同时锁定旧字段格式。 */
class DatetimeResponseContractTest {

    private final ObjectMapper mapper =
            new ObjectMapper().findAndRegisterModules().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    void runtimeLogPreservesOldFormatAndMilliseconds() {
        var log = RuntimeLogDTO.builder().timestamp("2026-12-01 00:00:00.123").build();
        var json = mapper.valueToTree(log);

        assertThat(json.path("timestamp").asText()).isEqualTo("2026-12-01 00:00:00.123");
        assertThat(json.path("datetime").asText()).isEqualTo("2026-12-01T00:00:00.123");
        assertThat(mapper.valueToTree(new RuntimeLogDTO()).path("datetime").isNull())
                .isTrue();
    }

    @Test
    void businessLogPreservesLocalTimeWithoutAddingAnOffset() {
        var time = LocalDateTime.parse("2026-12-01T00:00:00.123456");
        var json = mapper.valueToTree(
                UnifiedBusinessLogDTO.builder().timestamp(time).build());

        assertThat(json.path("timestamp").asText()).isEqualTo("2026-12-01T00:00:00.123456");
        assertThat(json.path("datetime").asText()).isEqualTo("2026-12-01T00:00:00.123456");
    }

    @Test
    void monitorUsesTheSameSampledInstantAndPreservesEpochMilliseconds() {
        var time = Instant.parse("2026-11-30T16:00:00.123Z");
        var json = mapper.valueToTree(new MonitorBusinessResponse(time.toEpochMilli(), List.of(), List.of()));

        assertThat(json.path("timestamp").asLong()).isEqualTo(time.toEpochMilli());
        assertThat(json.path("datetime").asText()).isEqualTo("2026-11-30T16:00:00.123Z");
    }
}
