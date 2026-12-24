package com.bory.scm.supplier.order.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderLine;

public interface ScmSupplierOrderLineMapper extends BaseMapper<ScmSupplierOrderLine>
{
    @Select("SELECT * FROM scm_supplier_order_line WHERE supplier_order_id = #{orderId} ORDER BY id")
    List<ScmSupplierOrderLine> selectByOrderId(@Param("orderId") Long orderId);

    @Select("SELECT * FROM scm_supplier_order_line WHERE id = #{id} FOR UPDATE")
    ScmSupplierOrderLine selectByIdForUpdate(@Param("id") Long id);
}
