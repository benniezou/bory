package com.bory.scm.supplier.order.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderConfirmation;

public interface ScmSupplierOrderConfirmationMapper extends BaseMapper<ScmSupplierOrderConfirmation>
{
    @Select("SELECT * FROM scm_supplier_order_confirmation WHERE id = #{id} FOR UPDATE")
    ScmSupplierOrderConfirmation selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_order_confirmation WHERE source_system = #{sourceSystem} "
            + "AND source_request_id = #{sourceRequestId}")
    ScmSupplierOrderConfirmation selectBySourceRequest(@Param("sourceSystem") String sourceSystem,
            @Param("sourceRequestId") String sourceRequestId);

    @Select("SELECT COALESCE(MAX(confirmation_round), 0) FROM scm_supplier_order_confirmation "
            + "WHERE supplier_order_id = #{orderId}")
    int selectMaxRound(@Param("orderId") Long orderId);

    @Select("SELECT * FROM scm_supplier_order_confirmation WHERE supplier_order_id = #{orderId} "
            + "ORDER BY confirmation_round, id")
    List<ScmSupplierOrderConfirmation> selectByOrderId(@Param("orderId") Long orderId);
}
