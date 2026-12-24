package com.bory.scm.supplier.delivery.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryAppointmentLine;

public interface ScmSupplierDeliveryAppointmentLineMapper
        extends BaseMapper<ScmSupplierDeliveryAppointmentLine>
{
    @Select("SELECT * FROM scm_supplier_delivery_appointment_line WHERE appointment_id = #{appointmentId} "
            + "ORDER BY id")
    List<ScmSupplierDeliveryAppointmentLine> selectByAppointmentId(@Param("appointmentId") Long appointmentId);
}
