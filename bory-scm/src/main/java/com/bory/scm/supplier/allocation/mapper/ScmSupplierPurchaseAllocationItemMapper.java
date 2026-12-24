package com.bory.scm.supplier.allocation.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationItem;

public interface ScmSupplierPurchaseAllocationItemMapper
        extends BaseMapper<ScmSupplierPurchaseAllocationItem>
{
    @Select("SELECT * FROM scm_supplier_purchase_allocation_item "
            + "WHERE policy_version_id = #{versionId} ORDER BY priority ASC, id ASC")
    List<ScmSupplierPurchaseAllocationItem> selectByVersionId(@Param("versionId") Long versionId);
}
