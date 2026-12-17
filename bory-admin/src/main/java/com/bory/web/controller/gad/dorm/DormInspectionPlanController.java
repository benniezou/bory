package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.inspection.constants.DormInspectionPlanPermissions;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanStatusRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanUpsertRequest;
import com.bory.gad.dorm.inspection.service.IDormInspectionPlanService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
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
 * 宿舍检查计划接口（GAD-06 批次6C）：列表、详情、新增、修改、状态变更。
 */
@RestController
@RequestMapping("/gad/dorm/inspection-plan")
public class DormInspectionPlanController extends BaseController {

    private final IDormInspectionPlanService planService;

    public DormInspectionPlanController(IDormInspectionPlanService planService) {
        this.planService = planService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPlanPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormInspectionPlanQuery query) {
        return getDataTable(planService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPlanPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(planService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPlanPermissions.ADD + "')")
    @Log(title = "宿舍检查计划新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormInspectionPlanUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(planService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPlanPermissions.EDIT + "')")
    @Log(title = "宿舍检查计划修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormInspectionPlanUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        planService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPlanPermissions.STATUS + "')")
    @Log(title = "宿舍检查计划状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) DormInspectionPlanStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        DormInspectionPlanStatusRequest statusRequest = request == null
                ? new DormInspectionPlanStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(targetStatus) && !StringUtils.hasText(statusRequest.getTargetStatus())
                && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        planService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
