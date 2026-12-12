package com.apex.scaffold.office.infrastructure.repository;

import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.office.context.TrustedTenant;
import com.apex.scaffold.office.domain.calendar.CalendarEvent;
import com.apex.scaffold.office.domain.calendar.CalendarEventRepository;
import com.apex.scaffold.office.infrastructure.converter.CalendarEventConverter;
import com.apex.scaffold.office.infrastructure.mapper.CalendarEventMapper;
import com.apex.scaffold.office.infrastructure.po.CalendarEventPO;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/**
 * 日历事件仓储实现
 *
 * <p>实现CalendarEventRepository接口，负责日历事件的持久化操作。办公域没有租户 SQL 插件，
 * 所有访问都显式使用 Reactor Context 中的可信租户编码限定 {@code tenant_code}；历史数值列
 * {@code tenant_id} 仅为兼容读取，不参与查询与隔离。使用BlockingIoSchedulers隔离JDBC阻塞操作，
 * 保证响应式编程的非阻塞特性。
 *
 * @author Apex Scaffold
 * @since 1.0.0
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class CalendarEventRepositoryImpl implements CalendarEventRepository {

    private final CalendarEventMapper mapper;
    private final CalendarEventConverter converter;
    private final BlockingIoSchedulers blockingIoSchedulers;

    @Override
    public Mono<CalendarEvent> save(CalendarEvent event) {
        return scoped(tenantCode -> {
                    requireOwned(tenantCode, event);
                    CalendarEventPO po = converter.toPO(event);
                    po.setTenantCode(tenantCode);
                    // 新写入只带字符串租户编码；历史数值列保持为空，不再把编码折叠成数字。
                    po.setTenantId(null);
                    mapper.insert(po);
                    return converter.toEntity(po);
                })
                .doOnSuccess(savedEvent -> log.debug("日历事件保存成功 - id: {}", savedEvent.getId()))
                .doOnError(error -> log.error("日历事件保存失败", error));
    }

    @Override
    public Mono<CalendarEvent> findById(Long id) {
        return scoped(tenantCode -> {
                    CalendarEventPO po = mapper.selectOne(new QueryWrapper<CalendarEventPO>()
                            .eq("tenant_code", tenantCode)
                            .eq("id", id));
                    return po != null ? converter.toEntity(po) : null;
                })
                .doOnSuccess(event -> log.debug("根据ID查询日历事件 - id: {}, found: {}", id, event != null))
                .doOnError(error -> log.error("根据ID查询日历事件失败 - id: {}", id, error));
    }

    @Override
    public Mono<CalendarEvent> findByPlatformAndEventId(String platform, String platformEventId) {
        return scoped(tenantCode -> {
                    CalendarEventPO po = mapper.selectByPlatformAndEventId(tenantCode, platform, platformEventId);
                    return po != null ? converter.toEntity(po) : null;
                })
                .doOnSuccess(event -> log.debug(
                        "根据平台和事件ID查询 - platform: {}, eventId: {}, found: {}", platform, platformEventId, event != null))
                .doOnError(error ->
                        log.error("根据平台和事件ID查询失败 - platform: {}, eventId: {}", platform, platformEventId, error));
    }

    @Override
    public Mono<List<CalendarEvent>> findByTimeRange(LocalDateTime startTime, LocalDateTime endTime) {
        return scoped(tenantCode -> toEntities(mapper.selectByTimeRange(tenantCode, startTime, endTime)))
                .doOnSuccess(list -> log.debug(
                        "根据时间范围查询日历事件 - startTime: {}, endTime: {}, count: {}", startTime, endTime, list.size()))
                .doOnError(
                        error -> log.error("根据时间范围查询日历事件失败 - startTime: {}, endTime: {}", startTime, endTime, error));
    }

    @Override
    public Mono<List<CalendarEvent>> findByOrganizer(String organizerId) {
        return scoped(tenantCode -> toEntities(mapper.selectByOrganizer(tenantCode, organizerId)))
                .doOnSuccess(list -> log.debug("根据组织者查询日历事件 - organizerId: {}, count: {}", organizerId, list.size()))
                .doOnError(error -> log.error("根据组织者查询日历事件失败 - organizerId: {}", organizerId, error));
    }

    @Override
    public Mono<List<CalendarEvent>> findByParticipant(String participantId) {
        return scoped(tenantCode -> toEntities(mapper.selectByParticipant(tenantCode, participantId)))
                .doOnSuccess(
                        list -> log.debug("根据参与人查询日历事件 - participantId: {}, count: {}", participantId, list.size()))
                .doOnError(error -> log.error("根据参与人查询日历事件失败 - participantId: {}", participantId, error));
    }

    @Override
    public Mono<List<CalendarEvent>> findByMeetingRoom(
            String meetingRoomId, LocalDateTime startTime, LocalDateTime endTime) {
        return scoped(tenantCode ->
                        toEntities(mapper.selectByMeetingRoom(tenantCode, meetingRoomId, startTime, endTime)))
                .doOnSuccess(
                        list -> log.debug("根据会议室查询日历事件 - meetingRoomId: {}, count: {}", meetingRoomId, list.size()))
                .doOnError(error -> log.error("根据会议室查询日历事件失败 - meetingRoomId: {}", meetingRoomId, error));
    }

    @Override
    public Mono<CalendarEvent> update(CalendarEvent event) {
        return scoped(tenantCode -> {
                    requireOwned(tenantCode, event);
                    CalendarEventPO po = converter.toPO(event);
                    // 显式刷新 update_time：填充器只填 null（strict 语义），若 PO 从实体带回了
                    // 旧的 updateTime，更新语句会写入旧值，导致 update_time 冻结。
                    po.setUpdateTime(LocalDateTime.now());
                    // 更新语句同时限定当前租户与主键，归属不符或已不存在时不写入任何行。
                    int rows = mapper.update(
                            po,
                            new QueryWrapper<CalendarEventPO>()
                                    .eq("tenant_code", tenantCode)
                                    .eq("id", po.getId()));
                    if (rows != 1) {
                        // 0 行有两种可能：记录已被删除，或乐观锁版本已过期。回读一次区分，
                        // 避免把并发冲突误报为「不存在」。
                        CalendarEventPO current = mapper.selectOne(new QueryWrapper<CalendarEventPO>()
                                .eq("tenant_code", tenantCode)
                                .eq("id", po.getId()));
                        throw new BusinessException(
                                current == null ? ResultCode.NOT_FOUND : ResultCode.BUSINESS_ERROR,
                                current == null ? "日历事件不存在" : "日历事件已被并发修改，请重试");
                    }
                    return converter.toEntity(po);
                })
                .doOnSuccess(updatedEvent -> log.debug("日历事件更新成功 - id: {}", updatedEvent.getId()))
                .doOnError(error -> log.error("日历事件更新失败 - id: {}", event.getId(), error));
    }

    @Override
    public Mono<Boolean> deleteById(Long id) {
        // 逻辑删除由 MyBatis-Plus 改写为 UPDATE ... SET update_time=?, deleted=1；
        // @TableLogic 字段不会被 entity 更新路径带上，故此处用 UpdateWrapper 直接写列，
        // 并显式带上 update_time，保证删除动作刷新审计时间。
        return scoped(tenantCode -> {
                    // 用 UpdateWrapper.set 直接写列：@TableLogic 字段不会被 entity 更新路径带上，
                    // update_time 也在此显式刷新。
                    UpdateWrapper<CalendarEventPO> wrapper = new UpdateWrapper<>();
                    wrapper.eq("tenant_code", tenantCode)
                            .eq("id", id)
                            .eq("deleted", 0)
                            .set("deleted", 1)
                            .set("update_time", LocalDateTime.now());
                    return mapper.update(null, wrapper) > 0;
                })
                .doOnSuccess(deleted -> log.debug("日历事件删除 - id: {}, deleted: {}", id, deleted))
                .doOnError(error -> log.error("日历事件删除失败 - id: {}", id, error));
    }

    private <T> Mono<T> scoped(Function<String, T> operation) {
        return TrustedTenant.requireCurrent()
                .flatMap(tenantCode ->
                        Mono.fromCallable(() -> operation.apply(tenantCode)).subscribeOn(blockingIoSchedulers.jdbc()));
    }

    private static void requireOwned(String tenantCode, CalendarEvent event) {
        if (event == null || !tenantCode.equals(event.getTenantCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }

    private List<CalendarEvent> toEntities(List<CalendarEventPO> rows) {
        return rows.stream().map(converter::toEntity).toList();
    }
}
