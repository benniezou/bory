package com.bory.scm.supplier.strategy.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategyScope;

public interface ScmSupplierPurchaseStrategyScopeMapper
        extends BaseMapper<ScmSupplierPurchaseStrategyScope>
{
    @Select("SELECT * FROM scm_supplier_purchase_strategy_scope WHERE strategy_version_id = #{versionId} ORDER BY id ASC")
    List<ScmSupplierPurchaseStrategyScope> selectByVersionId(@Param("versionId") Long versionId);
}
