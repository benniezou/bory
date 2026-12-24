package com.bory.gad.visitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.visitor.domain.Visitor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface VisitorMapper extends BaseMapper<Visitor> {

    @Update("UPDATE gad_visitor_checkin SET visitor_id = #{toId}, updated_at = NOW(3) "
            + "WHERE visitor_id = #{fromId} AND del_flag = '0'")
    int repointCheckins( @Param("fromId") Long fromId,
                        @Param("toId") Long toId);

    @Update("UPDATE gad_visitor_appointment_guest SET visitor_id = #{toId}, updated_at = NOW(3) "
            + "WHERE visitor_id = #{fromId} AND del_flag = '0'")
    int repointAppointments( @Param("fromId") Long fromId,
                            @Param("toId") Long toId);

    @Update("UPDATE gad_visitor_exception SET visitor_id = #{toId}, updated_at = NOW(3) "
            + "WHERE visitor_id = #{fromId} AND del_flag = '0'")
    int repointExceptions( @Param("fromId") Long fromId,
                          @Param("toId") Long toId);

    @Update("UPDATE gad_visitor_pass SET visitor_id = #{toId}, updated_at = NOW(3) "
            + "WHERE visitor_id = #{fromId} AND del_flag = '0'")
    int repointPasses( @Param("fromId") Long fromId,
                      @Param("toId") Long toId);

    @Update("UPDATE gad_visitor_checkout SET visitor_id = #{toId}, updated_at = NOW(3) "
            + "WHERE visitor_id = #{fromId}")
    int repointCheckouts( @Param("fromId") Long fromId,
                         @Param("toId") Long toId);

    @Select("SELECT COUNT(*) FROM gad_visitor_checkin "
            + "WHERE visitor_id = #{visitorId} AND del_flag = '0'")
    long countCheckinRefs( @Param("visitorId") Long visitorId);
}
