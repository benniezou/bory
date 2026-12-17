package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.archive.constants.VehicleDocumentPermissions;
import com.bory.gad.vehicle.archive.dto.VehicleDocumentQuery;
import com.bory.gad.vehicle.archive.dto.VehicleDocumentStatusRequest;
import com.bory.gad.vehicle.archive.dto.VehicleDocumentUpsertRequest;
import com.bory.gad.vehicle.archive.service.IVehicleDocumentService;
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
 * 车辆证照档案接口（GAD-08）。
 *
 * <p>状态流转：VALID ⇄ EXPIRED，VALID/EXPIRED → REVOKED（终态）。
 */
@RestController
@RequestMapping("/gad/vehicle/document")
public class VehicleDocumentController extends BaseController {

    private final IVehicleDocumentService documentService;

    public VehicleDocumentController(IVehicleDocumentService documentService) {
        this.documentService = documentService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDocumentPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleDocumentQuery query) {
        return getDataTable(documentService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDocumentPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(documentService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDocumentPermissions.ADD + "')")
    @Log(title = "车辆证照新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleDocumentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(documentService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDocumentPermissions.EDIT + "')")
    @Log(title = "车辆证照修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleDocumentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        documentService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDocumentPermissions.STATUS + "')")
    @Log(title = "车辆证照状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) VehicleDocumentStatusRequest request,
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
        documentService.changeStatus(companyId, id, target, actionReason, idempotencyKey);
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
