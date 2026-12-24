package com.bory.scm.supplier.order.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderConfirmationLine;

public interface ScmSupplierOrderConfirmationLineMapper
        extends BaseMapper<ScmSupplierOrderConfirmationLine>
{
    @Select("SELECT * FROM scm_supplier_order_confirmation_line "
            + "WHERE confirmation_id = #{confirmationId} ORDER BY id")
    List<ScmSupplierOrderConfirmationLine> selectByConfirmationId(
            @Param("confirmationId") Long confirmationId);
}
