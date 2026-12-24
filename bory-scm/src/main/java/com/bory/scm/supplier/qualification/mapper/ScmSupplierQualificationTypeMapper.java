package com.bory.scm.supplier.qualification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationType;

public interface ScmSupplierQualificationTypeMapper extends BaseMapper<ScmSupplierQualificationType>
{
    @Select("SELECT * FROM scm_supplier_qualification_type WHERE qualification_type_code = #{code}")
    ScmSupplierQualificationType selectByCode(@Param("code") String code);

    @Select("SELECT * FROM scm_supplier_qualification_type WHERE id = #{id} FOR UPDATE")
    ScmSupplierQualificationType selectByIdForUpdate(@Param("id") Long id);
}
