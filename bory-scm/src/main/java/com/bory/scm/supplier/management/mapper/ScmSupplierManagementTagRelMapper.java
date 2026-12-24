package com.bory.scm.supplier.management.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementTagRel;

public interface ScmSupplierManagementTagRelMapper extends BaseMapper<ScmSupplierManagementTagRel>
{
    @Select("SELECT * FROM scm_supplier_management_tag_rel WHERE id = #{id} FOR UPDATE")
    ScmSupplierManagementTagRel selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_management_tag_rel WHERE supplier_id = #{supplierId} "
            + "AND tag_id = #{tagId} AND is_current = 1 FOR UPDATE")
    ScmSupplierManagementTagRel selectCurrentBySupplierAndTagForUpdate(
            @Param("supplierId") Long supplierId, @Param("tagId") Long tagId);
}
