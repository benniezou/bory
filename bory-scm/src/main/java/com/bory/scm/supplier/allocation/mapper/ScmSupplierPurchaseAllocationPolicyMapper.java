package com.bory.scm.supplier.allocation.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationPolicy;

public interface ScmSupplierPurchaseAllocationPolicyMapper
        extends BaseMapper<ScmSupplierPurchaseAllocationPolicy>
{
    @Select("SELECT * FROM scm_supplier_purchase_allocation_policy WHERE id = #{id} FOR UPDATE")
    ScmSupplierPurchaseAllocationPolicy selectByIdForUpdate(@Param("id") Long id);
}
