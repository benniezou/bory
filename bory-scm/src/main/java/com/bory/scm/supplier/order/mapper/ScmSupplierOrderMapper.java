package com.bory.scm.supplier.order.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;

public interface ScmSupplierOrderMapper extends BaseMapper<ScmSupplierOrder>
{
    @Select("SELECT * FROM scm_supplier_order WHERE id = #{id} FOR UPDATE")
    ScmSupplierOrder selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_order WHERE source_system = #{sourceSystem} "
            + "AND source_order_id = #{sourceOrderId} FOR UPDATE")
    ScmSupplierOrder selectBySourceForUpdate(@Param("sourceSystem") String sourceSystem,
            @Param("sourceOrderId") String sourceOrderId);
}
