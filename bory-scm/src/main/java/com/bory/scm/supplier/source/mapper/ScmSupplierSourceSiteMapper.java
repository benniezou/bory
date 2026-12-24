package com.bory.scm.supplier.source.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSite;

public interface ScmSupplierSourceSiteMapper extends BaseMapper<ScmSupplierSourceSite>
{
    @Select("SELECT * FROM scm_supplier_source_site WHERE id = #{id} FOR UPDATE")
    ScmSupplierSourceSite selectByIdForUpdate(@Param("id") Long id);
}
