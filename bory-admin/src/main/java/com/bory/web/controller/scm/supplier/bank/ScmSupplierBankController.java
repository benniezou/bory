package com.bory.web.controller.scm.supplier.bank;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.bank.dto.ScmSupplierBankDtos;
import com.bory.scm.supplier.bank.service.IScmSupplierBankService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SCM G06 供应商银行账户接口。
 */
@RestController
@RequestMapping("/scm/supplier/bank")
public class ScmSupplierBankController extends BaseController
{
    private final IScmSupplierBankService bankService;

    public ScmSupplierBankController(IScmSupplierBankService bankService)
    {
        this.bankService = bankService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:account:list')")
    @GetMapping("/account/list")
    public TableDataInfo listAccounts(ScmSupplierBankDtos.AccountQuery query)
    {
        return getDataTable(bankService.pageAccounts(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:account:query')")
    @GetMapping("/account/{accountId}")
    public AjaxResult getAccount(@PathVariable Long accountId)
    {
        return success(bankService.accountDetail(accountId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:account:query')")
    @GetMapping("/account/{accountId}/versions")
    public AjaxResult listVersions(@PathVariable Long accountId)
    {
        return success(bankService.listVersions(accountId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:change:list')")
    @GetMapping("/change/list")
    public TableDataInfo listChanges(ScmSupplierBankDtos.ChangeQuery query)
    {
        return getDataTable(bankService.pageChanges(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:change:query')")
    @GetMapping("/change/{changeId}")
    public AjaxResult getChange(@PathVariable Long changeId)
    {
        return success(bankService.changeDetail(changeId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:change:query')")
    @GetMapping("/change/{changeId}/reviews")
    public AjaxResult listReviews(@PathVariable Long changeId)
    {
        return success(bankService.listReviews(changeId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:change:add')")
    @RepeatSubmit(interval = 5000, message = "银行账户变更申请正在保存，请勿重复提交")
    @Log(title = "SCM供应商银行账户变更", businessType = BusinessType.INSERT)
    @PostMapping("/change")
    public AjaxResult addChange(@Valid @RequestBody ScmSupplierBankDtos.ChangeSaveRequest request)
    {
        return success(bankService.createChange(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:change:edit')")
    @RepeatSubmit(interval = 5000, message = "银行账户变更申请正在保存，请勿重复提交")
    @Log(title = "SCM供应商银行账户变更", businessType = BusinessType.UPDATE)
    @PutMapping("/change/{changeId}")
    public AjaxResult editChange(@PathVariable Long changeId,
            @Valid @RequestBody ScmSupplierBankDtos.ChangeSaveRequest request)
    {
        return success(bankService.updateChange(changeId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:change:submit')")
    @RepeatSubmit(interval = 5000, message = "银行账户变更申请正在提交，请勿重复提交")
    @Log(title = "SCM供应商银行账户变更", businessType = BusinessType.UPDATE)
    @PostMapping("/change/{changeId}/submit")
    public AjaxResult submitChange(@PathVariable Long changeId)
    {
        return success(bankService.submitChange(changeId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:change:cancel')")
    @RepeatSubmit(interval = 5000, message = "银行账户变更申请正在取消，请勿重复提交")
    @Log(title = "SCM供应商银行账户变更", businessType = BusinessType.UPDATE)
    @PostMapping("/change/{changeId}/cancel")
    public AjaxResult cancelChange(@PathVariable Long changeId,
            @Valid @RequestBody(required = false) ScmSupplierBankDtos.ChangeActionRequest request)
    {
        return success(bankService.cancelChange(changeId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:change:review')")
    @RepeatSubmit(interval = 5000, message = "银行账户变更申请正在审核，请勿重复提交")
    @Log(title = "SCM供应商银行账户变更", businessType = BusinessType.UPDATE)
    @PostMapping("/change/{changeId}/review")
    public AjaxResult reviewChange(@PathVariable Long changeId,
            @Valid @RequestBody ScmSupplierBankDtos.ChangeReviewRequest request)
    {
        return success(bankService.reviewChange(changeId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:bank:change:apply')")
    @RepeatSubmit(interval = 5000, message = "银行账户变更申请正在应用，请勿重复提交")
    @Log(title = "SCM供应商银行账户变更", businessType = BusinessType.UPDATE)
    @PostMapping("/change/{changeId}/apply")
    public AjaxResult applyChange(@PathVariable Long changeId)
    {
        return success(bankService.applyChange(changeId, getUserId()));
    }
}
