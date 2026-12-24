package com.bory.web.controller.scm.supplier.improvement;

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
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos;
import com.bory.scm.supplier.improvement.service.IScmSupplierImprovementService;

import jakarta.validation.Valid;

/**
 * SCM G12 供应商改善计划接口。
 */
@RestController
@RequestMapping("/scm/supplier/improvement")
public class ScmSupplierImprovementController extends BaseController
{
    private final IScmSupplierImprovementService improvementService;

    public ScmSupplierImprovementController(IScmSupplierImprovementService improvementService)
    {
        this.improvementService = improvementService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:improvement:plan:list')")
    @GetMapping("/plan/list")
    public TableDataInfo listPlans(ScmSupplierImprovementDtos.PlanQuery query)
    {
        return getDataTable(improvementService.pagePlans(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:improvement:plan:query')")
    @GetMapping("/plan/{planId}")
    public AjaxResult getPlan(@PathVariable Long planId)
    {
        return success(improvementService.planDetail(planId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:improvement:plan:add')")
    @RepeatSubmit(interval = 5000, message = "改善计划正在保存，请勿重复提交")
    @Log(title = "SCM供应商改善计划", businessType = BusinessType.INSERT)
    @PostMapping("/plan")
    public AjaxResult addPlan(@Valid @RequestBody ScmSupplierImprovementDtos.PlanCreateRequest request)
    {
        return success(improvementService.createPlan(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:improvement:action:add')")
    @RepeatSubmit(interval = 5000, message = "改善行动正在保存，请勿重复提交")
    @Log(title = "SCM供应商改善行动", businessType = BusinessType.INSERT)
    @PostMapping("/plan/{planId}/action")
    public AjaxResult addAction(@PathVariable Long planId,
            @Valid @RequestBody ScmSupplierImprovementDtos.ActionCreateRequest request)
    {
        return success(improvementService.addAction(planId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:improvement:action:submit')")
    @RepeatSubmit(interval = 5000, message = "改善行动正在提交，请勿重复提交")
    @Log(title = "SCM供应商改善行动", businessType = BusinessType.UPDATE)
    @PostMapping("/plan/{planId}/action/{actionId}/submit")
    public AjaxResult submitAction(@PathVariable Long planId, @PathVariable Long actionId,
            @Valid @RequestBody ScmSupplierImprovementDtos.ActionSubmitRequest request)
    {
        return success(improvementService.submitAction(planId, actionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:improvement:verification:add')")
    @RepeatSubmit(interval = 5000, message = "改善验证正在保存，请勿重复提交")
    @Log(title = "SCM供应商改善验证", businessType = BusinessType.INSERT)
    @PostMapping("/plan/{planId}/verification")
    public AjaxResult addVerification(@PathVariable Long planId,
            @Valid @RequestBody ScmSupplierImprovementDtos.VerificationCreateRequest request)
    {
        return success(improvementService.addVerification(planId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:improvement:plan:close')")
    @RepeatSubmit(interval = 5000, message = "改善计划正在关闭，请勿重复提交")
    @Log(title = "SCM供应商改善计划", businessType = BusinessType.UPDATE)
    @PostMapping("/plan/{planId}/close")
    public AjaxResult closePlan(@PathVariable Long planId)
    {
        return success(improvementService.closePlan(planId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:improvement:plan:cancel')")
    @RepeatSubmit(interval = 5000, message = "改善计划正在取消，请勿重复提交")
    @Log(title = "SCM供应商改善计划", businessType = BusinessType.UPDATE)
    @PostMapping("/plan/{planId}/cancel")
    public AjaxResult cancelPlan(@PathVariable Long planId)
    {
        return success(improvementService.cancelPlan(planId, getUserId()));
    }
}
