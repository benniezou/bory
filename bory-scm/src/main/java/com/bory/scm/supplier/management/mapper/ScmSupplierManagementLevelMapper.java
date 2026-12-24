package com.bory.scm.supplier.management.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementLevel;

public interface ScmSupplierManagementLevelMapper extends BaseMapper<ScmSupplierManagementLevel>
{
    @Select("SELECT * FROM scm_supplier_management_level WHERE supplier_id = #{supplierId} FOR UPDATE")
    ScmSupplierManagementLevel selectBySupplierIdForUpdate(@Param("supplierId") Long supplierId);
}
