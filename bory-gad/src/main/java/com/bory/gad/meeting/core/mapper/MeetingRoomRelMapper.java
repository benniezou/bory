package com.bory.gad.meeting.core.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.core.domain.MeetingRoomRel;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * GAD 会议会议室关联 Mapper，含会议会议室占用的时段冲突查询（5C 自有 SQL）。
 *
 * <p>并发控制：写入前由 5B {@code MeetingRoomAvailabilityChecker#lockRoomsForUpdate} 在事务内按
 * room_id 升序对 gad_meeting_room 加 {@code FOR UPDATE} 行锁，再执行本 Mapper 的 3 项重叠检查，
 * 与 5B 预约/安排共享同一会议室行锁串行化判定。
 */
@Mapper
public interface MeetingRoomRelMapper extends BaseMapper<MeetingRoomRel> {

    /**
     * 查询同公司同会议室时段重叠的正式会议占用（会议会议室关联，排除已取消会议）。
     *
     * <p>有效口径：关联所属会议状态非 CANCELLED。
     */
    @Select("<script>"
            + "SELECT r.id FROM gad_meeting_room_rel r "
            + "JOIN gad_meeting m ON m.id = r.meeting_id "
            + "WHERE m.company_id = #{companyId} AND r.room_id = #{roomId} "
            + "AND m.status != 'CANCELLED' "
            + "AND r.start_at &lt; #{endAt} AND r.end_at &gt; #{startAt} "
            + "<if test='excludeRelId != null'>AND r.id != #{excludeRelId} </if>"
            + "ORDER BY r.id LIMIT 20"
            + "</script>")
    List<Long> selectActiveConflictMeetingRoomRelIds(@Param("companyId") Long companyId,
                                                     @Param("roomId") Long roomId,
                                                     @Param("startAt") LocalDateTime startAt,
                                                     @Param("endAt") LocalDateTime endAt,
                                                     @Param("excludeRelId") Long excludeRelId);

    /**
     * 查询同公司同会议室时段重叠的有效预约占用（预约明细 PENDING/CONFIRMED 且预约主表非 CANCELLED/REJECTED）。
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

    /**
     * 查询同公司同会议室时段重叠的有效安排占用（安排明细 ARRANGED/CONFIRMED）。
     */
    @Select("<script>"
            + "SELECT ar.id FROM gad_meeting_arrangement_room ar "
            + "JOIN gad_meeting_arrangement a ON a.id = ar.arrangement_id "
            + "WHERE a.company_id = #{companyId} AND ar.room_id = #{roomId} "
            + "AND ar.status IN ('ARRANGED','CONFIRMED') "
            + "AND ar.start_at &lt; #{endAt} AND ar.end_at &gt; #{startAt} "
            + "<if test='excludeArrangementId != null'>AND ar.arrangement_id != #{excludeArrangementId} </if>"
            + "ORDER BY ar.id LIMIT 20"
            + "</script>")
    List<Long> selectActiveConflictArrangementRoomIds(@Param("companyId") Long companyId,
                                                      @Param("roomId") Long roomId,
                                                      @Param("startAt") LocalDateTime startAt,
                                                      @Param("endAt") LocalDateTime endAt,
                                                      @Param("excludeArrangementId") Long excludeArrangementId);
}
