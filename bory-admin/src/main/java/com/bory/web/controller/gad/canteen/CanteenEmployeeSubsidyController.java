package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.meal.constants.CanteenEmployeeSubsidyPermissions;
import com.bory.gad.canteen.meal.dto.CanteenEmployeeSubsidyQuery;
import com.bory.gad.canteen.meal.dto.CanteenEmployeeSubsidyUpsertRequest;
import com.bory.gad.canteen.meal.service.ICanteenEmployeeSubsidyService;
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
 * 员工餐饮补贴资格接口（GAD-07 批次7B）。
 *
 * <p>新建固定为生效；非手工来源须带确认人留痕；仅生效/暂停允许修改；确认与状态变更留痕；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/employee-subsidy")
public class CanteenEmployeeSubsidyController extends BaseController {

    private final ICanteenEmployeeSubsidyService employeeSubsidyService;

    public CanteenEmployeeSubsidyController(ICanteenEmployeeSubsidyService employeeSubsidyService) {
        this.employeeSubsidyService = employeeSubsidyService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeSubsidyPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenEmployeeSubsidyQuery query) {
        return getDataTable(employeeSubsidyService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeSubsidyPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(employeeSubsidyService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeSubsidyPermissions.ADD + "')")
    @Log(title = "员工餐饮补贴资格新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenEmployeeSubsidyUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(employeeSubsidyService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeSubsidyPermissions.EDIT + "')")
    @Log(title = "员工餐饮补贴资格修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenEmployeeSubsidyUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        employeeSubsidyService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeSubsidyPermissions.CONFIRM + "')")
    @Log(title = "员工餐饮补贴资格确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) CanteenActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        employeeSubsidyService.confirm(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeSubsidyPermissions.STATUS + "')")
    @Log(title = "员工餐饮补贴资格状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) CanteenStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        CanteenStatusRequest statusRequest = request == null ? new CanteenStatusRequest() : request;
        if (StringUtils.hasText(targetStatus)) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(status)) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason)) {
            statusRequest.setReason(reason);
        }
        employeeSubsidyService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
