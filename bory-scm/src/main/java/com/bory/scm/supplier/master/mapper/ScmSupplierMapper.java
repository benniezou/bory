package com.bory.scm.supplier.master.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.master.domain.ScmSupplier;

public interface ScmSupplierMapper extends BaseMapper<ScmSupplier>
{
    @Select("SELECT * FROM scm_supplier WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    ScmSupplier selectByIdForUpdate(@Param("id") Long id);
}
