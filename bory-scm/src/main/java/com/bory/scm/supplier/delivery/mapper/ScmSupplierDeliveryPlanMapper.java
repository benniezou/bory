package com.bory.scm.supplier.delivery.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryPlan;

public interface ScmSupplierDeliveryPlanMapper extends BaseMapper<ScmSupplierDeliveryPlan>
{
    @Select("SELECT * FROM scm_supplier_delivery_plan WHERE id = #{id} FOR UPDATE")
    ScmSupplierDeliveryPlan selectByIdForUpdate(@Param("id") Long id);
}
