package com.bory.scm.supplier.performance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAdjustment;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAssessment;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceRule;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AdjustmentCreateRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AdjustmentQuery;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AdjustmentReviewRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AssessmentCreateRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AssessmentQuery;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.RuleCreateRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.RuleQuery;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.AdjustmentVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.AssessmentDetailVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.AssessmentVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.RuleDetailVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.RuleVO;

public interface IScmSupplierPerformanceService
{
    IPage<RuleVO> pageRules(Page<ScmSupplierPerformanceRule> page, RuleQuery query);

    RuleDetailVO ruleDetail(Long ruleId);

    RuleDetailVO createRule(RuleCreateRequest request, Long operatorId);

    RuleDetailVO activateRule(Long ruleId, Long operatorId);

    IPage<AssessmentVO> pageAssessments(Page<ScmSupplierPerformanceAssessment> page,
            AssessmentQuery query);

    AssessmentDetailVO assessmentDetail(Long assessmentId);

    AssessmentDetailVO createAssessment(AssessmentCreateRequest request, Long operatorId);

    AssessmentVO confirmAssessment(Long assessmentId, Long operatorId);

    AssessmentVO voidAssessment(Long assessmentId, Long operatorId);

    IPage<AdjustmentVO> pageAdjustments(Page<ScmSupplierPerformanceAdjustment> page,
            AdjustmentQuery query);

    AdjustmentVO createAdjustment(AdjustmentCreateRequest request, Long operatorId);

    AdjustmentVO reviewAdjustment(Long adjustmentId, AdjustmentReviewRequest request, Long operatorId);
}
