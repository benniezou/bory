package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.archive.constants.VehicleContractPermissions;
import com.bory.gad.vehicle.archive.dto.VehicleContractActionRequest;
import com.bory.gad.vehicle.archive.dto.VehicleContractQuery;
import com.bory.gad.vehicle.archive.dto.VehicleContractUpsertRequest;
import com.bory.gad.vehicle.archive.service.IVehicleContractService;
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
 * 车辆租赁及外包合同接口（GAD-08）。
 *
 * <p>状态流转：DRAFT → ACTIVE → TERMINATED；仅草稿可编辑，终止必须填写原因。
 */
@RestController
@RequestMapping("/gad/vehicle/contract")
public class VehicleContractController extends BaseController {

    private final IVehicleContractService contractService;

    public VehicleContractController(IVehicleContractService contractService) {
        this.contractService = contractService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleContractPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleContractQuery query) {
        return getDataTable(contractService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleContractPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(contractService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleContractPermissions.ADD + "')")
    @Log(title = "车辆合同新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleContractUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(contractService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleContractPermissions.EDIT + "')")
    @Log(title = "车辆合同修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleContractUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        contractService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleContractPermissions.ACTIVATE + "')")
    @Log(title = "车辆合同生效", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/activate")
    public AjaxResult activate(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        contractService.activate(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleContractPermissions.TERMINATE + "')")
    @Log(title = "车辆合同终止", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/terminate")
    public AjaxResult terminate(@PathVariable("id") Long id,
                                @RequestParam("companyId") Long companyId,
                                @RequestBody(required = false) VehicleContractActionRequest request,
                                @RequestHeader(value = "Idempotency-Key", required = false)
                                String idempotencyKey) {
        String reason = null;
        if (request != null) {
            reason = firstNonBlank(request.getReason(), request.getComment(), request.getRemark());
        }
        contractService.terminate(companyId, id, reason, idempotencyKey);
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
