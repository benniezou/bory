package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.constants.CanteenServicePlanPermissions;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenServicePlanQuery;
import com.bory.gad.canteen.base.dto.CanteenServicePlanUpsertRequest;
import com.bory.gad.canteen.base.service.ICanteenServicePlanService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供餐计划接口（GAD-07 批次7A）。
 *
 * <p>供餐计划编号由编码规则自动生成；同餐厅同日期同餐次唯一；状态 PLANNED/READY/SERVING/COMPLETED/CANCELLED
 * 按矩阵流转；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/service-plan")
public class CanteenServicePlanController extends BaseController {

    private final ICanteenServicePlanService servicePlanService;

    public CanteenServicePlanController(ICanteenServicePlanService servicePlanService) {
        this.servicePlanService = servicePlanService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenServicePlanPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenServicePlanQuery query) {
        return getDataTable(servicePlanService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenServicePlanPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(servicePlanService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenServicePlanPermissions.ADD + "')")
    @Log(title = "供餐计划新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenServicePlanUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(servicePlanService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenServicePlanPermissions.EDIT + "')")
    @Log(title = "供餐计划修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenServicePlanUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        servicePlanService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenServicePlanPermissions.READY + "')")
    @Log(title = "供餐计划确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/ready")
    public AjaxResult ready(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestBody(required = false) CanteenActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        servicePlanService.ready(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenServicePlanPermissions.SERVE + "')")
    @Log(title = "供餐计划开始供餐", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/serve")
    public AjaxResult serve(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestBody(required = false) CanteenActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        servicePlanService.serve(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenServicePlanPermissions.COMPLETE + "')")
    @Log(title = "供餐计划完成供餐", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestBody(required = false) CanteenActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        servicePlanService.complete(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenServicePlanPermissions.CANCEL + "')")
    @Log(title = "供餐计划取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) CanteenActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        servicePlanService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
