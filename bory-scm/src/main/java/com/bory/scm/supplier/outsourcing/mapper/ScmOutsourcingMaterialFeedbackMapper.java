package com.bory.scm.supplier.outsourcing.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingMaterialFeedback;

public interface ScmOutsourcingMaterialFeedbackMapper
        extends BaseMapper<ScmOutsourcingMaterialFeedback>
{
    @Select("SELECT * FROM scm_outsourcing_material_feedback WHERE source_system = #{sourceSystem} "
            + "AND source_event_id = #{sourceEventId} ORDER BY id LIMIT 1")
    ScmOutsourcingMaterialFeedback selectBySourceEvent(@Param("sourceSystem") String sourceSystem,
            @Param("sourceEventId") String sourceEventId);

    @Select("SELECT * FROM scm_outsourcing_material_feedback WHERE outsourcing_order_id = #{orderId} "
            + "ORDER BY occurred_at, id")
    List<ScmOutsourcingMaterialFeedback> selectByOrderId(@Param("orderId") Long orderId);
}
