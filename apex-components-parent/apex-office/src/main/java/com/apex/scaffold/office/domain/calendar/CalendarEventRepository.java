package com.apex.scaffold.office.domain.calendar;

import java.time.LocalDateTime;
import java.util.List;
import reactor.core.publisher.Mono;

/**
 * 日历事件仓储接口
 *
 * <p>定义日历事件聚合根的持久化操作，遵循DDD仓储模式。
 * 所有方法返回Mono类型以支持响应式编程，实现类需要使用BlockingIoSchedulers隔离阻塞I/O操作。
 * 每次访问都以 Reactor Context 中的可信租户编码限定范围，端口不接收租户参数；实体的
 * {@code tenantCode} 是权威归属，{@code tenantId} 仅为兼容读取。
 *
 * @author Apex Scaffold
 * @since 1.0.0
 */
public interface CalendarEventRepository {

    /**
     * 保存日历事件
     *
     * <p>实体的租户编码必须与当前可信租户一致，否则拒绝且不写入。
     *
     * @param event 日历事件聚合根
     * @return 保存后的日历事件（包含生成的ID）
     */
    Mono<CalendarEvent> save(CalendarEvent event);

    /**
     * 根据ID查询当前租户的日历事件
     *
     * @param id 日历事件ID
     * @return 日历事件，不存在或不属于当前租户时返回空Mono
     */
    Mono<CalendarEvent> findById(Long id);

    /**
     * 根据平台和平台事件ID查询当前租户的日历事件
     *
     * @param platform 办公平台类型
     * @param platformEventId 平台中的事件ID
     * @return 日历事件，不存在或不属于当前租户时返回空Mono
     */
    Mono<CalendarEvent> findByPlatformAndEventId(String platform, String platformEventId);

    /**
     * 查询当前租户指定时间范围内的日历事件
     *
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 日历事件列表
     */
    Mono<List<CalendarEvent>> findByTimeRange(LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 查询当前租户指定组织者的日历事件
     *
     * @param organizerId 组织者ID
     * @return 日历事件列表
     */
    Mono<List<CalendarEvent>> findByOrganizer(String organizerId);

    /**
     * 查询当前租户指定参与人的日历事件
     *
     * @param participantId 参与人ID
     * @return 日历事件列表
     */
    Mono<List<CalendarEvent>> findByParticipant(String participantId);

    /**
     * 查询当前租户指定会议室在指定时间范围内的有效占用事件。
     *
     * <p>实现必须按可信租户过滤，并排除已取消（{@code CANCELLED}）的事件。
     *
     * @param meetingRoomId 会议室ID
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 日历事件列表
     */
    Mono<List<CalendarEvent>> findByMeetingRoom(String meetingRoomId, LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 更新当前租户的日历事件
     *
     * <p>实体的租户编码必须与当前可信租户一致，否则拒绝且不写入。
     *
     * @param event 日历事件聚合根
     * @return 更新后的日历事件
     */
    Mono<CalendarEvent> update(CalendarEvent event);

    /**
     * 删除当前租户的日历事件（逻辑删除）
     *
     * @param id 日历事件ID
     * @return 删除成功返回true，否则返回false
     */
    Mono<Boolean> deleteById(Long id);
}
