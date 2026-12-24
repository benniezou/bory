package com.bory.web.controller.scm.supplier.risk;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos;
import com.bory.scm.supplier.risk.service.IScmSupplierBusinessRestrictionService;
import com.bory.scm.supplier.risk.service.IScmSupplierPurchaseImpactService;
import com.bory.scm.supplier.risk.service.IScmSupplierPurchasePermissionService;
import com.bory.scm.supplier.risk.service.IScmSupplierRiskAssessmentService;
import com.bory.scm.supplier.risk.service.IScmSupplierRiskEventService;
import com.bory.scm.supplier.risk.service.IScmSupplierRiskRuleService;
import com.bory.scm.supplier.risk.service.IScmSupplierSuspensionService;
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
 * SCM G09 供应商风险管理接口。
 */
@RestController
@RequestMapping("/scm/supplier/risk")
public class ScmSupplierRiskController extends BaseController
{
    private final IScmSupplierRiskRuleService ruleService;
    private final IScmSupplierRiskAssessmentService assessmentService;
    private final IScmSupplierRiskEventService eventService;
    private final IScmSupplierSuspensionService suspensionService;
    private final IScmSupplierBusinessRestrictionService restrictionService;
    private final IScmSupplierPurchaseImpactService impactService;
    private final IScmSupplierPurchasePermissionService permissionService;

    public ScmSupplierRiskController(IScmSupplierRiskRuleService ruleService,
            IScmSupplierRiskAssessmentService assessmentService,
            IScmSupplierRiskEventService eventService,
            IScmSupplierSuspensionService suspensionService,
            IScmSupplierBusinessRestrictionService restrictionService,
            IScmSupplierPurchaseImpactService impactService,
            IScmSupplierPurchasePermissionService permissionService)
    {
        this.ruleService = ruleService;
        this.assessmentService = assessmentService;
        this.eventService = eventService;
        this.suspensionService = suspensionService;
        this.restrictionService = restrictionService;
        this.impactService = impactService;
        this.permissionService = permissionService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:rule:list')")
    @GetMapping("/rule/list")
    public TableDataInfo listRules(ScmSupplierRiskDtos.RuleQuery query)
    {
        return getDataTable(ruleService.pageRules(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:rule:query')")
    @GetMapping("/rule/{ruleId}")
    public AjaxResult getRule(@PathVariable Long ruleId)
    {
        return success(ruleService.ruleDetail(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:rule:add')")
    @RepeatSubmit(interval = 5000, message = "风险规则正在保存，请勿重复提交")
    @Log(title = "SCM供应商风险规则", businessType = BusinessType.INSERT)
    @PostMapping("/rule")
    public AjaxResult addRule(@Valid @RequestBody ScmSupplierRiskDtos.RuleCreateRequest request)
    {
        return success(ruleService.createRule(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:rule:activate')")
    @RepeatSubmit(interval = 5000, message = "风险规则正在启用，请勿重复提交")
    @Log(title = "SCM供应商风险规则", businessType = BusinessType.UPDATE)
    @PostMapping("/rule/{ruleId}/activate")
    public AjaxResult activateRule(@PathVariable Long ruleId)
    {
        return success(ruleService.activateRule(ruleId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:trigger:list')")
    @GetMapping("/trigger/list")
    public TableDataInfo listHardTriggers(ScmSupplierRiskDtos.TriggerQuery query)
    {
        return getDataTable(ruleService.pageHardTriggers(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:trigger:add')")
    @RepeatSubmit(interval = 5000, message = "风险硬触发规则正在保存，请勿重复提交")
    @Log(title = "SCM供应商风险硬触发规则", businessType = BusinessType.INSERT)
    @PostMapping("/trigger")
    public AjaxResult addHardTrigger(
            @Valid @RequestBody ScmSupplierRiskDtos.HardTriggerCreateRequest request)
    {
        return success(ruleService.createHardTrigger(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:trigger:activate')")
    @RepeatSubmit(interval = 5000, message = "风险硬触发规则正在启用，请勿重复提交")
    @Log(title = "SCM供应商风险硬触发规则", businessType = BusinessType.UPDATE)
    @PostMapping("/trigger/{triggerId}/activate")
    public AjaxResult activateHardTrigger(@PathVariable Long triggerId)
    {
        return success(ruleService.activateHardTrigger(triggerId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:assessment:list')")
    @GetMapping("/assessment/list")
    public TableDataInfo listAssessments(ScmSupplierRiskDtos.AssessmentQuery query)
    {
        return getDataTable(assessmentService.pageAssessments(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:assessment:query')")
    @GetMapping("/assessment/{assessmentId}")
    public AjaxResult getAssessment(@PathVariable Long assessmentId)
    {
        return success(assessmentService.assessmentDetail(assessmentId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:assessment:add')")
    @RepeatSubmit(interval = 5000, message = "风险评估正在计算，请勿重复提交")
    @Log(title = "SCM供应商风险评估", businessType = BusinessType.INSERT)
    @PostMapping("/assessment")
    public AjaxResult addAssessment(
            @Valid @RequestBody ScmSupplierRiskDtos.AssessmentCreateRequest request)
    {
        return success(assessmentService.createAssessment(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:assessment:confirm')")
    @RepeatSubmit(interval = 5000, message = "风险评估正在确认，请勿重复提交")
    @Log(title = "SCM供应商风险评估", businessType = BusinessType.UPDATE)
    @PostMapping("/assessment/{assessmentId}/confirm")
    public AjaxResult confirmAssessment(@PathVariable Long assessmentId)
    {
        return success(assessmentService.confirmAssessment(assessmentId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:event:list')")
    @GetMapping("/event/list")
    public TableDataInfo listEvents(ScmSupplierRiskDtos.EventQuery query)
    {
        return getDataTable(eventService.pageEvents(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:event:query')")
    @GetMapping("/event/{eventId}")
    public AjaxResult getEvent(@PathVariable Long eventId)
    {
        return success(eventService.eventDetail(eventId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:event:add')")
    @RepeatSubmit(interval = 5000, message = "风险事件正在登记，请勿重复提交")
    @Log(title = "SCM供应商风险事件", businessType = BusinessType.INSERT)
    @PostMapping("/event")
    public AjaxResult addEvent(@Valid @RequestBody ScmSupplierRiskDtos.EventCreateRequest request)
    {
        return success(eventService.createEvent(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:event:action')")
    @RepeatSubmit(interval = 5000, message = "风险事件处理记录正在保存，请勿重复提交")
    @Log(title = "SCM供应商风险事件", businessType = BusinessType.UPDATE)
    @PostMapping("/event/{eventId}/action")
    public AjaxResult addEventAction(@PathVariable Long eventId,
            @Valid @RequestBody ScmSupplierRiskDtos.EventActionRequest request)
    {
        return success(eventService.addEventAction(eventId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:event:status')")
    @RepeatSubmit(interval = 5000, message = "风险事件状态正在变更，请勿重复提交")
    @Log(title = "SCM供应商风险事件", businessType = BusinessType.UPDATE)
    @PostMapping("/event/{eventId}/status")
    public AjaxResult changeEventStatus(@PathVariable Long eventId,
            @Valid @RequestBody ScmSupplierRiskDtos.EventStatusRequest request)
    {
        return success(eventService.changeEventStatus(eventId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:suspension:list')")
    @GetMapping("/suspension/list")
    public TableDataInfo listSuspensions(ScmSupplierRiskDtos.SuspensionQuery query)
    {
        return getDataTable(suspensionService.pageSuspensions(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:suspension:query')")
    @GetMapping("/suspension/{suspensionId}")
    public AjaxResult getSuspension(@PathVariable Long suspensionId)
    {
        return success(suspensionService.suspensionDetail(suspensionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:suspension:add')")
    @RepeatSubmit(interval = 5000, message = "供应商暂停正在保存，请勿重复提交")
    @Log(title = "SCM供应商暂停", businessType = BusinessType.INSERT)
    @PostMapping("/suspension")
    public AjaxResult addSuspension(
            @Valid @RequestBody ScmSupplierRiskDtos.SuspensionCreateRequest request)
    {
        return success(suspensionService.createSuspension(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:suspension:approve')")
    @RepeatSubmit(interval = 5000, message = "供应商暂停正在审批，请勿重复提交")
    @Log(title = "SCM供应商暂停", businessType = BusinessType.UPDATE)
    @PostMapping("/suspension/{suspensionId}/approve")
    public AjaxResult approveSuspension(@PathVariable Long suspensionId,
            @Valid @RequestBody ScmSupplierRiskDtos.OperationReasonRequest request)
    {
        return success(suspensionService.approveSuspension(suspensionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:suspension:reject')")
    @RepeatSubmit(interval = 5000, message = "供应商暂停正在驳回，请勿重复提交")
    @Log(title = "SCM供应商暂停", businessType = BusinessType.UPDATE)
    @PostMapping("/suspension/{suspensionId}/reject")
    public AjaxResult rejectSuspension(@PathVariable Long suspensionId,
            @Valid @RequestBody ScmSupplierRiskDtos.OperationReasonRequest request)
    {
        return success(suspensionService.rejectSuspension(suspensionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:suspension:cancel')")
    @RepeatSubmit(interval = 5000, message = "供应商暂停正在取消，请勿重复提交")
    @Log(title = "SCM供应商暂停", businessType = BusinessType.UPDATE)
    @PostMapping("/suspension/{suspensionId}/cancel")
    public AjaxResult cancelSuspension(@PathVariable Long suspensionId,
            @Valid @RequestBody ScmSupplierRiskDtos.OperationReasonRequest request)
    {
        return success(suspensionService.cancelSuspension(suspensionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:suspension:restore:request')")
    @RepeatSubmit(interval = 5000, message = "供应商恢复正在申请，请勿重复提交")
    @Log(title = "SCM供应商暂停", businessType = BusinessType.UPDATE)
    @PostMapping("/suspension/{suspensionId}/restore-request")
    public AjaxResult requestRestore(@PathVariable Long suspensionId,
            @Valid @RequestBody ScmSupplierRiskDtos.OperationReasonRequest request)
    {
        return success(suspensionService.requestRestore(suspensionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:suspension:restore:approve')")
    @RepeatSubmit(interval = 5000, message = "供应商恢复正在审批，请勿重复提交")
    @Log(title = "SCM供应商暂停", businessType = BusinessType.UPDATE)
    @PostMapping("/suspension/{suspensionId}/restore-approve")
    public AjaxResult approveRestore(@PathVariable Long suspensionId,
            @Valid @RequestBody ScmSupplierRiskDtos.OperationReasonRequest request)
    {
        return success(suspensionService.approveRestore(suspensionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:restriction:list')")
    @GetMapping("/restriction/list")
    public TableDataInfo listRestrictions(ScmSupplierRiskDtos.RestrictionQuery query)
    {
        return getDataTable(restrictionService.pageRestrictions(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:restriction:query')")
    @GetMapping("/restriction/{restrictionId}")
    public AjaxResult getRestriction(@PathVariable Long restrictionId)
    {
        return success(restrictionService.restrictionDetail(restrictionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:restriction:add')")
    @RepeatSubmit(interval = 5000, message = "供应商业务限制正在保存，请勿重复提交")
    @Log(title = "SCM供应商业务限制", businessType = BusinessType.INSERT)
    @PostMapping("/restriction")
    public AjaxResult addRestriction(
            @Valid @RequestBody ScmSupplierRiskDtos.RestrictionCreateRequest request)
    {
        return success(restrictionService.createRestriction(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:restriction:activate')")
    @RepeatSubmit(interval = 5000, message = "供应商业务限制正在启用，请勿重复提交")
    @Log(title = "SCM供应商业务限制", businessType = BusinessType.UPDATE)
    @PostMapping("/restriction/{restrictionId}/activate")
    public AjaxResult activateRestriction(@PathVariable Long restrictionId,
            @Valid @RequestBody ScmSupplierRiskDtos.OperationReasonRequest request)
    {
        return success(restrictionService.activateRestriction(restrictionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:restriction:release:request')")
    @RepeatSubmit(interval = 5000, message = "供应商业务限制正在申请解除，请勿重复提交")
    @Log(title = "SCM供应商业务限制", businessType = BusinessType.UPDATE)
    @PostMapping("/restriction/{restrictionId}/release-request")
    public AjaxResult requestRelease(@PathVariable Long restrictionId,
            @Valid @RequestBody ScmSupplierRiskDtos.RestrictionReleaseRequest request)
    {
        return success(restrictionService.requestRelease(restrictionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:restriction:release')")
    @RepeatSubmit(interval = 5000, message = "供应商业务限制正在解除，请勿重复提交")
    @Log(title = "SCM供应商业务限制", businessType = BusinessType.UPDATE)
    @PostMapping("/restriction/{restrictionId}/release")
    public AjaxResult releaseRestriction(@PathVariable Long restrictionId,
            @Valid @RequestBody ScmSupplierRiskDtos.RestrictionReleaseRequest request)
    {
        return success(restrictionService.releaseRestriction(restrictionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:restriction:cancel')")
    @RepeatSubmit(interval = 5000, message = "供应商业务限制正在取消，请勿重复提交")
    @Log(title = "SCM供应商业务限制", businessType = BusinessType.UPDATE)
    @PostMapping("/restriction/{restrictionId}/cancel")
    public AjaxResult cancelRestriction(@PathVariable Long restrictionId,
            @Valid @RequestBody ScmSupplierRiskDtos.OperationReasonRequest request)
    {
        return success(restrictionService.cancelRestriction(restrictionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:restriction:expire')")
    @RepeatSubmit(interval = 5000, message = "供应商业务限制正在置为过期，请勿重复提交")
    @Log(title = "SCM供应商业务限制", businessType = BusinessType.UPDATE)
    @PostMapping("/restriction/{restrictionId}/expire")
    public AjaxResult expireRestriction(@PathVariable Long restrictionId,
            @Valid @RequestBody ScmSupplierRiskDtos.OperationReasonRequest request)
    {
        return success(restrictionService.expireRestriction(restrictionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:impact:list')")
    @GetMapping("/impact/list")
    public TableDataInfo listImpacts(ScmSupplierRiskDtos.ImpactQuery query)
    {
        return getDataTable(impactService.pageImpacts(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:impact:query')")
    @GetMapping("/impact/{impactId}")
    public AjaxResult getImpact(@PathVariable Long impactId)
    {
        return success(impactService.impactDetail(impactId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:impact:add')")
    @RepeatSubmit(interval = 5000, message = "采购影响正在保存，请勿重复提交")
    @Log(title = "SCM供应商采购影响", businessType = BusinessType.INSERT)
    @PostMapping("/impact")
    public AjaxResult addImpact(
            @Valid @RequestBody ScmSupplierRiskDtos.PurchaseImpactCreateRequest request)
    {
        return success(impactService.createImpact(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:impact:decision')")
    @RepeatSubmit(interval = 5000, message = "采购影响处置正在保存，请勿重复提交")
    @Log(title = "SCM供应商采购影响", businessType = BusinessType.UPDATE)
    @PutMapping("/impact/{impactId}/decision")
    public AjaxResult updateImpactDecision(@PathVariable Long impactId,
            @Valid @RequestBody ScmSupplierRiskDtos.ImpactDecisionRequest request)
    {
        return success(impactService.updateImpactDecision(impactId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:impact:decision')")
    @RepeatSubmit(interval = 5000, message = "采购影响明细处置正在保存，请勿重复提交")
    @Log(title = "SCM供应商采购影响", businessType = BusinessType.UPDATE)
    @PutMapping("/impact/{impactId}/item/{itemId}/decision")
    public AjaxResult updateImpactItemDecision(@PathVariable Long impactId,
            @PathVariable Long itemId,
            @Valid @RequestBody ScmSupplierRiskDtos.ImpactItemDecisionRequest request)
    {
        return success(impactService.updateImpactItemDecision(impactId, itemId, request,
                getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:risk:permission:check')")
    @PostMapping("/permission/check")
    public AjaxResult checkPurchasePermission(
            @Valid @RequestBody ScmSupplierRiskDtos.PurchasePermissionRequest request)
    {
        return success(permissionService.checkPurchasePermission(request));
    }
}
