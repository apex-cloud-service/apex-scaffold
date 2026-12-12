package com.apex.scaffold.officeservice.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.office.domain.calendar.CalendarEvent;
import com.apex.scaffold.office.domain.calendar.CalendarEventType;
import com.apex.scaffold.office.infrastructure.config.AuditFieldFillHandler;
import com.apex.scaffold.office.infrastructure.converter.CalendarEventConverter;
import com.apex.scaffold.office.infrastructure.mapper.CalendarEventMapper;
import com.apex.scaffold.office.infrastructure.repository.CalendarEventRepositoryImpl;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import reactor.test.StepVerifier;

/**
 * 以真实日历表和 Mapper 验证租户谓词，不安装会为 SQL 追加租户条件的测试插件。
 *
 * @author Apex Team
 * @since 1.3.2
 */
class CalendarTenantRangeTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final LocalDateTime END = START.plusHours(1);

    @Test
    void returnsOnlyTheSubscribersOverlappingEventsInStartOrder() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        try (var keepAlive = source.getConnection()) {
            new ResourceDatabasePopulator(new ClassPathResource("db/basic-schema.sql")).execute(source);
            var jdbc = new JdbcTemplate(source);
            insert(jdbc, 1, 41, START.plusMinutes(10), END.plusMinutes(1), "CONFIRMED", 0);
            insert(jdbc, 2, 41, START.minusMinutes(5), END.plusMinutes(5), "CANCELLED", 0);
            insert(jdbc, 3, 42, START.minusMinutes(7), END.plusMinutes(7), "CONFIRMED", 0);
            insert(jdbc, 4, 42, START.minusMinutes(3), START.plusMinutes(3), "CONFIRMED", 0);
            insert(jdbc, 5, 41, START, END, "CONFIRMED", 1);
            insert(jdbc, 6, 41, START.minusHours(1), START, "CONFIRMED", 0);
            insert(jdbc, 7, 41, END, END.plusHours(1), "CONFIRMED", 0);
            var repository = repository(source);
            var query = repository.findByTimeRange(START, END);
            StepVerifier.create(query.contextWrite(TenantContext.withTenant("41")))
                    .assertNext(rows ->
                            assertThat(rows).extracting(CalendarEvent::getId).containsExactly(2L, 1L))
                    .verifyComplete();
            StepVerifier.create(query.contextWrite(TenantContext.withTenant("42")))
                    .assertNext(rows ->
                            assertThat(rows).extracting(CalendarEvent::getId).containsExactly(3L, 4L))
                    .verifyComplete();
            StepVerifier.create(query.contextWrite(TenantContext.withTenant("43")))
                    .assertNext(rows -> assertThat(rows).isEmpty())
                    .verifyComplete();
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "default", "041", "+41", "41 ", "４１", "9223372036854775808"})
    void unusableScopeDoesNotReachJdbcEvenWithThreadLocal(String code) {
        var mapper = mock(CalendarEventMapper.class);
        var converter = mock(CalendarEventConverter.class);
        var repository = new CalendarEventRepositoryImpl(mapper, converter, mock(BlockingIoSchedulers.class));
        TenantContext.setTenantId("41");
        try {
            var query = repository.findByTimeRange(START, END);
            StepVerifier.create(
                            code == null
                                    ? query
                                    : query.contextWrite(ctx -> ctx.put(TenantContext.REACTOR_CONTEXT_KEY, code)))
                    .expectErrorSatisfies(error -> assertThat(error)
                            .isInstanceOfSatisfying(
                                    BusinessException.class,
                                    e -> assertThat(e.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                    .verify();
            verifyNoInteractions(mapper, converter);
        } finally {
            TenantContext.clear();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"42", "041"})
    void sharedWriterRejectsDifferentOrLossyScope(String code) {
        var mapper = mock(CalendarEventMapper.class);
        var converter = mock(CalendarEventConverter.class);
        var repository = new CalendarEventRepositoryImpl(mapper, converter, mock(BlockingIoSchedulers.class));
        var row = CalendarEvent.builder().tenantId(41L).build();
        StepVerifier.create(repository.save(row).contextWrite(TenantContext.withTenant(code)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                ex -> assertThat(ex.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                .verify();
        verifyNoInteractions(mapper, converter);
    }

    @Test
    void sharedWriterPersistsCalendarEventForMatchingScope() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        try (var keepAlive = source.getConnection()) {
            new ResourceDatabasePopulator(new ClassPathResource("db/basic-schema.sql")).execute(source);
            var jdbc = new JdbcTemplate(source);
            var booking = CalendarEvent.builder()
                    .tenantId(41L)
                    .platform("internal")
                    .platformEventId("booking-fixture")
                    .title("booking")
                    .eventType(CalendarEventType.MEETING)
                    .organizerId("user")
                    .organizerName("fixture")
                    .startTime(START)
                    .endTime(END)
                    .meetingRoomId("room-1")
                    .status("CONFIRMED")
                    .build();
            StepVerifier.create(repository(source).save(booking).contextWrite(TenantContext.withTenant("41")))
                    .assertNext(saved -> {
                        assertThat(saved.getTenantId()).isEqualTo(41L);
                        assertThat(saved.getMeetingRoomId()).isEqualTo("room-1");
                        assertThat(jdbc.queryForObject(
                                        "SELECT tenant_id FROM office_calendar_event WHERE id = ?",
                                        Long.class,
                                        saved.getId()))
                                .isEqualTo(41L);
                    })
                    .verifyComplete();
        }
    }

    private static CalendarEventRepositoryImpl repository(DriverManagerDataSource source) throws Exception {
        var factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setGlobalConfig(GlobalConfigUtils.defaults().setMetaObjectHandler(new AuditFieldFillHandler()));
        var sessions = factory.getObject();
        sessions.getConfiguration().addMapper(CalendarEventMapper.class);
        return new CalendarEventRepositoryImpl(
                new SqlSessionTemplate(sessions).getMapper(CalendarEventMapper.class),
                Mappers.getMapper(CalendarEventConverter.class),
                mock(BlockingIoSchedulers.class));
    }

    private static void insert(
            JdbcTemplate jdbc,
            long id,
            long tenant,
            LocalDateTime start,
            LocalDateTime end,
            String status,
            int deleted) {
        jdbc.update("""
                INSERT INTO office_calendar_event (id, tenant_id, platform, platform_event_id, title, event_type,
                    organizer_id, organizer_name, start_time, end_time, status, deleted)
                VALUES (?, ?, 'feishu', ?, 'fixture', 'MEETING', 'user', 'fixture', ?, ?, ?, ?)
                """, id, tenant, "event-" + id, start, end, status, deleted);
    }
}
