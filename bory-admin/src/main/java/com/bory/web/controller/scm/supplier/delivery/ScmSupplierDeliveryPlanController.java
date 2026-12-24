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
import com.bory.scm.supplier.delivery.service.IScmSupplierDeliveryPlanService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/scm/supplier/delivery-plan")
public class ScmSupplierDeliveryPlanController extends BaseController
{
    private final IScmSupplierDeliveryPlanService planService;

    public ScmSupplierDeliveryPlanController(IScmSupplierDeliveryPlanService planService)
    {
        this.planService = planService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierDeliveryDtos.PlanQuery query)
    {
        return getDataTable(planService.pagePlans(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:query')")
    @GetMapping("/{planId}")
    public AjaxResult get(@PathVariable Long planId)
    {
        return success(planService.planDetail(planId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:plan:create')")
    @RepeatSubmit(interval = 5000, message = "交付计划正在创建，请勿重复提交")
    @Log(title = "SCM供应商交付计划", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierDeliveryDtos.PlanCreateRequest request)
    {
        return success(planService.createPlan(request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:plan:version')")
    @RepeatSubmit(interval = 5000, message = "交付计划版本正在发布，请勿重复提交")
    @Log(title = "SCM供应商交付计划版本", businessType = BusinessType.INSERT)
    @PostMapping("/{planId}/version")
    public AjaxResult publishVersion(@PathVariable Long planId,
            @Valid @RequestBody ScmSupplierDeliveryDtos.PlanVersionRequest request)
    {
        return success(planService.publishPlanVersion(planId, request));
    }
}
