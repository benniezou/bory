package com.bory.web.controller.scm.supplier.allocation;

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
import com.bory.scm.supplier.allocation.dto.ScmSupplierAllocationDtos;
import com.bory.scm.supplier.allocation.service.IScmSupplierPurchaseAllocationService;

import jakarta.validation.Valid;

/**
 * SCM G11 供应商采购份额策略接口。
 */
@RestController
@RequestMapping("/scm/supplier/allocation")
public class ScmSupplierPurchaseAllocationController extends BaseController
{
    private final IScmSupplierPurchaseAllocationService allocationService;

    public ScmSupplierPurchaseAllocationController(
            IScmSupplierPurchaseAllocationService allocationService)
    {
        this.allocationService = allocationService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:allocation:policy:list')")
    @GetMapping("/policy/list")
    public TableDataInfo listPolicies(ScmSupplierAllocationDtos.PolicyQuery query)
    {
        return getDataTable(allocationService.pagePolicies(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:allocation:policy:query')")
    @GetMapping("/policy/{policyId}")
    public AjaxResult getPolicy(@PathVariable Long policyId)
    {
        return success(allocationService.policyDetail(policyId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:allocation:policy:add')")
    @RepeatSubmit(interval = 5000, message = "采购份额策略正在保存，请勿重复提交")
    @Log(title = "SCM供应商采购份额策略", businessType = BusinessType.INSERT)
    @PostMapping("/policy")
    public AjaxResult addPolicy(
            @Valid @RequestBody ScmSupplierAllocationDtos.PolicyCreateRequest request)
    {
        return success(allocationService.createPolicy(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:allocation:version:list')")
    @GetMapping("/policy/{policyId}/versions")
    public AjaxResult listVersions(@PathVariable Long policyId)
    {
        return success(allocationService.policyVersions(policyId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:allocation:version:query')")
    @GetMapping("/version/{versionId}")
    public AjaxResult getVersion(@PathVariable Long versionId)
    {
        return success(allocationService.policyVersionDetail(versionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:allocation:version:add')")
    @RepeatSubmit(interval = 5000, message = "采购份额策略版本正在保存，请勿重复提交")
    @Log(title = "SCM供应商采购份额策略版本", businessType = BusinessType.INSERT)
    @PostMapping("/policy/{policyId}/version")
    public AjaxResult addVersion(@PathVariable Long policyId,
            @Valid @RequestBody ScmSupplierAllocationDtos.PolicyVersionCreateRequest request)
    {
        return success(allocationService.createPolicyVersion(policyId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:allocation:version:publish')")
    @RepeatSubmit(interval = 5000, message = "采购份额策略版本正在发布，请勿重复提交")
    @Log(title = "SCM供应商采购份额策略版本", businessType = BusinessType.UPDATE)
    @PostMapping("/policy/{policyId}/version/{versionId}/publish")
    public AjaxResult publishVersion(@PathVariable Long policyId, @PathVariable Long versionId)
    {
        return success(allocationService.publishPolicyVersion(policyId, versionId, getUserId()));
    }
}
