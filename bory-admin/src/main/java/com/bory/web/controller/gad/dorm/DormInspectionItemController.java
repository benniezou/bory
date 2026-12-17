package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.inspection.constants.DormInspectionItemPermissions;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemStatusRequest;
import com.bory.gad.dorm.inspection.service.IDormInspectionItemService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * 宿舍检查项目接口（GAD-06 批次6C）：列表（必传检查计划ID）、详情、新增、修改、删除、启停。
 */
@RestController
@RequestMapping("/gad/dorm/inspection-item")
public class DormInspectionItemController extends BaseController {

    private final IDormInspectionItemService itemService;

    public DormInspectionItemController(IDormInspectionItemService itemService) {
        this.itemService = itemService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionItemPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormInspectionItemQuery query) {
        return getDataTable(itemService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionItemPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(itemService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionItemPermissions.ADD + "')")
    @Log(title = "宿舍检查项目新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormInspectionItemRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(itemService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionItemPermissions.EDIT + "')")
    @Log(title = "宿舍检查项目修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormInspectionItemRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        itemService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionItemPermissions.DELETE + "')")
    @Log(title = "宿舍检查项目删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        itemService.delete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionItemPermissions.STATUS + "')")
    @Log(title = "宿舍检查项目状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) DormInspectionItemStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        DormInspectionItemStatusRequest statusRequest = request == null
                ? new DormInspectionItemStatusRequest() : request;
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
        itemService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
