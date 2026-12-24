package com.bory.scm.supplier.delivery.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryAppointment;

public interface ScmSupplierDeliveryAppointmentMapper extends BaseMapper<ScmSupplierDeliveryAppointment>
{
    @Select("SELECT * FROM scm_supplier_delivery_appointment WHERE id = #{id} FOR UPDATE")
    ScmSupplierDeliveryAppointment selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_delivery_appointment WHERE request_id = #{requestId} LIMIT 1")
    ScmSupplierDeliveryAppointment selectByRequestId(@Param("requestId") String requestId);
}
