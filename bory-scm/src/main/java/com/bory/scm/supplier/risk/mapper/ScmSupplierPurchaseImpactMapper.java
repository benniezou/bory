package com.bory.scm.supplier.risk.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierPurchaseImpact;

public interface ScmSupplierPurchaseImpactMapper extends BaseMapper<ScmSupplierPurchaseImpact>
{
    @Select("SELECT * FROM scm_supplier_purchase_impact WHERE id = #{id} FOR UPDATE")
    ScmSupplierPurchaseImpact selectByIdForUpdate(@Param("id") Long id);
}
