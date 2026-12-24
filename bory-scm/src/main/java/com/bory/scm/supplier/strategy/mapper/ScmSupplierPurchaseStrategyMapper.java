package com.bory.scm.supplier.strategy.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategy;

public interface ScmSupplierPurchaseStrategyMapper extends BaseMapper<ScmSupplierPurchaseStrategy>
{
    @Select("SELECT * FROM scm_supplier_purchase_strategy WHERE id = #{id} FOR UPDATE")
    ScmSupplierPurchaseStrategy selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_purchase_strategy WHERE strategy_status = 'ACTIVE' "
            + "AND current_version_id IS NOT NULL ORDER BY priority DESC, id DESC")
    List<ScmSupplierPurchaseStrategy> selectActiveForResolve();
}
