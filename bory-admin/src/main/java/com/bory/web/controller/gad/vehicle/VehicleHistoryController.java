package com.bory.web.controller.gad.vehicle;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.vehicle.history.constants.VehicleHistoryPermissions;
import com.bory.gad.vehicle.history.dto.VehicleHistoryQuery;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 车辆业务历史及审计快照接口（GAD-08 批次3C）。
 *
 * <p>只读接口：业务历史只追加、不修改、不删除。
 */
@RestController
@RequestMapping("/gad/vehicle/history")
public class VehicleHistoryController extends BaseController {

    private final IVehicleHistoryService historyService;

    public VehicleHistoryController(IVehicleHistoryService historyService) {
        this.historyService = historyService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleHistoryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleHistoryQuery query) {
        return getDataTable(historyService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleHistoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(historyService.detail(companyId, id));
    }
}
