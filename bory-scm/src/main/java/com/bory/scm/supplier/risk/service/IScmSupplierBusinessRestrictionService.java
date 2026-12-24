package com.bory.scm.supplier.risk.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestriction;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.OperationReasonRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RestrictionCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RestrictionQuery;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RestrictionReleaseRequest;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RestrictionDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RestrictionVO;

public interface IScmSupplierBusinessRestrictionService
{
    IPage<RestrictionVO> pageRestrictions(Page<ScmSupplierBusinessRestriction> page, RestrictionQuery query);

    RestrictionDetailVO restrictionDetail(Long restrictionId);

    RestrictionDetailVO createRestriction(RestrictionCreateRequest request, Long operatorId);

    RestrictionDetailVO activateRestriction(Long restrictionId, OperationReasonRequest request, Long operatorId);

    RestrictionDetailVO requestRelease(Long restrictionId, RestrictionReleaseRequest request, Long operatorId);

    RestrictionDetailVO releaseRestriction(Long restrictionId, RestrictionReleaseRequest request, Long operatorId);

    RestrictionDetailVO cancelRestriction(Long restrictionId, OperationReasonRequest request, Long operatorId);

    RestrictionDetailVO expireRestriction(Long restrictionId, OperationReasonRequest request, Long operatorId);
}
