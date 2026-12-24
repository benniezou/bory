package com.bory.scm.supplier.master.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.master.domain.ScmSupplierContact;

public interface ScmSupplierContactMapper extends BaseMapper<ScmSupplierContact>
{
    @Select("SELECT * FROM scm_supplier_contact WHERE id = #{id} FOR UPDATE")
    ScmSupplierContact selectByIdForUpdate(@Param("id") Long id);
}
