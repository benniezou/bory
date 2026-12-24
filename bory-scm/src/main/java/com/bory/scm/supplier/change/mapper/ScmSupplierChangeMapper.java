package com.bory.scm.supplier.change.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.change.domain.ScmSupplierChange;

public interface ScmSupplierChangeMapper extends BaseMapper<ScmSupplierChange>
{
    @Select("SELECT * FROM scm_supplier_change WHERE id = #{id} FOR UPDATE")
    ScmSupplierChange selectByIdForUpdate(@Param("id") Long id);
}
