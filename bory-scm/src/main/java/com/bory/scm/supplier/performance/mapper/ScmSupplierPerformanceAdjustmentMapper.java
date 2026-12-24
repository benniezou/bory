package com.bory.scm.supplier.performance.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAdjustment;

public interface ScmSupplierPerformanceAdjustmentMapper extends BaseMapper<ScmSupplierPerformanceAdjustment>
{
    @Select("SELECT * FROM scm_supplier_performance_adjustment WHERE id = #{id} FOR UPDATE")
    ScmSupplierPerformanceAdjustment selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_performance_adjustment WHERE assessment_id = #{assessmentId} ORDER BY id ASC")
    List<ScmSupplierPerformanceAdjustment> selectByAssessmentId(@Param("assessmentId") Long assessmentId);
}
