package com.bory.gad.visitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.visitor.domain.VisitorAppointmentGuest;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface VisitorAppointmentGuestMapper extends BaseMapper<VisitorAppointmentGuest> {

    /** 唯一键 (appointment_id, guest_sequence) 不含 del_flag，明细替换须物理删除旧行。 */
    @Delete("DELETE FROM gad_visitor_appointment_guest WHERE company_id = #{companyId} AND appointment_id = #{appointmentId}")
    int deletePhysicallyByAppointment(@Param("companyId") Long companyId, @Param("appointmentId") Long appointmentId);
}
