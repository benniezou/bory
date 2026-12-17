package com.bory.gad.meeting.booking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.booking.domain.MeetingArrangementRoom;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface MeetingArrangementRoomMapper extends BaseMapper<MeetingArrangementRoom> {

    /**
     * 查询同公司同会议室时段重叠的有效安排占用（安排明细状态 ARRANGED/CONFIRMED）。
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
