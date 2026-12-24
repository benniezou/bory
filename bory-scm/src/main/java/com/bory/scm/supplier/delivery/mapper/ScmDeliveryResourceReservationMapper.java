package com.bory.scm.supplier.delivery.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResourceReservation;

public interface ScmDeliveryResourceReservationMapper
        extends BaseMapper<ScmDeliveryResourceReservation>
{
    @Select("SELECT * FROM scm_delivery_resource_reservation WHERE resource_id = #{resourceId} "
            + "AND reservation_status = 'ACTIVE' AND start_at < #{endAt} AND end_at > #{startAt} "
            + "FOR UPDATE")
    List<ScmDeliveryResourceReservation> selectActiveOverlapping(
            @Param("resourceId") Long resourceId, @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt);

    @Select("SELECT * FROM scm_delivery_resource_reservation WHERE appointment_id = #{appointmentId} "
            + "ORDER BY id")
    List<ScmDeliveryResourceReservation> selectByAppointmentId(
            @Param("appointmentId") Long appointmentId);
}
