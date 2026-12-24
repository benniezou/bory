package com.bory.scm.supplier.supply.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationApply;

public interface ScmSupplierSupplyQualificationApplyMapper
        extends BaseMapper<ScmSupplierSupplyQualificationApply>
{
    @Select("SELECT * FROM scm_supplier_supply_qualification_apply WHERE id = #{id} FOR UPDATE")
    ScmSupplierSupplyQualificationApply selectByIdForUpdate(@Param("id") Long id);
}
