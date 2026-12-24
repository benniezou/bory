package com.bory.scm.supplier.master.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.master.domain.ScmSupplierProfileVersion;

public interface ScmSupplierProfileVersionMapper extends BaseMapper<ScmSupplierProfileVersion>
{
    @Select("SELECT COALESCE(MAX(version_no), 0) FROM scm_supplier_profile_version WHERE supplier_id = #{supplierId}")
    int selectMaxVersionNo(@Param("supplierId") Long supplierId);
}
