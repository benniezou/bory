package com.bory.scm.supplier.strategy.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategyVersion;

public interface ScmSupplierPurchaseStrategyVersionMapper
        extends BaseMapper<ScmSupplierPurchaseStrategyVersion>
{
    @Select("SELECT * FROM scm_supplier_purchase_strategy_version WHERE id = #{id} FOR UPDATE")
    ScmSupplierPurchaseStrategyVersion selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COALESCE(MAX(version_no), 0) FROM scm_supplier_purchase_strategy_version WHERE strategy_id = #{strategyId}")
    int selectMaxVersionNo(@Param("strategyId") Long strategyId);

    @Select("SELECT * FROM scm_supplier_purchase_strategy_version WHERE strategy_id = #{strategyId} "
            + "AND version_status = 'ACTIVE' FOR UPDATE")
    List<ScmSupplierPurchaseStrategyVersion> selectActiveByStrategyIdForUpdate(
            @Param("strategyId") Long strategyId);

    @Select("SELECT * FROM scm_supplier_purchase_strategy_version WHERE strategy_id = #{strategyId} ORDER BY version_no DESC")
    List<ScmSupplierPurchaseStrategyVersion> selectByStrategyId(@Param("strategyId") Long strategyId);
}
