package com.bory.scm.supplier.outsourcing.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingOrder;

public interface ScmOutsourcingOrderMapper extends BaseMapper<ScmOutsourcingOrder>
{
    @Select("SELECT * FROM scm_outsourcing_order WHERE source_system = #{sourceSystem} "
            + "AND source_order_id = #{sourceOrderId} "
            + "AND ((source_order_line_id IS NULL AND #{sourceOrderLineId} IS NULL) "
            + "OR source_order_line_id = #{sourceOrderLineId}) ORDER BY id LIMIT 1")
    ScmOutsourcingOrder selectBySourceLine(@Param("sourceSystem") String sourceSystem,
            @Param("sourceOrderId") String sourceOrderId,
            @Param("sourceOrderLineId") String sourceOrderLineId);

    @Select("SELECT * FROM scm_outsourcing_order WHERE id = #{id} FOR UPDATE")
    ScmOutsourcingOrder selectByIdForUpdate(@Param("id") Long id);
}
