package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspension;

public interface ScmSupplierSuspensionMapper extends BaseMapper<ScmSupplierSuspension>
{
    @Select("SELECT * FROM scm_supplier_suspension WHERE id = #{id} FOR UPDATE")
    ScmSupplierSuspension selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COUNT(1) FROM scm_supplier_suspension WHERE supplier_id = #{supplierId} "
            + "AND suspension_scope = #{scope} AND (target_id = #{targetId} OR (target_id IS NULL AND #{targetId} IS NULL)) "
            + "AND suspension_status IN ('PENDING_APPROVAL', 'ACTIVE', 'RELEASE_PENDING')")
    int countOpenByScope(@Param("supplierId") Long supplierId, @Param("scope") String scope,
            @Param("targetId") Long targetId);

    @Select("SELECT * FROM scm_supplier_suspension WHERE supplier_id = #{supplierId} "
            + "AND suspension_status = 'ACTIVE' ORDER BY id ASC")
    List<ScmSupplierSuspension> selectActiveBySupplierId(@Param("supplierId") Long supplierId);
}
