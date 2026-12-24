package com.bory.scm.supplier.site.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.site.domain.ScmSupplierSite;

public interface ScmSupplierSiteMapper extends BaseMapper<ScmSupplierSite>
{
    @Select("SELECT * FROM scm_supplier_site WHERE id = #{id} FOR UPDATE")
    ScmSupplierSite selectByIdForUpdate(@Param("id") Long id);
}
