package com.bory.scm.supplier.risk.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskAssessment;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.AssessmentCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.AssessmentQuery;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.AssessmentDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.AssessmentVO;

public interface IScmSupplierRiskAssessmentService
{
    IPage<AssessmentVO> pageAssessments(Page<ScmSupplierRiskAssessment> page, AssessmentQuery query);

    AssessmentDetailVO assessmentDetail(Long assessmentId);

    AssessmentDetailVO createAssessment(AssessmentCreateRequest request, Long operatorId);

    AssessmentVO confirmAssessment(Long assessmentId, Long operatorId);
}
