package com.bory.scm.supplier.performance.mapper;

import java.time.LocalDate;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAssessment;

public interface ScmSupplierPerformanceAssessmentMapper
        extends BaseMapper<ScmSupplierPerformanceAssessment>
{
    @Select("SELECT * FROM scm_supplier_performance_assessment WHERE id = #{id} FOR UPDATE")
    ScmSupplierPerformanceAssessment selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT id FROM scm_supplier_performance_assessment WHERE supplier_id = #{supplierId} "
            + "AND assessment_scope = #{assessmentScope} AND business_scope_code = #{businessScopeCode} "
            + "AND assessment_status = 'APPROVED' AND is_voided = 0 AND period_end < #{periodStart} "
            + "ORDER BY period_end DESC, id DESC LIMIT 1")
    Long selectPreviousApproved(@Param("supplierId") Long supplierId,
            @Param("assessmentScope") String assessmentScope,
            @Param("businessScopeCode") String businessScopeCode,
            @Param("periodStart") LocalDate periodStart);
}
