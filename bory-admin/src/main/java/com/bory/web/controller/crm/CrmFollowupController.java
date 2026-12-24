package com.bory.web.controller.crm;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.crm.followup.dto.CrmFollowupDtos;
import com.bory.crm.followup.service.ICrmFollowupService;
import jakarta.validation.Valid;

/**
 * CRM-02 客户跟进（跟进计划 / 客户活动 / 客户时间线）。
 */
@RestController
@RequestMapping("/crm/followup")
public class CrmFollowupController extends BaseController
{
    private final ICrmFollowupService followupService;

    public CrmFollowupController(ICrmFollowupService followupService)
    {
        this.followupService = followupService;
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    @GetMapping("/plan/list")
    public TableDataInfo pagePlans(CrmFollowupDtos.PlanQuery query)
    {
        return getDataTable(followupService.pagePlans(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    @GetMapping("/plan/{id}")
    public AjaxResult getPlan(@PathVariable Long id)
    {
        return success(followupService.getPlan(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "跟进计划", businessType = BusinessType.INSERT)
    @PostMapping("/plan")
    public AjaxResult addPlan(@Valid @RequestBody CrmFollowupDtos.PlanSaveRequest request)
    {
        return success(followupService.createPlan(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "跟进计划", businessType = BusinessType.UPDATE)
    @PutMapping("/plan/{id}")
    public AjaxResult editPlan(@PathVariable Long id, @Valid @RequestBody CrmFollowupDtos.PlanSaveRequest request)
    {
        return success(followupService.updatePlan(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "跟进计划-开始处理", businessType = BusinessType.UPDATE)
    @PostMapping("/plan/{id}/start")
    public AjaxResult startPlan(@PathVariable Long id)
    {
        return success(followupService.startPlan(id, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "跟进计划-完成", businessType = BusinessType.UPDATE)
    @PostMapping("/plan/{id}/complete")
    public AjaxResult completePlan(@PathVariable Long id,
            @RequestBody(required = false) @Valid CrmFollowupDtos.PlanCompleteRequest request)
    {
        return success(followupService.completePlan(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "跟进计划-取消", businessType = BusinessType.UPDATE)
    @PostMapping("/plan/{id}/cancel")
    public AjaxResult cancelPlan(@PathVariable Long id,
            @Valid @RequestBody CrmFollowupDtos.PlanCancelRequest request)
    {
        return success(followupService.cancelPlan(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    @GetMapping("/activity/list")
    public TableDataInfo pageActivities(CrmFollowupDtos.ActivityQuery query)
    {
        return getDataTable(followupService.pageActivities(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    @GetMapping("/activity/{id}")
    public AjaxResult getActivity(@PathVariable Long id)
    {
        return success(followupService.getActivity(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "客户活动", businessType = BusinessType.INSERT)
    @PostMapping("/activity")
    public AjaxResult addActivity(@Valid @RequestBody CrmFollowupDtos.ActivitySaveRequest request)
    {
        return success(followupService.createActivity(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "客户活动", businessType = BusinessType.UPDATE)
    @PutMapping("/activity/{id}")
    public AjaxResult editActivity(@PathVariable Long id,
            @Valid @RequestBody CrmFollowupDtos.ActivitySaveRequest request)
    {
        return success(followupService.updateActivity(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "客户活动-作废", businessType = BusinessType.UPDATE)
    @PostMapping("/activity/{id}/void")
    public AjaxResult voidActivity(@PathVariable Long id, @Valid @RequestBody CrmFollowupDtos.VoidRequest request)
    {
        return success(followupService.voidActivity(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    @GetMapping("/customer/{customerId}/timeline")
    public AjaxResult timeline(@PathVariable Long customerId,
            @RequestParam(required = false, defaultValue = "200") Integer limit)
    {
        return success(followupService.timeline(customerId, limit));
    }
}
