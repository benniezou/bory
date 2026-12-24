package com.bory.web.controller.scm.supplier.exception;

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
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos;
import com.bory.scm.supplier.exception.service.IScmExceptionService;

import jakarta.validation.Valid;

/**
 * SCM G18 供应链异常中心与业务通知接口。
 */
@RestController
@RequestMapping("/scm/supplier/exception")
public class ScmExceptionController extends BaseController
{
    private final IScmExceptionService exceptionService;

    public ScmExceptionController(IScmExceptionService exceptionService)
    {
        this.exceptionService = exceptionService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:exception:rule:list')")
    @GetMapping("/rule/list")
    public TableDataInfo listRules(ScmExceptionDtos.RuleQuery query)
    {
        return getDataTable(exceptionService.pageRules(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:exception:rule:query')")
    @GetMapping("/rule/{ruleId}")
    public AjaxResult getRule(@PathVariable Long ruleId)
    {
        return success(exceptionService.ruleDetail(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:exception:rule:create')")
    @RepeatSubmit(interval = 5000, message = "异常规则正在保存，请勿重复提交")
    @Log(title = "SCM异常规则", businessType = BusinessType.INSERT)
    @PostMapping("/rule")
    public AjaxResult createRule(
            @Valid @RequestBody ScmExceptionDtos.RuleCreateRequest request)
    {
        return success(exceptionService.createRule(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:exception:list')")
    @GetMapping("/list")
    public TableDataInfo listExceptions(ScmExceptionDtos.ExceptionQuery query)
    {
        return getDataTable(exceptionService.pageExceptions(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:exception:query')")
    @GetMapping("/{exceptionId}")
    public AjaxResult getException(@PathVariable Long exceptionId)
    {
        return success(exceptionService.exceptionDetail(exceptionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:exception:create')")
    @RepeatSubmit(interval = 5000, message = "异常正在登记，请勿重复提交")
    @Log(title = "SCM供应链异常", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public AjaxResult createException(
            @Valid @RequestBody ScmExceptionDtos.ExceptionCreateRequest request)
    {
        return success(exceptionService.createException(request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:exception:assign')")
    @RepeatSubmit(interval = 5000, message = "异常分派正在提交，请勿重复提交")
    @Log(title = "SCM供应链异常分派", businessType = BusinessType.INSERT)
    @PostMapping("/{exceptionId}/assignment")
    public AjaxResult assignException(@PathVariable Long exceptionId,
            @Valid @RequestBody ScmExceptionDtos.AssignmentCreateRequest request)
    {
        return success(exceptionService.assignException(exceptionId, request,
                LocalDateTime.now(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:exception:action')")
    @RepeatSubmit(interval = 5000, message = "异常行动正在提交，请勿重复提交")
    @Log(title = "SCM供应链异常行动", businessType = BusinessType.INSERT)
    @PostMapping("/{exceptionId}/action")
    public AjaxResult appendAction(@PathVariable Long exceptionId,
            @Valid @RequestBody ScmExceptionDtos.ActionCreateRequest request)
    {
        Long userId = getUserId();
        return success(exceptionService.appendAction(exceptionId, request, "INTERNAL",
                userId == null ? null : String.valueOf(userId)));
    }

    @PreAuthorize("@ss.hasPermi('supplier:exception:escalate')")
    @RepeatSubmit(interval = 5000, message = "异常升级正在提交，请勿重复提交")
    @Log(title = "SCM供应链异常升级", businessType = BusinessType.INSERT)
    @PostMapping("/{exceptionId}/escalation")
    public AjaxResult escalateException(@PathVariable Long exceptionId,
            @Valid @RequestBody ScmExceptionDtos.EscalationCreateRequest request)
    {
        return success(exceptionService.escalateException(exceptionId, request, getUserId(),
                LocalDateTime.now()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:exception:relate')")
    @RepeatSubmit(interval = 5000, message = "异常关联正在提交，请勿重复提交")
    @Log(title = "SCM供应链异常关联", businessType = BusinessType.INSERT)
    @PostMapping("/{exceptionId}/relation")
    public AjaxResult relateException(@PathVariable Long exceptionId,
            @Valid @RequestBody ScmExceptionDtos.RelationCreateRequest request)
    {
        return success(exceptionService.relateException(exceptionId, request, getUserId(),
                LocalDateTime.now()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:notification:list')")
    @GetMapping("/notification/list")
    public TableDataInfo listNotifications(ScmExceptionDtos.NotificationQuery query)
    {
        return getDataTable(exceptionService.pageNotifications(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:notification:query')")
    @GetMapping("/notification/{notificationId}")
    public AjaxResult getNotification(@PathVariable Long notificationId)
    {
        return success(exceptionService.notificationDetail(notificationId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:notification:create')")
    @RepeatSubmit(interval = 5000, message = "业务通知正在生成，请勿重复提交")
    @Log(title = "SCM业务通知", businessType = BusinessType.INSERT)
    @PostMapping("/notification")
    public AjaxResult createNotification(
            @Valid @RequestBody ScmExceptionDtos.NotificationCreateRequest request)
    {
        return success(exceptionService.createNotification(request));
    }
}
