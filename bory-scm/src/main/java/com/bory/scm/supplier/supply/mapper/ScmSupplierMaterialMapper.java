package com.bory.scm.supplier.supply.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.supply.domain.ScmSupplierMaterial;

public interface ScmSupplierMaterialMapper extends BaseMapper<ScmSupplierMaterial>
{
    @Select("SELECT * FROM scm_supplier_material WHERE id = #{id} FOR UPDATE")
    ScmSupplierMaterial selectByIdForUpdate(@Param("id") Long id);
}
