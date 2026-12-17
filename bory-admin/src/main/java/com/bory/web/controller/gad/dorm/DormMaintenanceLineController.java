package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.maintenance.constants.DormMaintenanceLinePermissions;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineQuery;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineReplaceRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineRequest;
import com.bory.gad.dorm.maintenance.service.IDormMaintenanceLineService;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * 宿舍维修材料费用明细接口（GAD-06 批次6C）：列表（必传维修单ID）、详情、新增、修改、删除、整单替换。
 */
@RestController
@RequestMapping("/gad/dorm/maintenance-line")
public class DormMaintenanceLineController extends BaseController {

    private final IDormMaintenanceLineService lineService;

    public DormMaintenanceLineController(IDormMaintenanceLineService lineService) {
        this.lineService = lineService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenanceLinePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormMaintenanceLineQuery query) {
        return getDataTable(lineService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenanceLinePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(lineService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenanceLinePermissions.ADD + "')")
    @Log(title = "宿舍维修费用明细新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody DormMaintenanceLineRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false)
                          String idempotencyKey) {
        return AjaxResult.success(lineService.add(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenanceLinePermissions.EDIT + "')")
    @Log(title = "宿舍维修费用明细修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormMaintenanceLineRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        lineService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenanceLinePermissions.DELETE + "')")
    @Log(title = "宿舍维修费用明细删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        lineService.delete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenanceLinePermissions.EDIT + "')")
    @Log(title = "宿舍维修费用明细整单替换", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/replace")
    public AjaxResult replace(@RequestBody DormMaintenanceLineReplaceRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(lineService.replace(request, idempotencyKey));
    }
}
