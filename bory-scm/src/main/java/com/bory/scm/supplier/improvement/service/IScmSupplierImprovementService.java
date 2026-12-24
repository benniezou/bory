package com.bory.scm.supplier.improvement.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementPlan;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.ActionCreateRequest;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.ActionSubmitRequest;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.PlanCreateRequest;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.PlanQuery;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.VerificationCreateRequest;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.ActionVO;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.PlanDetailVO;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.PlanVO;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.VerificationVO;

public interface IScmSupplierImprovementService
{
    IPage<PlanVO> pagePlans(Page<ScmSupplierImprovementPlan> page, PlanQuery query);

    PlanDetailVO planDetail(Long planId);

    PlanDetailVO createPlan(PlanCreateRequest request, Long operatorId);

    ActionVO addAction(Long planId, ActionCreateRequest request, Long operatorId);

    ActionVO submitAction(Long planId, Long actionId, ActionSubmitRequest request, Long operatorId);

    VerificationVO addVerification(Long planId, VerificationCreateRequest request, Long operatorId);

    PlanVO closePlan(Long planId, Long operatorId);

    PlanVO cancelPlan(Long planId, Long operatorId);
}
