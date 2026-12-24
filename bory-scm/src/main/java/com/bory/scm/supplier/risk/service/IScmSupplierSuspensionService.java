package com.bory.scm.supplier.risk.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspension;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.OperationReasonRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.SuspensionCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.SuspensionQuery;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.SuspensionDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.SuspensionVO;

public interface IScmSupplierSuspensionService
{
    IPage<SuspensionVO> pageSuspensions(Page<ScmSupplierSuspension> page, SuspensionQuery query);

    SuspensionDetailVO suspensionDetail(Long suspensionId);

    SuspensionDetailVO createSuspension(SuspensionCreateRequest request, Long operatorId);

    SuspensionDetailVO approveSuspension(Long suspensionId, OperationReasonRequest request, Long operatorId);

    SuspensionDetailVO rejectSuspension(Long suspensionId, OperationReasonRequest request, Long operatorId);

    SuspensionDetailVO cancelSuspension(Long suspensionId, OperationReasonRequest request, Long operatorId);

    SuspensionDetailVO requestRestore(Long suspensionId, OperationReasonRequest request, Long operatorId);

    SuspensionDetailVO approveRestore(Long suspensionId, OperationReasonRequest request, Long operatorId);
}
