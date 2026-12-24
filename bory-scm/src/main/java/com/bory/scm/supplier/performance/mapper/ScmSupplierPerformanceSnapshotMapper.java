package com.bory.scm.supplier.performance.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceSnapshot;

public interface ScmSupplierPerformanceSnapshotMapper extends BaseMapper<ScmSupplierPerformanceSnapshot>
{
    @Select("SELECT * FROM scm_supplier_performance_snapshot WHERE assessment_id = #{assessmentId} ORDER BY id ASC")
    List<ScmSupplierPerformanceSnapshot> selectByAssessmentId(@Param("assessmentId") Long assessmentId);
}
