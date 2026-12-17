package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.residence.constants.DormAllocationPermissions;
import com.bory.gad.dorm.residence.dto.DormAllocationActionRequest;
import com.bory.gad.dorm.residence.dto.DormAllocationQuery;
import com.bory.gad.dorm.residence.dto.DormAllocationUpsertRequest;
import com.bory.gad.dorm.residence.service.IDormAllocationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 入住分配接口（GAD-06 批次6B）：预占床位、取消预占、办理入住、终止入住。
 */
@RestController
@RequestMapping("/gad/dorm/allocation")
public class DormAllocationController extends BaseController {

    private final IDormAllocationService allocationService;

    public DormAllocationController(IDormAllocationService allocationService) {
        this.allocationService = allocationService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormAllocationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormAllocationQuery query) {
        return getDataTable(allocationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormAllocationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(allocationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormAllocationPermissions.ADD + "')")
    @Log(title = "入住分配新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormAllocationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(allocationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormAllocationPermissions.CANCEL + "')")
    @Log(title = "入住分配取消预占", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormAllocationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormAllocationActionRequest actionRequest = request == null
                ? new DormAllocationActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        allocationService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormAllocationPermissions.CHECKIN + "')")
    @Log(title = "入住分配办理入住", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/checkin")
    public AjaxResult checkin(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) DormAllocationActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        DormAllocationActionRequest actionRequest = request == null
                ? new DormAllocationActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        allocationService.checkin(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormAllocationPermissions.TERMINATE + "')")
    @Log(title = "入住分配终止入住", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/terminate")
    public AjaxResult terminate(@PathVariable("id") Long id,
                                @RequestParam(value = "companyId", required = false) Long companyId,
                                @RequestParam(value = "reason", required = false) String reason,
                                @RequestBody(required = false) DormAllocationActionRequest request,
                                @RequestHeader(value = "Idempotency-Key", required = false)
                                String idempotencyKey) {
        DormAllocationActionRequest actionRequest = request == null
                ? new DormAllocationActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        allocationService.terminate(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
