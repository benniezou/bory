package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierPurchaseImpactItem;

public interface ScmSupplierPurchaseImpactItemMapper extends BaseMapper<ScmSupplierPurchaseImpactItem>
{
    @Select("SELECT * FROM scm_supplier_purchase_impact_item WHERE purchase_impact_id = #{impactId} "
            + "ORDER BY id ASC")
    List<ScmSupplierPurchaseImpactItem> selectByImpactId(@Param("impactId") Long impactId);
}
