package com.bory.scm.supplier.risk.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskAssessment;

public interface ScmSupplierRiskAssessmentMapper extends BaseMapper<ScmSupplierRiskAssessment>
{
    @Select("SELECT * FROM scm_supplier_risk_assessment WHERE id = #{id} FOR UPDATE")
    ScmSupplierRiskAssessment selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_risk_assessment WHERE target_type = #{targetType} "
            + "AND target_id = #{targetId} ORDER BY assessed_at DESC, id DESC LIMIT 1")
    ScmSupplierRiskAssessment selectLatestByTarget(@Param("targetType") String targetType,
            @Param("targetId") Long targetId);

    @Select("SELECT * FROM scm_supplier_risk_assessment WHERE supplier_id = #{supplierId} "
            + "ORDER BY assessed_at DESC, id DESC LIMIT 1")
    ScmSupplierRiskAssessment selectLatestBySupplier(@Param("supplierId") Long supplierId);
}
