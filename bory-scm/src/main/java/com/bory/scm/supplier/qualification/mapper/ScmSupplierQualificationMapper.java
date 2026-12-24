package com.bory.scm.supplier.qualification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualification;

public interface ScmSupplierQualificationMapper extends BaseMapper<ScmSupplierQualification>
{
    @Select("SELECT * FROM scm_supplier_qualification WHERE id = #{id} FOR UPDATE")
    ScmSupplierQualification selectByIdForUpdate(@Param("id") Long id);
}
