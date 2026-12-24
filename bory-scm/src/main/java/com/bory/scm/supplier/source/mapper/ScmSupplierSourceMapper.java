package com.bory.scm.supplier.source.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;

public interface ScmSupplierSourceMapper extends BaseMapper<ScmSupplierSource>
{
    @Select("SELECT * FROM scm_supplier_source WHERE id = #{id} FOR UPDATE")
    ScmSupplierSource selectByIdForUpdate(@Param("id") Long id);
}
