package com.bory.crm.receivable.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.crm.receivable.domain.CrmCollectionFollowup;
import com.bory.crm.receivable.domain.CrmPaymentRecord;
import com.bory.crm.receivable.domain.CrmReceiptAllocationSync;
import com.bory.crm.receivable.domain.CrmReceiptSync;
import com.bory.crm.receivable.domain.CrmReceivablePlan;
import com.bory.crm.receivable.domain.CrmReceivablePlanAdjustment;
import com.bory.crm.receivable.domain.CrmReceivableSync;
import com.bory.crm.receivable.dto.CrmReceivableDtos;
import com.bory.crm.receivable.vo.CrmCollectionFollowupVO;
import com.bory.crm.receivable.vo.CrmOverdueReceivableVO;
import com.bory.crm.receivable.vo.CrmPaymentRecordVO;
import com.bory.crm.receivable.vo.CrmReceiptAllocationSyncVO;
import com.bory.crm.receivable.vo.CrmReceiptSyncVO;
import com.bory.crm.receivable.vo.CrmReceivableAdjustmentVO;
import com.bory.crm.receivable.vo.CrmReceivablePlanVO;
import com.bory.crm.receivable.vo.CrmReceivableSyncVO;

/**
 * CRM-05 应收与回款服务。
 */
public interface ICrmReceivableService
{
    IPage<CrmReceivablePlanVO> pagePlans(Page<CrmReceivablePlan> page, CrmReceivableDtos.PlanQuery query);

    CrmReceivablePlanVO getPlan(Long id);

    CrmReceivablePlanVO createPlan(CrmReceivableDtos.PlanSaveRequest request, Long operatorId);

    CrmReceivablePlanVO updatePlan(Long id, CrmReceivableDtos.PlanSaveRequest request, Long operatorId);

    CrmReceivableAdjustmentVO createAdjustment(Long planId, CrmReceivableDtos.AdjustmentCreateRequest request,
            Long operatorId);

    IPage<CrmReceivableAdjustmentVO> pageAdjustments(Page<CrmReceivablePlanAdjustment> page,
            CrmReceivableDtos.AdjustmentQuery query);

    CrmReceivableAdjustmentVO getAdjustment(Long id);

    CrmReceivableAdjustmentVO approveAdjustment(Long id, CrmReceivableDtos.AdjustmentApproveRequest request,
            Long operatorId);

    CrmReceivableAdjustmentVO applyAdjustment(Long id, Long operatorId);

    CrmPaymentRecordVO createPayment(CrmReceivableDtos.PaymentRecordRequest request, Long operatorId);

    IPage<CrmPaymentRecordVO> pagePayments(Page<CrmPaymentRecord> page, CrmReceivableDtos.PaymentQuery query);

    CrmCollectionFollowupVO createCollectionFollowup(CrmReceivableDtos.CollectionFollowupCreateRequest request,
            Long operatorId);

    IPage<CrmCollectionFollowupVO> pageCollectionFollowups(Page<CrmCollectionFollowup> page,
            CrmReceivableDtos.CollectionFollowupQuery query);

    IPage<CrmOverdueReceivableVO> pageOverdue(Page<CrmReceivablePlan> page, CrmReceivableDtos.OverdueQuery query);

    IPage<CrmReceivableSyncVO> pageReceivables(Page<CrmReceivableSync> page,
            CrmReceivableDtos.ReceivableSyncQuery query);

    IPage<CrmReceiptSyncVO> pageReceipts(Page<CrmReceiptSync> page, CrmReceivableDtos.ReceiptSyncQuery query);

    IPage<CrmReceiptAllocationSyncVO> pageAllocations(Page<CrmReceiptAllocationSync> page,
            CrmReceivableDtos.ReceiptAllocationSyncQuery query);
}
