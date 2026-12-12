package com.apex.scaffold.officeservice.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.office.application.OfficeMeetingRoomService;
import com.apex.scaffold.office.infrastructure.config.AuditFieldFillHandler;
import com.apex.scaffold.office.infrastructure.config.OfficeMybatisPlusConfig;
import com.apex.scaffold.office.infrastructure.converter.CalendarEventConverter;
import com.apex.scaffold.office.infrastructure.mapper.CalendarEventMapper;
import com.apex.scaffold.office.infrastructure.repository.CalendarEventRepositoryImpl;
import com.apex.scaffold.office.meetingroom.infrastructure.persistence.converter.MeetingRoomPoConverter;
import com.apex.scaffold.office.meetingroom.infrastructure.persistence.mapper.MeetingRoomMapper;
import com.apex.scaffold.office.meetingroom.infrastructure.persistence.repository.MeetingRoomRepositoryImpl;
import com.apex.scaffold.officeservice.interfaces.assembler.office.MeetingRoomAssembler;
import com.apex.scaffold.officeservice.interfaces.handler.office.OfficeMeetingRoomHandler;
import com.apex.scaffold.officeservice.interfaces.router.office.OfficeMeetingRoomRouter;
import com.apex.scaffold.officeservice.interfaces.security.AuthenticatedUser;
import com.apex.scaffold.officeservice.interfaces.util.RequestHandlerUtil;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.web.server.context.SecurityContextServerWebExchangeWebFilter;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * 使用进程内安全上下文和真实 H2 Mapper 验证会议室本地预订生命周期，不连接认证中心或办公平台。
 *
 * <p>预订占用的日历事件按可信租户编码（{@code tenant_code}）隔离：其他租户的事件与只有历史数值租户的
 * 行不占用本租户的会议室。
 *
 * @author Apex Team
 * @since 1.3.2
 */
class OfficeMeetingRoomBookingIntegrationTest {
    private static final String BASE = "/api/v2/office/meeting-rooms";
    private static final LocalDateTime START = LocalDateTime.of(2030, 5, 1, 9, 0);
    private static final LocalDateTime END = START.plusHours(1);
    private static final String TENANT = "41";
    private static final String BOOKING = BASE + "/10/bookings";
    private static final String EVENT_SQL = "SELECT * FROM office_calendar_event WHERE id = ?";

    private Connection keepAlive;
    private ValidatorFactory validators;
    private JdbcTemplate jdbc;
    private RouterFunction<ServerResponse> routes;

    @BeforeEach
    void setUp() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        keepAlive = source.getConnection();
        new ResourceDatabasePopulator(new ClassPathResource("db/basic-schema.sql")).execute(source);
        jdbc = new JdbcTemplate(source);
        jdbc.update(
                "INSERT INTO office_meeting_room(id, tenant_id, room_code, room_name) VALUES (?, ?, ?, ?)",
                10L,
                TENANT,
                "R-101",
                "会议室一");
        jdbc.update(
                "INSERT INTO office_meeting_room(id, tenant_id, room_code, room_name) VALUES (?, ?, ?, ?)",
                20L,
                "42",
                "R-101",
                "会议室二");

        var factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setGlobalConfig(GlobalConfigUtils.defaults().setMetaObjectHandler(new AuditFieldFillHandler()));
        factory.setPlugins(new OfficeMybatisPlusConfig().mybatisPlusInterceptor());
        var sessions = factory.getObject();
        sessions.getConfiguration().addMapper(MeetingRoomMapper.class);
        sessions.getConfiguration().addMapper(CalendarEventMapper.class);
        var template = new SqlSessionTemplate(sessions);
        var rooms = new MeetingRoomRepositoryImpl(
                template.getMapper(MeetingRoomMapper.class), Mappers.getMapper(MeetingRoomPoConverter.class));
        var calendar = new CalendarEventRepositoryImpl(
                template.getMapper(CalendarEventMapper.class),
                Mappers.getMapper(CalendarEventConverter.class),
                mock(BlockingIoSchedulers.class));
        validators = Validation.buildDefaultValidatorFactory();
        var handler = new OfficeMeetingRoomHandler(
                new OfficeMeetingRoomService(rooms, calendar),
                new MeetingRoomAssembler(new ObjectMapper()),
                new RequestHandlerUtil(validators.getValidator()));
        routes = new OfficeMeetingRoomRouter(handler).officeMeetingRoomRoutes();
    }

    @AfterEach
    void closeFixtures() throws SQLException {
        if (validators != null) {
            validators.close();
        }
        if (keepAlive != null) {
            keepAlive.close();
        }
    }

    @Test
    void booksAndCancelsThroughTheWrappedPrincipalAndRealMappers() throws Exception {
        var owner = client(100L, TENANT, TENANT);
        long id = book(owner);
        var booking = event(id);
        assertThat(booking.get("tenant_code")).isEqualTo(TENANT);
        // 新写入只带租户编码，历史数值列为空。
        assertThat(booking.get("tenant_id")).isNull();
        assertThat(booking.get("platform")).isEqualTo(OfficeMeetingRoomService.MEETING_ROOM_PLATFORM);
        assertThat(booking.get("event_type")).isEqualTo("MEETING");
        assertThat(booking.get("organizer_name")).isEqualTo("100");
        String localEventId = (String) booking.get("platform_event_id");
        assertThat(localEventId).startsWith("booking-");
        expectAvailableRooms(owner, 0);

        expectRejected(client(200L, TENANT, TENANT), BOOKING + "/" + id, ResultCode.FORBIDDEN);
        expectRejected(client(100L, "42", "42"), BASE + "/20/bookings/" + id, ResultCode.NOT_FOUND);
        assertThat(event(id).get("status")).isEqualTo("CONFIRMED");
        cancel(owner, id);
        assertThat(event(id).get("status")).isEqualTo("CANCELLED");
        assertThat(((Number) event(id).get("deleted")).intValue()).isZero();
        expectAvailableRooms(owner, 1);
        cancel(owner, id);
        assertThat(event(id).get("status")).isEqualTo("CANCELLED");
        assertThat(event(book(owner)).get("platform_event_id")).isNotEqualTo(localEventId);
    }

    @Test
    void externalEventsStillOccupyTheRoomButAreNotLocalBookings() {
        insertExternalEvent(900L, TENANT, null);
        var owner = client(100L, TENANT, TENANT);
        expectAvailableRooms(owner, 0);
        expectRejected(owner, BOOKING + "/900", ResultCode.NOT_FOUND);
        assertThat(event(900L).get("status")).isEqualTo("CONFIRMED");
    }

    @Test
    void eventsOfOtherTenantsAndUnboundLegacyRowsDoNotOccupyThisTenantsRoom() throws Exception {
        // 同一时间段的同编码会议室：另一租户的事件占用的是该租户自己的会议室。
        insertExternalEvent(901L, "42", null);
        // 历史数值租户行：数值与本租户编码相同，但未绑定租户编码，不参与占用判断。
        insertExternalEvent(902L, null, 41L);

        expectAvailableRooms(client(100L, TENANT, TENANT), 1);
        expectAvailableRooms(client(100L, "42", "42"), 0);

        var owner = client(100L, TENANT, TENANT);
        long id = book(owner);
        assertThat(event(id).get("tenant_code")).isEqualTo(TENANT);
        assertThat(event(902L).get("tenant_code")).isNull();
        expectRejected(owner, BOOKING + "/901", ResultCode.NOT_FOUND);
        expectRejected(owner, BOOKING + "/902", ResultCode.NOT_FOUND);
    }

    /** 写入一条外部（FEISHU）日历事件；{@code legacyTenantId} 非空时只写历史数值租户列。 */
    private void insertExternalEvent(long id, String tenantCode, Long legacyTenantId) {
        if (legacyTenantId != null) {
            jdbc.update("""
                    INSERT INTO office_calendar_event
                        (id, tenant_id, platform, platform_event_id, title, event_type, organizer_id,
                         organizer_name, start_time, end_time, meeting_room_id, status)
                    VALUES (?, ?, 'FEISHU', 'external-fixture', 'External event', 'MEETING', '100', 'fixture', ?, ?, 'R-101', 'CONFIRMED')
                    """, id, legacyTenantId, START, END);
            return;
        }
        jdbc.update("""
                INSERT INTO office_calendar_event
                    (id, tenant_code, platform, platform_event_id, title, event_type, organizer_id,
                     organizer_name, start_time, end_time, meeting_room_id, status)
                VALUES (?, ?, 'FEISHU', 'external-fixture', 'External event', 'MEETING', '100', 'fixture', ?, ?, 'R-101', 'CONFIRMED')
                """, id, tenantCode, START, END);
    }

    private WebTestClient client(long userId, String tenant, String scopedTenant) {
        var auth = UsernamePasswordAuthenticationToken.authenticated(
                new AuthenticatedUser(userId, null, tenant), null, List.of());
        return WebTestClient.bindToRouterFunction(routes)
                .webFilter(
                        (exchange, chain) -> chain.filter(exchange)
                                .contextWrite(TenantContext.withTenant(scopedTenant))
                                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth)),
                        new SecurityContextServerWebExchangeWebFilter())
                .build();
    }

    private static long book(WebTestClient client) throws Exception {
        byte[] body = client.post()
                .uri(BOOKING)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("startTime", START.toString(), "endTime", END.toString()))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo(0)
                .jsonPath("$.data.eventId")
                .exists()
                .returnResult()
                .getResponseBody();
        long id = new ObjectMapper().readTree(body).path("data").path("eventId").asLong();
        assertThat(id).isPositive();
        return id;
    }

    private static void cancel(WebTestClient client, long id) {
        client.delete()
                .uri(BOOKING + "/{id}", id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo(0)
                .jsonPath("$.data.status")
                .isEqualTo("CANCELLED");
    }

    private static void expectRejected(WebTestClient client, String path, ResultCode code) {
        client.delete()
                .uri(path)
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo(code.getCode());
    }

    private static void expectAvailableRooms(WebTestClient client, int count) {
        client.get()
                .uri(builder -> builder.path(BASE + "/available")
                        .queryParam("startTime", START.toString())
                        .queryParam("endTime", END.toString())
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo(0)
                .jsonPath("$.data.length()")
                .isEqualTo(count);
    }

    private Map<String, Object> event(long id) {
        return jdbc.queryForMap(EVENT_SQL, id);
    }
}
