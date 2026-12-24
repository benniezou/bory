package com.bory.scm.supplier.delivery.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryPlanVersion;

public interface ScmSupplierDeliveryPlanVersionMapper extends BaseMapper<ScmSupplierDeliveryPlanVersion>
{
    @Select("SELECT * FROM scm_supplier_delivery_plan_version WHERE plan_id = #{planId} "
            + "ORDER BY version_no, id")
    List<ScmSupplierDeliveryPlanVersion> selectByPlanId(@Param("planId") Long planId);

    @Select("SELECT COALESCE(MAX(version_no), 0) FROM scm_supplier_delivery_plan_version "
            + "WHERE plan_id = #{planId}")
    int selectMaxVersionNo(@Param("planId") Long planId);
}
