package com.bory.scm.supplier.management.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementLevelChange;

public interface ScmSupplierManagementLevelChangeMapper
        extends BaseMapper<ScmSupplierManagementLevelChange>
{
    @Select("SELECT * FROM scm_supplier_management_level_change WHERE id = #{id} FOR UPDATE")
    ScmSupplierManagementLevelChange selectByIdForUpdate(@Param("id") Long id);
}
