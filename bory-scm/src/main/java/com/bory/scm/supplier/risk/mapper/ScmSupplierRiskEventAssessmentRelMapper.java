package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEventAssessmentRel;

public interface ScmSupplierRiskEventAssessmentRelMapper extends BaseMapper<ScmSupplierRiskEventAssessmentRel>
{
    @Select("SELECT * FROM scm_supplier_risk_event_assessment_rel WHERE assessment_id = #{assessmentId} "
            + "ORDER BY id ASC")
    List<ScmSupplierRiskEventAssessmentRel> selectByAssessmentId(@Param("assessmentId") Long assessmentId);

    @Select("SELECT * FROM scm_supplier_risk_event_assessment_rel WHERE risk_event_id = #{eventId} "
            + "ORDER BY id ASC")
    List<ScmSupplierRiskEventAssessmentRel> selectByEventId(@Param("eventId") Long eventId);
}
