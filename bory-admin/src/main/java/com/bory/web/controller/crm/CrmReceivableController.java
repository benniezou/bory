package com.bory.web.controller.crm;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.crm.receivable.dto.CrmReceivableDtos;
import com.bory.crm.receivable.service.ICrmReceivableService;
import jakarta.validation.Valid;

/**
 * CRM-05 应收与回款（应收计划 / 调整 / 付款申报 / 催收 / 逾期 / ERP 到账只读）。
 */
@RestController
@RequestMapping("/crm/receivable")
public class CrmReceivableController extends BaseController
{
    private final ICrmReceivableService receivableService;

    public CrmReceivableController(ICrmReceivableService receivableService)
    {
        this.receivableService = receivableService;
    }

    // ==================== 应收计划 ====================

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @GetMapping("/plan/list")
    public TableDataInfo pagePlans(CrmReceivableDtos.PlanQuery query)
    {
        return getDataTable(receivableService.pagePlans(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @GetMapping("/plan/{id}")
    public AjaxResult getPlan(@PathVariable Long id)
    {
        return success(receivableService.getPlan(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:adjust')")
    @RepeatSubmit
    @Log(title = "应收计划", businessType = BusinessType.INSERT)
    @PostMapping("/plan")
    public AjaxResult addPlan(@Valid @RequestBody CrmReceivableDtos.PlanSaveRequest request)
    {
        return success(receivableService.createPlan(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:adjust')")
    @RepeatSubmit
    @Log(title = "应收计划", businessType = BusinessType.UPDATE)
    @PutMapping("/plan/{id}")
    public AjaxResult editPlan(@PathVariable Long id, @Valid @RequestBody CrmReceivableDtos.PlanSaveRequest request)
    {
        return success(receivableService.updatePlan(id, request, getUserId()));
    }

    // ==================== 应收计划调整 ====================

    @PreAuthorize("@ss.hasPermi('crm:receivable:adjust')")
    @RepeatSubmit
    @Log(title = "应收计划调整", businessType = BusinessType.INSERT)
    @PostMapping("/plan/{id}/adjustment")
    public AjaxResult addAdjustment(@PathVariable Long id,
            @Valid @RequestBody CrmReceivableDtos.AdjustmentCreateRequest request)
    {
        return success(receivableService.createAdjustment(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @GetMapping("/adjustment/list")
    public TableDataInfo pageAdjustments(CrmReceivableDtos.AdjustmentQuery query)
    {
        return getDataTable(receivableService.pageAdjustments(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @GetMapping("/adjustment/{id}")
    public AjaxResult getAdjustment(@PathVariable Long id)
    {
        return success(receivableService.getAdjustment(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:adjust')")
    @RepeatSubmit
    @Log(title = "应收计划调整-审批", businessType = BusinessType.UPDATE)
    @PostMapping("/adjustment/{id}/approve")
    public AjaxResult approveAdjustment(@PathVariable Long id,
            @RequestBody(required = false) @Valid CrmReceivableDtos.AdjustmentApproveRequest request)
    {
        return success(receivableService.approveAdjustment(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:adjust')")
    @RepeatSubmit
    @Log(title = "应收计划调整-应用", businessType = BusinessType.UPDATE)
    @PostMapping("/adjustment/{id}/apply")
    public AjaxResult applyAdjustment(@PathVariable Long id)
    {
        return success(receivableService.applyAdjustment(id, getUserId()));
    }

    // ==================== 客户付款申报 ====================

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @RepeatSubmit
    @Log(title = "客户付款申报", businessType = BusinessType.INSERT)
    @PostMapping("/payment/record")
    public AjaxResult recordPayment(@Valid @RequestBody CrmReceivableDtos.PaymentRecordRequest request)
    {
        return success(receivableService.createPayment(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @GetMapping("/payment/list")
    public TableDataInfo pagePayments(CrmReceivableDtos.PaymentQuery query)
    {
        return getDataTable(receivableService.pagePayments(startPage(), query));
    }

    // ==================== 应收催收跟进 ====================

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @RepeatSubmit
    @Log(title = "应收催收跟进", businessType = BusinessType.INSERT)
    @PostMapping("/collection/followup")
    public AjaxResult addCollectionFollowup(
            @Valid @RequestBody CrmReceivableDtos.CollectionFollowupCreateRequest request)
    {
        return success(receivableService.createCollectionFollowup(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @GetMapping("/collection/followup/list")
    public TableDataInfo pageCollectionFollowups(CrmReceivableDtos.CollectionFollowupQuery query)
    {
        return getDataTable(receivableService.pageCollectionFollowups(startPage(), query));
    }

    // ==================== 逾期应收 ====================

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @GetMapping("/overdue/list")
    public TableDataInfo pageOverdue(CrmReceivableDtos.OverdueQuery query)
    {
        return getDataTable(receivableService.pageOverdue(startPage(), query));
    }

    // ==================== ERP 同步数据（只读） ====================

    /** 补充只读列表：ERP 正式应收同步快照（不改变 09.6 既定路径）。 */
    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @GetMapping("/receivable-sync/list")
    public TableDataInfo pageReceivables(CrmReceivableDtos.ReceivableSyncQuery query)
    {
        return getDataTable(receivableService.pageReceivables(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @GetMapping("/receipt/list")
    public TableDataInfo pageReceipts(CrmReceivableDtos.ReceiptSyncQuery query)
    {
        return getDataTable(receivableService.pageReceipts(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:receivable:list')")
    @GetMapping("/receipt/allocation/list")
    public TableDataInfo pageAllocations(CrmReceivableDtos.ReceiptAllocationSyncQuery query)
    {
        return getDataTable(receivableService.pageAllocations(startPage(), query));
    }
}
