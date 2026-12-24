package com.bory.web.controller.scm.supplier.governance;

import java.time.LocalDateTime;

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
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos;
import com.bory.scm.supplier.governance.service.IScmDataGovernanceService;

import jakarta.validation.Valid;

/**
 * SCM G20 数据范围、对账、状态转换审计与数据保留接口。
 */
@RestController
@RequestMapping("/scm/supplier/governance")
public class ScmDataGovernanceController extends BaseController
{
    private final IScmDataGovernanceService governanceService;

    public ScmDataGovernanceController(IScmDataGovernanceService governanceService)
    {
        this.governanceService = governanceService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:datascope:rule:list')")
    @GetMapping("/data-scope/rule/list")
    public TableDataInfo listDataScopeRules(ScmDataGovernanceDtos.DataScopeRuleQuery query)
    {
        return getDataTable(governanceService.pageDataScopeRules(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:datascope:rule:query')")
    @GetMapping("/data-scope/rule/{ruleId}")
    public AjaxResult getDataScopeRule(@PathVariable Long ruleId)
    {
        return success(governanceService.dataScopeRuleDetail(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:datascope:rule:create')")
    @RepeatSubmit(interval = 5000, message = "数据范围规则正在保存，请勿重复提交")
    @Log(title = "SCM数据范围规则", businessType = BusinessType.INSERT)
    @PostMapping("/data-scope/rule")
    public AjaxResult createDataScopeRule(
            @Valid @RequestBody ScmDataGovernanceDtos.DataScopeRuleCreateRequest request)
    {
        return success(governanceService.createDataScopeRule(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:datascope:assign')")
    @RepeatSubmit(interval = 5000, message = "数据范围授权正在提交，请勿重复提交")
    @Log(title = "SCM数据范围授权", businessType = BusinessType.INSERT)
    @PostMapping("/data-scope/assignment")
    public AjaxResult assignDataScope(
            @Valid @RequestBody ScmDataGovernanceDtos.DataScopeAssignmentCreateRequest request)
    {
        return success(governanceService.assignDataScope(request, getUserId(),
                LocalDateTime.now()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:datascope:revoke')")
    @RepeatSubmit(interval = 5000, message = "数据范围授权撤销正在提交，请勿重复提交")
    @Log(title = "SCM数据范围撤销授权", businessType = BusinessType.UPDATE)
    @PostMapping("/data-scope/assignment/{assignmentId}/revoke")
    public AjaxResult revokeDataScopeAssignment(@PathVariable Long assignmentId)
    {
        return success(governanceService.revokeDataScopeAssignment(assignmentId, getUserId(),
                LocalDateTime.now()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:reconciliation:task:list')")
    @GetMapping("/reconciliation/task/list")
    public TableDataInfo listReconciliationTasks(
            ScmDataGovernanceDtos.ReconciliationTaskQuery query)
    {
        return getDataTable(governanceService.pageReconciliationTasks(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:reconciliation:task:query')")
    @GetMapping("/reconciliation/task/{taskId}")
    public AjaxResult getReconciliationTask(@PathVariable Long taskId)
    {
        return success(governanceService.reconciliationTaskDetail(taskId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:reconciliation:task:create')")
    @RepeatSubmit(interval = 5000, message = "对账任务正在保存，请勿重复提交")
    @Log(title = "SCM对账任务", businessType = BusinessType.INSERT)
    @PostMapping("/reconciliation/task")
    public AjaxResult createReconciliationTask(
            @Valid @RequestBody ScmDataGovernanceDtos.ReconciliationTaskCreateRequest request)
    {
        return success(governanceService.createReconciliationTask(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:reconciliation:execute')")
    @RepeatSubmit(interval = 5000, message = "对账执行结果正在提交，请勿重复提交")
    @Log(title = "SCM对账执行", businessType = BusinessType.INSERT)
    @PostMapping("/reconciliation/task/{taskId}/execution")
    public AjaxResult submitReconciliationExecution(@PathVariable Long taskId,
            @Valid @RequestBody ScmDataGovernanceDtos.ReconciliationExecutionRequest request)
    {
        return success(governanceService.submitReconciliationExecution(taskId, request,
                LocalDateTime.now()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:reconciliation:detail:list')")
    @GetMapping("/reconciliation/detail/list")
    public TableDataInfo listReconciliationDetails(
            ScmDataGovernanceDtos.ReconciliationDetailQuery query)
    {
        return getDataTable(governanceService.pageReconciliationDetails(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:reconciliation:resolve')")
    @RepeatSubmit(interval = 5000, message = "对账差异处理正在提交，请勿重复提交")
    @Log(title = "SCM对账差异处理", businessType = BusinessType.UPDATE)
    @PostMapping("/reconciliation/detail/{detailId}/resolution")
    public AjaxResult resolveReconciliationDetail(@PathVariable Long detailId,
            @Valid @RequestBody ScmDataGovernanceDtos.ReconciliationResolutionRequest request)
    {
        return success(governanceService.resolveReconciliationDetail(detailId, request,
                getUserId(), LocalDateTime.now()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:statelog:list')")
    @GetMapping("/state-log/list")
    public TableDataInfo listStateTransitionLogs(
            ScmDataGovernanceDtos.StateTransitionLogQuery query)
    {
        return getDataTable(governanceService.pageStateTransitionLogs(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:statelog:query')")
    @GetMapping("/state-log/{logId}")
    public AjaxResult getStateTransitionLog(@PathVariable Long logId)
    {
        return success(governanceService.stateTransitionLogDetail(logId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:retention:list')")
    @GetMapping("/retention/list")
    public TableDataInfo listRetentionPolicies(ScmDataGovernanceDtos.RetentionPolicyQuery query)
    {
        return getDataTable(governanceService.pageRetentionPolicies(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:retention:query')")
    @GetMapping("/retention/{policyId}")
    public AjaxResult getRetentionPolicy(@PathVariable Long policyId)
    {
        return success(governanceService.retentionPolicyDetail(policyId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:retention:create')")
    @RepeatSubmit(interval = 5000, message = "数据保留策略正在保存，请勿重复提交")
    @Log(title = "SCM数据保留策略", businessType = BusinessType.INSERT)
    @PostMapping("/retention")
    public AjaxResult createRetentionPolicy(
            @Valid @RequestBody ScmDataGovernanceDtos.RetentionPolicyCreateRequest request)
    {
        return success(governanceService.createRetentionPolicy(request, getUserId()));
    }
}
