package com.apex.scaffold.office.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.office.domain.OfficeOrganizationMapping;
import com.apex.scaffold.office.domain.OfficePlatform;
import com.apex.scaffold.office.domain.OfficeRepository;
import com.apex.scaffold.office.domain.calendar.CalendarEvent;
import com.apex.scaffold.office.domain.calendar.CalendarEventRepository;
import com.apex.scaffold.office.domain.calendar.CalendarEventType;
import com.apex.scaffold.office.domain.port.CalendarPort;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class OfficeCalendarEventServiceTest {
    private static final String OWNER = "1001";
    private static final LocalDateTime START = LocalDateTime.of(2026, 10, 18, 9, 0);
    private static final LocalDateTime END = START.plusHours(1);

    @Mock
    private CalendarEventRepository repository;

    @Mock
    private Map<String, CalendarPort> calendarClients;

    @Mock
    private CalendarPort client;

    @Mock
    private OfficeRepository officeRepository;

    @InjectMocks
    private OfficeCalendarService service;

    private OfficeOrganizationMapping mapping(String tenant, String externalId) {
        return OfficeOrganizationMapping.builder()
                .tenantId(tenant)
                .platform(OfficePlatform.FEISHU)
                .apexUserId(OWNER)
                .externalUserId(externalId)
                .build();
    }

    private CalendarEvent event(String tenant) {
        return CalendarEvent.builder()
                .id(1L)
                .tenantCode(tenant)
                .platform("feishu")
                .platformEventId("remote-1")
                .organizerId(OWNER)
                .isAllDay(true)
                .status("CONFIRMED")
                .build();
    }

    private Mono<CalendarEvent> create(Boolean allDay) {
        return create("feishu", allDay);
    }

    private Mono<CalendarEvent> create(String platform, Boolean allDay) {
        return service.createEvent(
                platform,
                "title",
                "description",
                CalendarEventType.OTHER,
                OWNER,
                "Owner",
                START,
                END,
                allDay,
                "room",
                new String[0],
                new String[0],
                null,
                5);
    }

    private void bind(String tenant) {
        when(officeRepository.findMemberMappingByApexUser(tenant, OfficePlatform.FEISHU, OWNER))
                .thenReturn(Mono.just(mapping(tenant, "ext-" + tenant)));
    }

    @Test
    void getEventDetail_missingEventErrors() {
        when(repository.findById(1L)).thenReturn(Mono.empty());
        StepVerifier.create(service.getEventDetail(1L).contextWrite(TenantContext.withTenant("41")))
                .expectErrorMessage("日历事件不存在: 1")
                .verify();
        verifyNoInteractions(officeRepository, calendarClients, client);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = {false, true})
    void updateAllDayOnlyWhenProvided(Boolean allDay) {
        CalendarEvent event = event("41");
        bind("41");
        when(calendarClients.get("feishuCalendarClient")).thenReturn(client);
        when(repository.findById(1L)).thenReturn(Mono.just(event));
        when(client.updateEvent(
                        eq("remote-1"),
                        eq("ext-41"),
                        eq("title"),
                        eq("description"),
                        eq(START),
                        eq(END),
                        any(),
                        eq("room")))
                .thenReturn(Mono.just(true));
        when(repository.update(event)).thenReturn(Mono.just(event));
        var result = service.updateEvent(1L, "title", "description", START, END, new String[0], "room", allDay);
        StepVerifier.create(result.contextWrite(TenantContext.withTenant("41")))
                .expectNext(true)
                .verifyComplete();
        assertThat(event.getIsAllDay()).isEqualTo(allDay == null || allDay);
        verify(repository).update(event);
    }

    @Test
    void resolvesStoredOrganizerForDetailCancelAndDelete() {
        bind("41");
        when(repository.findById(1L)).thenAnswer(call -> Mono.just(event("41")));
        when(calendarClients.get("feishuCalendarClient")).thenReturn(client);
        when(client.getEventDetail("remote-1", "ext-41")).thenReturn(Mono.just(Map.of()));
        when(client.cancelEvent("remote-1", "ext-41")).thenReturn(Mono.just(true));
        when(client.deleteEvent("remote-1", "ext-41")).thenReturn(Mono.just(true));
        when(repository.update(any())).thenAnswer(call -> {
            CalendarEvent cancelled = call.getArgument(0);
            assertThat(cancelled.isCancelled()).isTrue();
            return Mono.just(cancelled);
        });
        when(repository.deleteById(1L)).thenReturn(Mono.just(true));
        var tenant = TenantContext.withTenant("41");
        StepVerifier.create(service.getEventDetail(1L).contextWrite(tenant))
                .assertNext(e -> assertThat(e.getOrganizerId()).isEqualTo(OWNER))
                .verifyComplete();
        StepVerifier.create(service.cancelEvent(1L, OWNER).contextWrite(tenant))
                .expectNext(true)
                .verifyComplete();
        StepVerifier.create(service.deleteEvent(1L, OWNER).contextWrite(tenant))
                .expectNext(true)
                .verifyComplete();
        verify(repository).update(any());
        verify(repository).deleteById(1L);
    }

    @Test
    void eventOwnershipIsCheckedBeforeStatusOrOrganizer() {
        var other = event("42");
        other.setStatus("CANCELLED");
        when(repository.findById(1L)).thenReturn(Mono.just(other));
        for (Mono<?> action : java.util.List.of(
                service.getEventDetail(1L),
                service.updateEvent(1L, "title", "description", START, END, new String[0], "room"),
                service.cancelEvent(1L, "other"),
                service.deleteEvent(1L, "other"))) {
            StepVerifier.create(action.contextWrite(TenantContext.withTenant("41")))
                    .expectErrorMessage("日历事件不存在: 1")
                    .verify();
        }
        verify(repository, times(4)).findById(1L);
        verifyNoMoreInteractions(repository);
        verifyNoInteractions(officeRepository, calendarClients, client);
    }

    private void assertUnbound(Mono<OfficeOrganizationMapping> result) {
        when(calendarClients.get("feishuCalendarClient")).thenReturn(client);
        when(officeRepository.findMemberMappingByApexUser("41", OfficePlatform.FEISHU, OWNER))
                .thenReturn(result);
        StepVerifier.create(create(false).contextWrite(TenantContext.withTenant("41")))
                .expectErrorSatisfies(error -> assertThat(error).isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ResultCode.BUSINESS_ERROR.getCode());
                    assertThat(ex).hasMessageContaining("未绑定 feishu 平台账号");
                }))
                .verify();
        verifyNoInteractions(client, repository);
    }

    @Test
    void createRejectsUnsupportedPlatformBeforeLookingUpBinding() {
        StepVerifier.create(create("unknown", false).contextWrite(TenantContext.withTenant("41")))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isExactlyInstanceOf(RuntimeException.class)
                        .hasMessage("不支持的办公平台: unknown"))
                .verify();
        verify(calendarClients).get("unknownCalendarClient");
        verifyNoInteractions(officeRepository, client, repository);
    }

    @Test
    void createRejectsUnboundOrganizer() {
        assertUnbound(Mono.empty());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void missingExternalIdIsAnUnboundOrganizer(String externalId) {
        assertUnbound(Mono.just(mapping("41", externalId)));
    }

    @Test
    void bindingFromDifferentTenantIsNotUsed() {
        assertUnbound(Mono.just(mapping("42", "ext-42")));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "+41", "a.b", "bad code", "' OR 1=1--"})
    void createRejectsMissingOrMalformedTenantBeforePlatform(String code) {
        var result = create(false);
        StepVerifier.create(
                        code == null
                                ? result
                                : result.contextWrite(ctx -> ctx.put(TenantContext.REACTOR_CONTEXT_KEY, code)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                ex -> assertThat(ex.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                .verify();
        verifyNoInteractions(officeRepository, calendarClients, client, repository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"041", "default", "Acme_01", "9223372036854775808"})
    void createBindsEventToTheExactTenantCodeWithoutNumericFolding(String code) {
        when(calendarClients.get("feishuCalendarClient")).thenReturn(client);
        bind(code);
        when(client.createEvent(
                        eq("ext-" + code),
                        eq("title"),
                        eq("description"),
                        eq(START),
                        eq(END),
                        any(),
                        eq("room"),
                        eq(5)))
                .thenReturn(Mono.just("remote-x"));
        when(repository.save(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));

        StepVerifier.create(create(false).contextWrite(TenantContext.withTenant(code)))
                .assertNext(event -> {
                    assertThat(event.getTenantCode()).isEqualTo(code);
                    // 租户编码按原文保存，历史数值列不再写入。
                    assertThat(event.getTenantId()).isNull();
                    assertThat(event.getPlatformEventId()).isEqualTo("remote-x");
                })
                .verifyComplete();
    }

    @Test
    void eventWithoutTenantCodeIsInvisibleEvenWhenLegacyDigitsMatch() {
        CalendarEvent legacy = event(null);
        legacy.setTenantId(41L);
        when(repository.findById(1L)).thenReturn(Mono.just(legacy));

        StepVerifier.create(service.getEventDetail(1L).contextWrite(TenantContext.withTenant("41")))
                .expectErrorMessage("日历事件不存在: 1")
                .verify();
        verify(repository).findById(1L);
        verifyNoMoreInteractions(repository);
        verifyNoInteractions(officeRepository, calendarClients, client);
    }

    @Test
    void missingTrustedTenantIsRejectedBeforeAnyLookup() {
        for (Mono<?> action : java.util.List.of(
                create(false),
                service.getEventDetail(1L),
                service.updateEvent(1L, "title", "description", START, END, new String[0], "room"),
                service.cancelEvent(1L, OWNER),
                service.deleteEvent(1L, OWNER))) {
            StepVerifier.create(action)
                    .expectErrorSatisfies(error -> assertThat(error)
                            .isInstanceOfSatisfying(
                                    BusinessException.class,
                                    ex -> assertThat(ex.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                    .verify();
        }
        verifyNoInteractions(officeRepository, calendarClients, client, repository);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = {false, true})
    void createNormalizesAllDayBeforeSaving(Boolean allDay) {
        when(calendarClients.get("feishuCalendarClient")).thenReturn(client);
        when(repository.save(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));
        var creation = create(allDay);
        for (String tenant : java.util.List.of("41", "42")) {
            bind(tenant);
            when(client.createEvent(
                            eq("ext-" + tenant),
                            eq("title"),
                            eq("description"),
                            eq(START),
                            eq(END),
                            any(),
                            eq("room"),
                            eq(5)))
                    .thenReturn(Mono.just("remote-" + tenant));
            StepVerifier.create(creation.contextWrite(TenantContext.withTenant(tenant)))
                    .assertNext(event -> {
                        assertThat(event.getTenantCode()).isEqualTo(tenant);
                        assertThat(event.getTenantId()).isNull();
                        assertThat(event.getOrganizerId()).isEqualTo(OWNER);
                        assertThat(event.getPlatformEventId()).isEqualTo("remote-" + tenant);
                        assertThat(event.getIsAllDay()).isEqualTo(Boolean.TRUE.equals(allDay));
                        assertThat(event.getIsRecurring()).isFalse();
                    })
                    .verifyComplete();
        }
    }

    @Test
    void updateConflictIsNotReportedAsMissing() {
        CalendarEvent event = event("41");
        bind("41");
        when(calendarClients.get("feishuCalendarClient")).thenReturn(client);
        when(repository.findById(1L)).thenReturn(Mono.just(event));
        when(client.updateEvent(
                        eq("remote-1"),
                        eq("ext-41"),
                        eq("title"),
                        eq("description"),
                        eq(START),
                        eq(END),
                        any(),
                        eq("room")))
                .thenReturn(Mono.just(true));
        // 仓储在乐观锁冲突时抛业务错误，服务层不得改写成成功或「不存在」。
        when(repository.update(event))
                .thenReturn(Mono.error(new BusinessException(ResultCode.BUSINESS_ERROR, "日历事件已被并发修改，请重试")));

        StepVerifier.create(service.updateEvent(1L, "title", "description", START, END, new String[0], "room", false)
                        .contextWrite(TenantContext.withTenant("41")))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                ex -> assertThat(ex.getCode()).isEqualTo(ResultCode.BUSINESS_ERROR.getCode())))
                .verify();
    }
}
