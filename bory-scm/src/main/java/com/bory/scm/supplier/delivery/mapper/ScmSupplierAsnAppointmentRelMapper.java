package com.bory.scm.supplier.delivery.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnAppointmentRel;

public interface ScmSupplierAsnAppointmentRelMapper extends BaseMapper<ScmSupplierAsnAppointmentRel>
{
    @Select("SELECT * FROM scm_supplier_asn_appointment_rel WHERE asn_id = #{asnId} "
            + "AND appointment_id = #{appointmentId} LIMIT 1")
    ScmSupplierAsnAppointmentRel selectByAsnAndAppointment(@Param("asnId") Long asnId,
            @Param("appointmentId") Long appointmentId);

    @Select("SELECT * FROM scm_supplier_asn_appointment_rel WHERE asn_id = #{asnId} ORDER BY id")
    List<ScmSupplierAsnAppointmentRel> selectByAsnId(@Param("asnId") Long asnId);
}
