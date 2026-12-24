package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskAssessmentItem;

public interface ScmSupplierRiskAssessmentItemMapper extends BaseMapper<ScmSupplierRiskAssessmentItem>
{
    @Select("SELECT * FROM scm_supplier_risk_assessment_item WHERE assessment_id = #{assessmentId} "
            + "ORDER BY id ASC")
    List<ScmSupplierRiskAssessmentItem> selectByAssessmentId(@Param("assessmentId") Long assessmentId);
}
