package com.bory.web.controller.scm.supplier.delivery;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos;
import com.bory.scm.supplier.delivery.service.IScmSupplierAsnService;
import com.bory.scm.supplier.delivery.service.IScmSupplierReceiptFeedbackService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/scm/supplier/asn")
public class ScmSupplierAsnController extends BaseController
{
    private final IScmSupplierAsnService asnService;
    private final IScmSupplierReceiptFeedbackService feedbackService;

    public ScmSupplierAsnController(IScmSupplierAsnService asnService,
            IScmSupplierReceiptFeedbackService feedbackService)
    {
        this.asnService = asnService;
        this.feedbackService = feedbackService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierDeliveryDtos.AsnQuery query)
    {
        return getDataTable(asnService.pageAsns(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:query')")
    @GetMapping("/{asnId}")
    public AjaxResult get(@PathVariable Long asnId)
    {
        return success(asnService.asnDetail(asnId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:asn:create')")
    @RepeatSubmit(interval = 5000, message = "ASN正在创建，请勿重复提交")
    @Log(title = "SCM供应商ASN", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierDeliveryDtos.AsnCreateRequest request)
    {
        return success(asnService.createAsn(request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:asn:submit')")
    @RepeatSubmit(interval = 5000, message = "ASN正在提交，请勿重复提交")
    @Log(title = "SCM供应商ASN", businessType = BusinessType.UPDATE)
    @PostMapping("/{asnId}/submit")
    public AjaxResult submit(@PathVariable Long asnId)
    {
        return success(asnService.submitAsn(asnId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:asn:revise')")
    @RepeatSubmit(interval = 5000, message = "ASN正在变更，请勿重复提交")
    @Log(title = "SCM供应商ASN", businessType = BusinessType.UPDATE)
    @PostMapping("/{asnId}/revise")
    public AjaxResult revise(@PathVariable Long asnId,
            @Valid @RequestBody ScmSupplierDeliveryDtos.AsnReviseRequest request)
    {
        return success(asnService.reviseAsn(asnId, request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:query')")
    @GetMapping("/{asnId}/receipt-feedback")
    public AjaxResult receiptFeedbackList(@PathVariable Long asnId)
    {
        return success(feedbackService.listByAsn(asnId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:receipt:feedback')")
    @RepeatSubmit(interval = 5000, message = "收货反馈正在处理，请勿重复提交")
    @Log(title = "SCM WMS收货反馈", businessType = BusinessType.INSERT)
    @PostMapping("/receipt-feedback")
    public AjaxResult recordReceiptFeedback(
            @Valid @RequestBody ScmSupplierDeliveryDtos.ReceiptFeedbackRequest request)
    {
        return success(feedbackService.recordFeedback(request));
    }
}
