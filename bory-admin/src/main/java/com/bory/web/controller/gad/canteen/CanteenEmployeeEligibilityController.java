package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.constants.CanteenEmployeeEligibilityPermissions;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenEmployeeEligibilityQuery;
import com.bory.gad.canteen.base.dto.CanteenEmployeeEligibilityUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.service.ICanteenEmployeeEligibilityService;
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
 * 员工就餐资格记录接口（GAD-07 批次7A）。
 *
 * <p>新建记录固定为 PENDING；确认人不得为录入人；非手工来源须带来源业务标识；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/employee-eligibility")
public class CanteenEmployeeEligibilityController extends BaseController {

    private final ICanteenEmployeeEligibilityService eligibilityService;

    public CanteenEmployeeEligibilityController(ICanteenEmployeeEligibilityService eligibilityService) {
        this.eligibilityService = eligibilityService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeEligibilityPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenEmployeeEligibilityQuery query) {
        return getDataTable(eligibilityService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeEligibilityPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(eligibilityService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeEligibilityPermissions.ADD + "')")
    @Log(title = "员工就餐资格新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenEmployeeEligibilityUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(eligibilityService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeEligibilityPermissions.EDIT + "')")
    @Log(title = "员工就餐资格修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenEmployeeEligibilityUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        eligibilityService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeEligibilityPermissions.CONFIRM + "')")
    @Log(title = "员工就餐资格确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) CanteenActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        eligibilityService.confirm(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEmployeeEligibilityPermissions.STATUS + "')")
    @Log(title = "员工就餐资格状态变更", businessType = BusinessType.UPDATE)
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
        eligibilityService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
