package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.archive.constants.DriverQualificationPermissions;
import com.bory.gad.vehicle.archive.dto.DriverQualificationQuery;
import com.bory.gad.vehicle.archive.dto.DriverQualificationStatusRequest;
import com.bory.gad.vehicle.archive.dto.DriverQualificationUpsertRequest;
import com.bory.gad.vehicle.archive.service.IDriverQualificationService;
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
 * 驾驶员及车辆操作人员资格证照接口（GAD-08）。
 *
 * <p>状态流转：VALID ⇄ EXPIRED/SUSPENDED，VALID/EXPIRED/SUSPENDED → REVOKED（终态）；证照仅可核验一次。
 */
@RestController
@RequestMapping("/gad/vehicle/qualification")
public class DriverQualificationController extends BaseController {

    private final IDriverQualificationService qualificationService;

    public DriverQualificationController(IDriverQualificationService qualificationService) {
        this.qualificationService = qualificationService;
    }

    @PreAuthorize("@ss.hasPermi('" + DriverQualificationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DriverQualificationQuery query) {
        return getDataTable(qualificationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DriverQualificationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(qualificationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DriverQualificationPermissions.ADD + "')")
    @Log(title = "驾驶员资格证照新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DriverQualificationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(qualificationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DriverQualificationPermissions.EDIT + "')")
    @Log(title = "驾驶员资格证照修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DriverQualificationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        qualificationService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DriverQualificationPermissions.STATUS + "')")
    @Log(title = "驾驶员资格证照状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) DriverQualificationStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        String target = targetStatus;
        String actionReason = reason;
        if (request != null) {
            String fromBody = firstNonBlank(request.getTargetStatus(), request.getStatus());
            if (fromBody != null) {
                target = fromBody;
            }
            String bodyReason = firstNonBlank(request.getReason(), request.getComment());
            if (bodyReason != null) {
                actionReason = bodyReason;
            }
        }
        qualificationService.changeStatus(companyId, id, target, actionReason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DriverQualificationPermissions.VERIFY + "')")
    @Log(title = "驾驶员资格证照核验", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        qualificationService.verify(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value;
            }
        }
        return null;
    }
}
