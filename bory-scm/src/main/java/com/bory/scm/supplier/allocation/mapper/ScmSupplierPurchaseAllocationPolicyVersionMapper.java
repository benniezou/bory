package com.bory.scm.supplier.allocation.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationPolicyVersion;

public interface ScmSupplierPurchaseAllocationPolicyVersionMapper
        extends BaseMapper<ScmSupplierPurchaseAllocationPolicyVersion>
{
    @Select("SELECT * FROM scm_supplier_purchase_allocation_policy_version WHERE id = #{id} FOR UPDATE")
    ScmSupplierPurchaseAllocationPolicyVersion selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COALESCE(MAX(version_no), 0) FROM scm_supplier_purchase_allocation_policy_version "
            + "WHERE policy_id = #{policyId}")
    int selectMaxVersionNo(@Param("policyId") Long policyId);

    @Select("SELECT * FROM scm_supplier_purchase_allocation_policy_version "
            + "WHERE policy_id = #{policyId} AND version_status = 'ACTIVE' "
            + "ORDER BY version_no DESC FOR UPDATE")
    List<ScmSupplierPurchaseAllocationPolicyVersion> selectActiveByPolicyIdForUpdate(
            @Param("policyId") Long policyId);

    @Select("SELECT * FROM scm_supplier_purchase_allocation_policy_version "
            + "WHERE policy_id = #{policyId} ORDER BY version_no DESC, id DESC")
    List<ScmSupplierPurchaseAllocationPolicyVersion> selectByPolicyId(@Param("policyId") Long policyId);
}
