package com.bory.scm.supplier.improvement.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementPlan;

public interface ScmSupplierImprovementPlanMapper extends BaseMapper<ScmSupplierImprovementPlan>
{
    @Select("SELECT * FROM scm_supplier_improvement_plan WHERE id = #{id} FOR UPDATE")
    ScmSupplierImprovementPlan selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COUNT(1) FROM scm_supplier_improvement_plan "
            + "WHERE supplier_id = #{supplierId} AND source_type = #{sourceType} "
            + "AND source_id = #{sourceId} AND improvement_type = #{improvementType} "
            + "AND plan_status NOT IN ('CLOSED', 'CANCELLED')")
    int countActiveBySource(@Param("supplierId") Long supplierId,
            @Param("sourceType") String sourceType, @Param("sourceId") Long sourceId,
            @Param("improvementType") String improvementType);
}
