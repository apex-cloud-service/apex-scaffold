package com.apex.scaffold.officeservice.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import java.util.List;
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
 * <p>日历表的租户谓词是 Reactor Context 中的可信租户编码与 {@code tenant_code} 的精确等值比较：
 * 历史数值列 {@code tenant_id} 不参与查询，未绑定租户编码的行对任何租户都不可见。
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
            insert(jdbc, 1, "41", START.plusMinutes(10), END.plusMinutes(1), "CONFIRMED", 0);
            insert(jdbc, 2, "41", START.minusMinutes(5), END.plusMinutes(5), "CANCELLED", 0);
            insert(jdbc, 3, "041", START.minusMinutes(7), END.plusMinutes(7), "CONFIRMED", 0);
            insert(jdbc, 4, "041", START.minusMinutes(3), START.plusMinutes(3), "CONFIRMED", 0);
            insert(jdbc, 5, "41", START, END, "CONFIRMED", 1);
            insert(jdbc, 6, "41", START.minusHours(1), START, "CONFIRMED", 0);
            insert(jdbc, 7, "41", END, END.plusHours(1), "CONFIRMED", 0);
            insert(jdbc, 8, "default", START, END, "CONFIRMED", 0);
            // 历史数值租户行：未绑定租户编码，数字与租户 41 相同也不可见。
            insertLegacy(jdbc, 9, 41L, START, END, "CONFIRMED", 0);
            var repository = repository(source);
            var query = repository.findByTimeRange(START, END);
            StepVerifier.create(query.contextWrite(TenantContext.withTenant("41")))
                    .assertNext(rows ->
                            assertThat(rows).extracting(CalendarEvent::getId).containsExactly(2L, 1L))
                    .verifyComplete();
            // 前导零是另一个租户编码，不折叠成数值 41。
            StepVerifier.create(query.contextWrite(TenantContext.withTenant("041")))
                    .assertNext(rows ->
                            assertThat(rows).extracting(CalendarEvent::getId).containsExactly(3L, 4L))
                    .verifyComplete();
            StepVerifier.create(query.contextWrite(TenantContext.withTenant("default")))
                    .assertNext(rows ->
                            assertThat(rows).extracting(CalendarEvent::getId).containsExactly(8L))
                    .verifyComplete();
            StepVerifier.create(query.contextWrite(TenantContext.withTenant("43")))
                    .assertNext(rows -> assertThat(rows).isEmpty())
                    .verifyComplete();
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "+41", "41 ", "４１", "a.b", "bad code"})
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

    @Test
    void overlongScopeDoesNotReachJdbc() {
        var mapper = mock(CalendarEventMapper.class);
        var repository = new CalendarEventRepositoryImpl(
                mapper, mock(CalendarEventConverter.class), mock(BlockingIoSchedulers.class));

        StepVerifier.create(repository
                        .findByTimeRange(START, END)
                        .contextWrite(ctx -> ctx.put(TenantContext.REACTOR_CONTEXT_KEY, "a".repeat(65))))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                e -> assertThat(e.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                .verify();
        // 数值类型的上下文值不是租户编码。
        StepVerifier.create(repository
                        .findByTimeRange(START, END)
                        .contextWrite(ctx -> ctx.put(TenantContext.REACTOR_CONTEXT_KEY, 41L)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                e -> assertThat(e.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                .verify();
        verifyNoInteractions(mapper);
    }

    @ParameterizedTest
    @ValueSource(strings = {"default", "041", "Acme_01", "9223372036854775808"})
    void nonNumericScopeIsPassedToJdbcAsIs(String code) {
        var mapper = mock(CalendarEventMapper.class);
        var repository = new CalendarEventRepositoryImpl(
                mapper, mock(CalendarEventConverter.class), mock(BlockingIoSchedulers.class));
        when(mapper.selectByTimeRange(code, START, END)).thenReturn(List.of());

        StepVerifier.create(repository.findByTimeRange(START, END).contextWrite(TenantContext.withTenant(code)))
                .assertNext(rows -> assertThat(rows).isEmpty())
                .verifyComplete();

        verify(mapper).selectByTimeRange(code, START, END);
    }

    @ParameterizedTest
    @ValueSource(strings = {"42", "041", "default"})
    void sharedWriterRejectsDifferentScope(String code) {
        var mapper = mock(CalendarEventMapper.class);
        var converter = mock(CalendarEventConverter.class);
        var repository = new CalendarEventRepositoryImpl(mapper, converter, mock(BlockingIoSchedulers.class));
        var row = CalendarEvent.builder().tenantCode("41").build();
        StepVerifier.create(repository.save(row).contextWrite(TenantContext.withTenant(code)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                ex -> assertThat(ex.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                .verify();
        verifyNoInteractions(mapper, converter);
    }

    @Test
    void sharedWriterRejectsRowsWithoutTenantCodeEvenWhenLegacyDigitsMatch() {
        var mapper = mock(CalendarEventMapper.class);
        var converter = mock(CalendarEventConverter.class);
        var repository = new CalendarEventRepositoryImpl(mapper, converter, mock(BlockingIoSchedulers.class));
        var legacy = CalendarEvent.builder().tenantId(41L).build();
        var unbound = CalendarEvent.builder().build();

        for (var row : List.of(legacy, unbound)) {
            StepVerifier.create(repository.save(row).contextWrite(TenantContext.withTenant("41")))
                    .expectErrorSatisfies(error -> assertThat(error)
                            .isInstanceOfSatisfying(
                                    BusinessException.class,
                                    ex -> assertThat(ex.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                    .verify();
            StepVerifier.create(repository.update(row).contextWrite(TenantContext.withTenant("41")))
                    .expectErrorSatisfies(error -> assertThat(error)
                            .isInstanceOfSatisfying(
                                    BusinessException.class,
                                    ex -> assertThat(ex.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                    .verify();
        }
        verifyNoInteractions(mapper, converter);
    }

    @ParameterizedTest
    @ValueSource(strings = {"41", "default", "Acme_01"})
    void sharedWriterPersistsCalendarEventForMatchingScope(String tenant) throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        try (var keepAlive = source.getConnection()) {
            new ResourceDatabasePopulator(new ClassPathResource("db/basic-schema.sql")).execute(source);
            var jdbc = new JdbcTemplate(source);
            var booking = CalendarEvent.builder()
                    .tenantCode(tenant)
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
            StepVerifier.create(repository(source).save(booking).contextWrite(TenantContext.withTenant(tenant)))
                    .assertNext(saved -> {
                        assertThat(saved.getTenantCode()).isEqualTo(tenant);
                        assertThat(saved.getMeetingRoomId()).isEqualTo("room-1");
                        assertThat(jdbc.queryForObject(
                                        "SELECT tenant_code FROM office_calendar_event WHERE id = ?",
                                        String.class,
                                        saved.getId()))
                                .isEqualTo(tenant);
                        assertThat(jdbc.queryForObject(
                                        "SELECT tenant_id FROM office_calendar_event WHERE id = ?",
                                        Long.class,
                                        saved.getId()))
                                .isNull();
                    })
                    .verifyComplete();
        }
    }

    /**
     * 真实表上 0 行更新分两种：记录已删除报「不存在」，版本过期报「已被并发修改」。
     *
     * <p>两者都在同一租户条件下判定，不会把并发冲突误报为不存在。
     *
     * @throws Exception 连接或断言失败
     */
    @Test
    void distinguishesMissingRowFromVersionConflictOnRealTable() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        try (var keepAlive = source.getConnection()) {
            new ResourceDatabasePopulator(new ClassPathResource("db/basic-schema.sql")).execute(source);
            var jdbc = new JdbcTemplate(source);
            var repository = repository(source);
            var scope = TenantContext.withTenant("41");

            var booking = CalendarEvent.builder()
                    .tenantCode("41")
                    .platform("internal")
                    .platformEventId("conflict-fixture")
                    .title("before")
                    .eventType(CalendarEventType.MEETING)
                    .organizerId("user")
                    .organizerName("fixture")
                    .startTime(START)
                    .endTime(END)
                    .meetingRoomId("room-1")
                    .status("CONFIRMED")
                    .build();
            CalendarEvent saved = repository.save(booking).contextWrite(scope).block();
            assertThat(saved).isNotNull();

            // 记录已被删除：更新 0 行且回读为空 → 不存在。
            jdbc.update("DELETE FROM office_calendar_event WHERE id = ?", saved.getId());
            StepVerifier.create(repository.update(saved).contextWrite(scope))
                    .expectErrorSatisfies(error -> assertThat(error)
                            .isInstanceOfSatisfying(
                                    BusinessException.class,
                                    e -> assertThat(e.getCode()).isEqualTo(ResultCode.NOT_FOUND.getCode())))
                    .verify();

            // 记录存在但版本已过期：更新 0 行且回读非空 → 并发冲突，不是「不存在」。
            var second = CalendarEvent.builder()
                    .tenantCode("41")
                    .platform("internal")
                    .platformEventId("conflict-fixture-2")
                    .title("before")
                    .eventType(CalendarEventType.MEETING)
                    .organizerId("user")
                    .organizerName("fixture")
                    .startTime(START)
                    .endTime(END)
                    .meetingRoomId("room-1")
                    .status("CONFIRMED")
                    .build();
            CalendarEvent fresh = repository.save(second).contextWrite(scope).block();
            assertThat(fresh).isNotNull();
            // 插入后 PO 的 version 未回填（为 null），首次更新不带版本条件；
            // 这里显式给出旧版本，构造真正的乐观锁冲突。
            jdbc.update("UPDATE office_calendar_event SET version = version + 5 WHERE id = ?", fresh.getId());
            fresh.setVersion(0);
            StepVerifier.create(repository.update(fresh).contextWrite(scope))
                    .expectErrorSatisfies(error -> assertThat(error)
                            .isInstanceOfSatisfying(
                                    BusinessException.class,
                                    e -> assertThat(e.getCode()).isEqualTo(ResultCode.BUSINESS_ERROR.getCode())))
                    .verify();
        }
    }

    private static CalendarEventRepositoryImpl repository(DriverManagerDataSource source) throws Exception {
        var factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setGlobalConfig(GlobalConfigUtils.defaults().setMetaObjectHandler(new AuditFieldFillHandler()));
        // 生产环境由 OfficeMybatisPlusConfig 注册乐观锁与分页插件；不装插件时 @Version 不进入 WHERE，
        // 冲突用例会静默通过，故这里与生产保持一致。
        factory.setPlugins(
                new com.apex.scaffold.office.infrastructure.config.OfficeMybatisPlusConfig().mybatisPlusInterceptor());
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
            String tenantCode,
            LocalDateTime start,
            LocalDateTime end,
            String status,
            int deleted) {
        jdbc.update("""
                INSERT INTO office_calendar_event (id, tenant_code, platform, platform_event_id, title, event_type,
                    organizer_id, organizer_name, start_time, end_time, status, deleted)
                VALUES (?, ?, 'feishu', ?, 'fixture', 'MEETING', 'user', 'fixture', ?, ?, ?, ?)
                """, id, tenantCode, "event-" + id, start, end, status, deleted);
    }

    /** 写入一条只有历史数值租户、未绑定租户编码的行。 */
    private static void insertLegacy(
            JdbcTemplate jdbc,
            long id,
            long legacyTenantId,
            LocalDateTime start,
            LocalDateTime end,
            String status,
            int deleted) {
        jdbc.update("""
                INSERT INTO office_calendar_event (id, tenant_id, platform, platform_event_id, title, event_type,
                    organizer_id, organizer_name, start_time, end_time, status, deleted)
                VALUES (?, ?, 'feishu', ?, 'fixture', 'MEETING', 'user', 'fixture', ?, ?, ?, ?)
                """, id, legacyTenantId, "event-" + id, start, end, status, deleted);
    }
}
