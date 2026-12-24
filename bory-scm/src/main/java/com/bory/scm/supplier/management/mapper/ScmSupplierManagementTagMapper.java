package com.bory.scm.supplier.management.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementTag;

public interface ScmSupplierManagementTagMapper extends BaseMapper<ScmSupplierManagementTag>
{
    @Select("SELECT * FROM scm_supplier_management_tag WHERE tag_code = #{tagCode} LIMIT 1")
    ScmSupplierManagementTag selectByTagCode(@Param("tagCode") String tagCode);
}
