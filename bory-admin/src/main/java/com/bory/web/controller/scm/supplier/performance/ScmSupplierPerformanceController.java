package com.bory.web.controller.scm.supplier.performance;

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
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos;
import com.bory.scm.supplier.performance.service.IScmSupplierPerformanceService;

import jakarta.validation.Valid;

/**
 * SCM G10 供应商绩效管理接口。
 */
@RestController
@RequestMapping("/scm/supplier/performance")
public class ScmSupplierPerformanceController extends BaseController
{
    private final IScmSupplierPerformanceService performanceService;

    public ScmSupplierPerformanceController(IScmSupplierPerformanceService performanceService)
    {
        this.performanceService = performanceService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:rule:list')")
    @GetMapping("/rule/list")
    public TableDataInfo listRules(ScmSupplierPerformanceDtos.RuleQuery query)
    {
        return getDataTable(performanceService.pageRules(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:rule:query')")
    @GetMapping("/rule/{ruleId}")
    public AjaxResult getRule(@PathVariable Long ruleId)
    {
        return success(performanceService.ruleDetail(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:rule:add')")
    @RepeatSubmit(interval = 5000, message = "绩效规则正在保存，请勿重复提交")
    @Log(title = "SCM供应商绩效规则", businessType = BusinessType.INSERT)
    @PostMapping("/rule")
    public AjaxResult addRule(@Valid @RequestBody ScmSupplierPerformanceDtos.RuleCreateRequest request)
    {
        return success(performanceService.createRule(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:rule:activate')")
    @RepeatSubmit(interval = 5000, message = "绩效规则正在启用，请勿重复提交")
    @Log(title = "SCM供应商绩效规则", businessType = BusinessType.UPDATE)
    @PostMapping("/rule/{ruleId}/activate")
    public AjaxResult activateRule(@PathVariable Long ruleId)
    {
        return success(performanceService.activateRule(ruleId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:assessment:list')")
    @GetMapping("/assessment/list")
    public TableDataInfo listAssessments(ScmSupplierPerformanceDtos.AssessmentQuery query)
    {
        return getDataTable(performanceService.pageAssessments(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:assessment:query')")
    @GetMapping("/assessment/{assessmentId}")
    public AjaxResult getAssessment(@PathVariable Long assessmentId)
    {
        return success(performanceService.assessmentDetail(assessmentId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:assessment:add')")
    @RepeatSubmit(interval = 5000, message = "绩效评价正在计算，请勿重复提交")
    @Log(title = "SCM供应商绩效评价", businessType = BusinessType.INSERT)
    @PostMapping("/assessment")
    public AjaxResult addAssessment(
            @Valid @RequestBody ScmSupplierPerformanceDtos.AssessmentCreateRequest request)
    {
        return success(performanceService.createAssessment(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:assessment:confirm')")
    @RepeatSubmit(interval = 5000, message = "绩效评价正在确认，请勿重复提交")
    @Log(title = "SCM供应商绩效评价", businessType = BusinessType.UPDATE)
    @PostMapping("/assessment/{assessmentId}/confirm")
    public AjaxResult confirmAssessment(@PathVariable Long assessmentId)
    {
        return success(performanceService.confirmAssessment(assessmentId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:assessment:void')")
    @RepeatSubmit(interval = 5000, message = "绩效评价正在作废，请勿重复提交")
    @Log(title = "SCM供应商绩效评价", businessType = BusinessType.UPDATE)
    @PostMapping("/assessment/{assessmentId}/void")
    public AjaxResult voidAssessment(@PathVariable Long assessmentId)
    {
        return success(performanceService.voidAssessment(assessmentId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:adjustment:list')")
    @GetMapping("/adjustment/list")
    public TableDataInfo listAdjustments(ScmSupplierPerformanceDtos.AdjustmentQuery query)
    {
        return getDataTable(performanceService.pageAdjustments(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:adjustment:add')")
    @RepeatSubmit(interval = 5000, message = "绩效调整正在保存，请勿重复提交")
    @Log(title = "SCM供应商绩效调整", businessType = BusinessType.INSERT)
    @PostMapping("/adjustment")
    public AjaxResult addAdjustment(
            @Valid @RequestBody ScmSupplierPerformanceDtos.AdjustmentCreateRequest request)
    {
        return success(performanceService.createAdjustment(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:performance:adjustment:review')")
    @RepeatSubmit(interval = 5000, message = "绩效调整正在审核，请勿重复提交")
    @Log(title = "SCM供应商绩效调整", businessType = BusinessType.UPDATE)
    @PostMapping("/adjustment/{adjustmentId}/review")
    public AjaxResult reviewAdjustment(@PathVariable Long adjustmentId,
            @Valid @RequestBody ScmSupplierPerformanceDtos.AdjustmentReviewRequest request)
    {
        return success(performanceService.reviewAdjustment(adjustmentId, request, getUserId()));
    }
}
