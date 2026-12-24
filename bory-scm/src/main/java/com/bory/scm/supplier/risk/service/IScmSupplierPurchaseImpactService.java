package com.bory.scm.supplier.risk.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.risk.domain.ScmSupplierPurchaseImpact;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.ImpactDecisionRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.ImpactItemDecisionRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.ImpactQuery;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.PurchaseImpactCreateRequest;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.ImpactDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.ImpactItemVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.ImpactVO;

public interface IScmSupplierPurchaseImpactService
{
    IPage<ImpactVO> pageImpacts(Page<ScmSupplierPurchaseImpact> page, ImpactQuery query);

    ImpactDetailVO impactDetail(Long impactId);

    ImpactDetailVO createImpact(PurchaseImpactCreateRequest request, Long operatorId);

    ImpactVO updateImpactDecision(Long impactId, ImpactDecisionRequest request, Long operatorId);

    ImpactItemVO updateImpactItemDecision(Long impactId, Long itemId, ImpactItemDecisionRequest request,
            Long operatorId);
}
