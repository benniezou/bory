package com.bory.scm.supplier.master.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.master.domain.ScmSupplierContactVersion;

public interface ScmSupplierContactVersionMapper extends BaseMapper<ScmSupplierContactVersion>
{
    @Select("SELECT COALESCE(MAX(version_no), 0) FROM scm_supplier_contact_version WHERE contact_id = #{contactId}")
    int selectMaxVersionNo(@Param("contactId") Long contactId);
}
