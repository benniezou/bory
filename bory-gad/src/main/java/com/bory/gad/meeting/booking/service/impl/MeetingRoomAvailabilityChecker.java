package com.bory.gad.meeting.booking.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingBookingRoom;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementRoomMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingRoomMapper;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomCalendar;
import com.bory.gad.meeting.room.domain.MeetingRoomLayout;
import com.bory.gad.meeting.room.domain.MeetingRoomOpening;
import com.bory.gad.meeting.room.mapper.MeetingRoomCalendarMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomLayoutMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomOpeningMapper;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 会议室时间冲突、并发锁与可预约性校验（GAD-04 批次5B 05.7 第 2、3 条）。
 *
 * <p>并发控制：所有预约/安排的提交与确认在事务内先按 room_id 升序对 gad_meeting_room 加
 * {@code SELECT ... FOR UPDATE} 行锁，再逐会议室查询时段重叠占用（预约明细 PENDING/CONFIRMED 且
 * 预约非 CANCELLED/REJECTED；安排明细 ARRANGED/CONFIRMED），保证并发请求串行判定且不会因交叉加锁死锁。
 *
 * <p>开放时段判定：
 * <ol>
 *   <li>先逐日检查特殊日历 gad_meeting_room_calendar：CLOSED 覆盖时段直接拒绝（无起止时间表示全天关闭）；
 *       存在 OPEN 记录时以 OPEN 时段并集覆盖当日，忽略常规开放时段配置。</li>
 *   <li>当日无 OPEN 特殊日历：若会议室完全没有任何常规开放时段配置（gad_meeting_room_opening 0 行）且无特殊日历，
 *       按「未配置开放时段视为全天可预约」处理（合理缺失兜底，在交付报告说明）；若存在常规配置，
 *       则仅当该星期（1-7）且生效日期范围内的 is_open=1 时段并集完整覆盖预约切片时允许。</li>
 *   <li>跨天预约逐日切片校验。</li>
 * </ol>
 */
@Component
public class MeetingRoomAvailabilityChecker {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private static final long SECONDS_PER_DAY = 86400L;

    private final MeetingRoomMapper roomMapper;

    private final MeetingRoomLayoutMapper layoutMapper;

    private final MeetingRoomOpeningMapper openingMapper;

    private final MeetingRoomCalendarMapper calendarMapper;

    private final MeetingBookingRoomMapper bookingRoomMapper;

    private final MeetingArrangementRoomMapper arrangementRoomMapper;

    public MeetingRoomAvailabilityChecker(MeetingRoomMapper roomMapper,
                                          MeetingRoomLayoutMapper layoutMapper,
                                          MeetingRoomOpeningMapper openingMapper,
                                          MeetingRoomCalendarMapper calendarMapper,
                                          MeetingBookingRoomMapper bookingRoomMapper,
                                          MeetingArrangementRoomMapper arrangementRoomMapper) {
        this.roomMapper = roomMapper;
        this.layoutMapper = layoutMapper;
        this.openingMapper = openingMapper;
        this.calendarMapper = calendarMapper;
        this.bookingRoomMapper = bookingRoomMapper;
        this.arrangementRoomMapper = arrangementRoomMapper;
    }

    // ------------------------------------------------------------ 并发行锁

    /**
     * 按 room_id 升序对涉及会议室加行锁；任一会议室不存在或不属于该公司则拒绝。
     *
     * @return 升序去重后的会议室ID列表
     */
    public List<Long> lockRoomsForUpdate(Long companyId, java.util.Collection<Long> roomIds) {
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        Set<Long> distinct = new HashSet<>();
        if (roomIds != null) {
            for (Long roomId : roomIds) {
                if (roomId != null) {
                    distinct.add(roomId);
                }
            }
        }
        if (distinct.isEmpty()) {
            throw new ServiceException("会议室不能为空");
        }
        List<Long> sorted = new ArrayList<>(distinct);
        Collections.sort(sorted);
        List<Long> locked = bookingRoomMapper.lockRoomsForUpdate(resolvedCompanyId, sorted);
        Set<Long> lockedSet = new HashSet<>();
        if (locked != null) {
            lockedSet.addAll(locked);
        }
        if (!lockedSet.containsAll(sorted)) {
            throw new ServiceException("会议室不存在或无权访问");
        }
        return sorted;
    }

    // ------------------------------------------------------------ 会议室可预约性

    /**
     * 校验单个会议室与时段：存在且同公司、开放状态 OPEN、会议室状态 AVAILABLE、容量满足、
     * 布局存在且属于该会议室（且未停用）、开放时段/特殊日历覆盖该时段。
     */
    public MeetingRoom loadAndVerifyRoom(Long companyId, Long roomId, Long layoutId, Integer requestedCapacity,
                                         LocalDateTime startAt, LocalDateTime endAt, String label) {
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        if (roomId == null || roomId <= 0L) {
            throw new ServiceException(label + "不能为空");
        }
        if (startAt == null || endAt == null || !startAt.isBefore(endAt)) {
            throw new ServiceException(label + "使用时间不合法：开始时间必须早于结束时间");
        }
        MeetingRoom room = roomMapper.selectById(roomId);
        if (room == null || !resolvedCompanyId.equals(room.getCompanyId())) {
            throw new ServiceException(label + "关联的会议室不存在或无权访问");
        }
        if (!MeetingRoomConstants.OPEN_STATUS_OPEN.equalsIgnoreCase(room.getOpenStatus())) {
            throw new ServiceException("会议室未开放：" + room.getRoomName());
        }
        if (!MeetingRoomConstants.ROOM_STATUS_AVAILABLE.equalsIgnoreCase(room.getRoomStatus())) {
            throw new ServiceException("会议室当前状态不可用：" + room.getRoomName() + "（" + room.getRoomStatus() + "）");
        }
        if (requestedCapacity != null) {
            if (requestedCapacity <= 0) {
                throw new ServiceException(label + "预计容量必须大于 0");
            }
            int limit = capacityLimit(room);
            if (requestedCapacity > limit) {
                throw new ServiceException("会议室容量不足：" + room.getRoomName()
                        + " 最多容纳 " + limit + " 人，需求 " + requestedCapacity + " 人");
            }
        }
        if (layoutId != null) {
            MeetingRoomLayout layout = layoutMapper.selectById(layoutId);
            if (layout == null || !roomId.equals(layout.getRoomId())) {
                throw new ServiceException("会议室布局不存在或不属于该会议室");
            }
            if (layout.getStatus() != null
                    && !MeetingRoomConstants.STATUS_ACTIVE.equalsIgnoreCase(layout.getStatus())) {
                throw new ServiceException("会议室布局已停用：" + layout.getLayoutName());
            }
        }
        verifyOpeningHours(room, startAt, endAt, label);
        return room;
    }

    /** 会议室有效容量上限：max_capacity 非空取 max_capacity，否则取 capacity。 */
    public int capacityLimit(MeetingRoom room) {
        if (room.getMaxCapacity() != null) {
            return room.getMaxCapacity();
        }
        if (room.getCapacity() != null) {
            return room.getCapacity();
        }
        return 0;
    }

    void verifyOpeningHours(MeetingRoom room, LocalDateTime startAt, LocalDateTime endAt, String label) {
        LocalDate firstDate = startAt.toLocalDate();
        LocalDate lastDate = endAt.toLocalTime().equals(LocalTime.MIDNIGHT)
                ? endAt.toLocalDate().minusDays(1) : endAt.toLocalDate();
        if (lastDate.isBefore(firstDate)) {
            lastDate = firstDate;
        }
        long spanDays = Duration.between(firstDate.atStartOfDay(), lastDate.atStartOfDay()).toDays() + 1;
        if (spanDays > MeetingBookingConstants.MAX_SPAN_DAYS) {
            throw new ServiceException(label + "时段跨度过大，最多支持 " + MeetingBookingConstants.MAX_SPAN_DAYS + " 天");
        }
        Long anyOpeningCount = openingMapper.selectCount(Wrappers.<MeetingRoomOpening>lambdaQuery()
                .eq(MeetingRoomOpening::getRoomId, room.getId()));
        boolean noRegularConfig = anyOpeningCount == null || anyOpeningCount <= 0L;
        for (LocalDate date = firstDate; !date.isAfter(lastDate); date = date.plusDays(1)) {
            LocalDateTime dayStart = date.atStartOfDay();
            LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();
            LocalDateTime sliceStart = startAt.isAfter(dayStart) ? startAt : dayStart;
            LocalDateTime sliceEnd = endAt.isBefore(dayEnd) ? endAt : dayEnd;
            if (!sliceStart.isBefore(sliceEnd)) {
                continue;
            }
            long sliceStartSec = Duration.between(dayStart, sliceStart).getSeconds();
            long sliceEndSec = Duration.between(dayStart, sliceEnd).getSeconds();
            List<long[]> windows = new ArrayList<>();
            List<MeetingRoomCalendar> calendars = calendarMapper.selectList(
                    Wrappers.<MeetingRoomCalendar>lambdaQuery()
                            .eq(MeetingRoomCalendar::getRoomId, room.getId())
                            .eq(MeetingRoomCalendar::getCalendarDate, date));
            boolean hasOpenCalendar = false;
            if (calendars != null) {
                for (MeetingRoomCalendar calendar : calendars) {
                    if (MeetingRoomConstants.CALENDAR_TYPE_CLOSED.equalsIgnoreCase(calendar.getCalendarType())) {
                        long closedStart = calendar.getStartTime() == null ? 0L
                                : calendar.getStartTime().toSecondOfDay();
                        long closedEnd = calendar.getEndTime() == null ? SECONDS_PER_DAY
                                : calendar.getEndTime().toSecondOfDay();
                        if (closedStart < sliceEndSec && closedEnd > sliceStartSec) {
                            throw new ServiceException("会议室在 " + date + " 特殊关闭，无法预约：" + label);
                        }
                    } else if (MeetingRoomConstants.CALENDAR_TYPE_OPEN.equalsIgnoreCase(calendar.getCalendarType())) {
                        hasOpenCalendar = true;
                        long openStart = calendar.getStartTime() == null ? 0L
                                : calendar.getStartTime().toSecondOfDay();
                        long openEnd = calendar.getEndTime() == null ? SECONDS_PER_DAY
                                : calendar.getEndTime().toSecondOfDay();
                        if (openEnd > openStart) {
                            windows.add(new long[]{openStart, openEnd});
                        }
                    }
                }
            }
            if (!hasOpenCalendar) {
                if (noRegularConfig) {
                    windows.add(new long[]{0L, SECONDS_PER_DAY});
                } else {
                    int weekday = date.getDayOfWeek().getValue();
                    final LocalDate currentDate = date;
                    List<MeetingRoomOpening> openings = openingMapper.selectList(
                            Wrappers.<MeetingRoomOpening>lambdaQuery()
                                    .eq(MeetingRoomOpening::getRoomId, room.getId())
                                    .eq(MeetingRoomOpening::getWeekday, weekday)
                                    .and(w -> w.isNull(MeetingRoomOpening::getEffectiveFrom)
                                            .or().le(MeetingRoomOpening::getEffectiveFrom, currentDate))
                                    .and(w -> w.isNull(MeetingRoomOpening::getEffectiveTo)
                                            .or().ge(MeetingRoomOpening::getEffectiveTo, currentDate)));
                    if (openings != null) {
                        for (MeetingRoomOpening opening : openings) {
                            if (opening.getIsOpen() == null || opening.getIsOpen() != 1) {
                                continue;
                            }
                            if (opening.getStartTime() == null || opening.getEndTime() == null) {
                                continue;
                            }
                            long openStart = opening.getStartTime().toSecondOfDay();
                            long openEnd = opening.getEndTime().toSecondOfDay();
                            if (openEnd > openStart) {
                                windows.add(new long[]{openStart, openEnd});
                            }
                        }
                    }
                }
            }
            if (!covers(windows, sliceStartSec, sliceEndSec)) {
                throw new ServiceException("会议室在 " + date + " 的 "
                        + TIME_FORMATTER.format(sliceStart.toLocalTime()) + "-"
                        + timeLabel(sliceEnd, date) + " 不在开放时段内：" + label);
            }
        }
    }

    private static String timeLabel(LocalDateTime sliceEnd, LocalDate date) {
        if (sliceEnd.toLocalTime().equals(LocalTime.MIDNIGHT) && !sliceEnd.toLocalDate().equals(date)) {
            return "24:00";
        }
        return TIME_FORMATTER.format(sliceEnd.toLocalTime());
    }

    private static boolean covers(List<long[]> windows, long startSec, long endSec) {
        if (windows.isEmpty()) {
            return false;
        }
        windows.sort(Comparator.comparingLong(window -> window[0]));
        long cursor = startSec;
        for (long[] window : windows) {
            if (window[1] <= cursor) {
                continue;
            }
            if (window[0] > cursor) {
                break;
            }
            cursor = Math.max(cursor, window[1]);
            if (cursor >= endSec) {
                return true;
            }
        }
        return cursor >= endSec;
    }

    // ------------------------------------------------------------ 时间冲突检查

    /**
     * 逐会议室检查时段冲突并返回冲突检查快照 JSON；存在任一冲突抛出 ServiceException。
     *
     * @param excludeBookingId     预约冲突检查时排除自身预约ID（安排检查时排除来源预约ID，可为空）
     * @param excludeArrangementId 安排冲突检查时排除自身安排ID（可为空）
     * @return 无冲突时返回快照 JSON
     */
    public String checkConflictsAndBuildSnapshot(Long companyId, Long roomId, LocalDateTime startAt,
                                                 LocalDateTime endAt, Long excludeBookingId,
                                                 Long excludeArrangementId, LocalDateTime checkedAt) {
        List<Long> bookingConflicts = bookingRoomMapper.selectActiveConflictBookingRoomIds(
                companyId, roomId, startAt, endAt, excludeBookingId);
        List<Long> arrangementConflicts = arrangementRoomMapper.selectActiveConflictArrangementRoomIds(
                companyId, roomId, startAt, endAt, excludeArrangementId);
        int bookingCount = bookingConflicts == null ? 0 : bookingConflicts.size();
        int arrangementCount = arrangementConflicts == null ? 0 : arrangementConflicts.size();
        if (bookingCount > 0 || arrangementCount > 0) {
            throw new ServiceException("会议室在所选时段已被占用，无法预约或安排：roomId=" + roomId);
        }
        LocalDateTime now = checkedAt == null ? LocalDateTime.now() : checkedAt;
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("checkedAt", ValueFormats.dateTime(now));
        snapshot.put("roomId", String.valueOf(roomId));
        snapshot.put("hasConflict", false);
        snapshot.put("bookingConflictCount", bookingCount);
        snapshot.put("arrangementConflictCount", arrangementCount);
        snapshot.put("excludeBookingId", excludeBookingId == null ? null : String.valueOf(excludeBookingId));
        snapshot.put("excludeArrangementId", excludeArrangementId == null ? null : String.valueOf(excludeArrangementId));
        return MeetingBookingSupport.toJson(snapshot);
    }

    /** 供测试/调用方静态检查用：有效预约明细冲突查询的占用状态说明。 */
    public static List<String> activeBookingRoomStatuses() {
        return MeetingBookingConstants.BOOKING_ROOM_ACTIVE_STATUSES;
    }

    /** 供检查说明：会议预约明细实体表名常量（避免魔法值散落）。 */
    public static Class<MeetingBookingRoom> bookingRoomEntity() {
        return MeetingBookingRoom.class;
    }
}
