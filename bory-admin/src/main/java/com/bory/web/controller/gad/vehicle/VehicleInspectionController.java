package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.archive.constants.VehicleInspectionPermissions;
import com.bory.gad.vehicle.archive.dto.VehicleInspectionCreateRequest;
import com.bory.gad.vehicle.archive.dto.VehicleInspectionQuery;
import com.bory.gad.vehicle.archive.dto.VehicleInspectionRectifyRequest;
import com.bory.gad.vehicle.archive.service.IVehicleInspectionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 车辆年检及定期检验记录接口（GAD-08）。
 *
 * <p>仅登记与整改完成：FAIL 强制 PENDING，PASS 强制 NOT_REQUIRED，CONDITIONAL 允许 NOT_REQUIRED/PENDING；
 * 仅 PENDING 可整改为 COMPLETED。
 */
@RestController
@RequestMapping("/gad/vehicle/inspection")
public class VehicleInspectionController extends BaseController {

    private final IVehicleInspectionService inspectionService;

    public VehicleInspectionController(IVehicleInspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleInspectionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleInspectionQuery query) {
        return getDataTable(inspectionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleInspectionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(inspectionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleInspectionPermissions.ADD + "')")
    @Log(title = "车辆年检记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleInspectionCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(inspectionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleInspectionPermissions.RECTIFY + "')")
    @Log(title = "车辆年检整改完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/rectify")
    public AjaxResult rectify(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam(value = "remark", required = false) String remark,
                              @RequestBody(required = false) VehicleInspectionRectifyRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        String rectifyRemark = remark;
        if (request != null) {
            String fromBody = firstNonBlank(request.getRemark(), request.getComment());
            if (fromBody != null) {
                rectifyRemark = fromBody;
            }
        }
        inspectionService.rectify(companyId, id, rectifyRemark, idempotencyKey);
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
