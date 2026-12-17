package com.bory.gad.meeting.booking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.booking.domain.MeetingBookingRoom;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Mapper
public interface MeetingBookingRoomMapper extends BaseMapper<MeetingBookingRoom> {

    /**
     * 按 room_id 升序对涉及会议室加行锁（同公司范围）。
     *
     * <p>所有预约/安排的提交与确认都先按升序锁定会议室行，再查询时段重叠占用，
     * 避免并发事务同时通过冲突检查以及交叉加锁导致死锁。
     */
    @Select("<script>"
            + "SELECT id FROM gad_meeting_room "
            + "WHERE company_id = #{companyId} AND id IN "
            + "<foreach collection='roomIds' item='roomId' open='(' separator=',' close=')'>#{roomId}</foreach> "
            + "ORDER BY id FOR UPDATE"
            + "</script>")
    List<Long> lockRoomsForUpdate(@Param("companyId") Long companyId,
                                  @Param("roomIds") Collection<Long> roomIds);

    /**
     * 查询同公司同会议室时段重叠的有效预约占用（start_at &lt; endAt AND end_at &gt; startAt）。
     *
     * <p>有效口径：预约明细状态 PENDING/CONFIRMED 且预约主表状态非 CANCELLED/REJECTED。
     */
    @Select("<script>"
            + "SELECT br.id FROM gad_meeting_booking_room br "
            + "JOIN gad_meeting_booking b ON b.id = br.booking_id "
            + "WHERE b.company_id = #{companyId} AND br.room_id = #{roomId} "
            + "AND br.status IN ('PENDING','CONFIRMED') "
            + "AND b.status NOT IN ('CANCELLED','REJECTED') "
            + "AND br.start_at &lt; #{endAt} AND br.end_at &gt; #{startAt} "
            + "<if test='excludeBookingId != null'>AND br.booking_id != #{excludeBookingId} </if>"
            + "ORDER BY br.id LIMIT 20"
            + "</script>")
    List<Long> selectActiveConflictBookingRoomIds(@Param("companyId") Long companyId,
                                                  @Param("roomId") Long roomId,
                                                  @Param("startAt") LocalDateTime startAt,
                                                  @Param("endAt") LocalDateTime endAt,
                                                  @Param("excludeBookingId") Long excludeBookingId);
}
