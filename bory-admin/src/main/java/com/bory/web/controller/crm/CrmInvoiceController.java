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
import com.bory.crm.invoice.dto.CrmInvoiceDtos;
import com.bory.crm.invoice.service.ICrmInvoiceService;
import jakarta.validation.Valid;

/**
 * CRM-06 发票管理（开票申请/审批/ERP 发票及业务关联只读查询）。
 */
@RestController
@RequestMapping("/crm/invoice")
public class CrmInvoiceController extends BaseController
{
    private final ICrmInvoiceService invoiceService;

    public CrmInvoiceController(ICrmInvoiceService invoiceService)
    {
        this.invoiceService = invoiceService;
    }

    @PreAuthorize("@ss.hasPermi('crm:invoice:list')")
    @GetMapping("/application/list")
    public TableDataInfo pageApplications(CrmInvoiceDtos.Query query)
    {
        return getDataTable(invoiceService.pageApplications(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:invoice:list')")
    @GetMapping("/application/{id}")
    public AjaxResult getApplication(@PathVariable Long id)
    {
        return success(invoiceService.getApplication(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:invoice:list')")
    @RepeatSubmit
    @Log(title = "开票申请", businessType = BusinessType.INSERT)
    @PostMapping("/application")
    public AjaxResult addApplication(@Valid @RequestBody CrmInvoiceDtos.SaveRequest request)
    {
        return success(invoiceService.createApplication(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:invoice:list')")
    @RepeatSubmit
    @Log(title = "开票申请", businessType = BusinessType.UPDATE)
    @PutMapping("/application/{id}")
    public AjaxResult editApplication(@PathVariable Long id,
            @Valid @RequestBody CrmInvoiceDtos.SaveRequest request)
    {
        return success(invoiceService.updateApplication(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:invoice:list')")
    @RepeatSubmit
    @Log(title = "开票申请-提交", businessType = BusinessType.UPDATE)
    @PostMapping("/application/{id}/submit")
    public AjaxResult submitApplication(@PathVariable Long id,
            @Valid @RequestBody CrmInvoiceDtos.SubmitRequest request)
    {
        return success(invoiceService.submitApplication(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:invoice:approve')")
    @RepeatSubmit
    @Log(title = "开票申请-审批通过", businessType = BusinessType.UPDATE)
    @PostMapping("/application/{id}/approve")
    public AjaxResult approveApplication(@PathVariable Long id,
            @Valid @RequestBody CrmInvoiceDtos.ApproveRequest request)
    {
        return success(invoiceService.approveApplication(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:invoice:approve')")
    @RepeatSubmit
    @Log(title = "开票申请-审批驳回", businessType = BusinessType.UPDATE)
    @PostMapping("/application/{id}/reject")
    public AjaxResult rejectApplication(@PathVariable Long id,
            @Valid @RequestBody CrmInvoiceDtos.RejectRequest request)
    {
        return success(invoiceService.rejectApplication(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:invoice:list')")
    @GetMapping("/sync/list")
    public TableDataInfo pageSync(CrmInvoiceDtos.SyncQuery query)
    {
        return getDataTable(invoiceService.pageSync(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:invoice:list')")
    @GetMapping("/relation/list")
    public TableDataInfo pageRelations(CrmInvoiceDtos.RelationQuery query)
    {
        return getDataTable(invoiceService.pageRelations(startPage(), query));
    }
}
