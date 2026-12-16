package com.bory.web.controller.gad.vehicle;

import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.service.IVehicleService;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 车辆档案接口。
 *
 * <p>状态类操作单独开接口（scrap / lock），不混进 PUT 主档 —— 混进去的后果是
 * 一次普通编辑就能把车改成 SCRAPPED，而且历史表里查不到是谁改的、为什么改。
 */
@RestController
@RequestMapping("/gad/vehicle/car")
public class VehicleController extends BaseController {

    private final IVehicleService service;

    public VehicleController(IVehicleService service) {
        this.service = service;
    }

    @PreAuthorize("@ss.hasPermi('gad:vehicle:car:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam("companyId") Long companyId,
                              @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                              @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
                              @RequestParam(value = "keyword", required = false) String keyword,
                              @RequestParam(value = "categoryId", required = false) Long categoryId,
                              @RequestParam(value = "vehicleStatus", required = false) String vehicleStatus) {
        return getDataTable(service.pageInCompany(companyId, pageNum, pageSize,
                keyword, categoryId, vehicleStatus));
    }

    @PreAuthorize("@ss.hasPermi('gad:vehicle:car:query')")
    @GetMapping("/{id}")
    public AjaxResult get(@PathVariable("id") Long id,
                          @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(service.getInCompany(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('gad:vehicle:car:add')")
    @Log(title = "车辆档案-新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody Vehicle entity) {
        if (entity.getCompanyId() == null) {
            return AjaxResult.error("公司ID不能为空");
        }
        return AjaxResult.success(service.saveInCompany(entity));
    }

    @PreAuthorize("@ss.hasPermi('gad:vehicle:car:edit')")
    @Log(title = "车辆档案-修改", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody Vehicle entity) {
        if (entity.getCompanyId() == null) {
            return AjaxResult.error("公司ID不能为空");
        }
        return AjaxResult.success(service.updateInCompany(entity));
    }

    @PreAuthorize("@ss.hasPermi('gad:vehicle:car:remove')")
    @Log(title = "车辆档案-删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(service.removeInCompany(companyId, id));
    }

    /** 报废。高风险动作，独立权限串。 */
    @PreAuthorize("@ss.hasPermi('gad:vehicle:car:scrap')")
    @Log(title = "车辆档案-报废", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/scrap")
    public AjaxResult scrap(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("reason") String reason) {
        return AjaxResult.success(service.scrap(companyId, id, reason));
    }

    /** 锁定 / 解锁。锁定后不允许派车。 */
    @PreAuthorize("@ss.hasPermi('gad:vehicle:car:lock')")
    @Log(title = "车辆档案-锁定", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/lock")
    public AjaxResult lock(@PathVariable("id") Long id,
                           @RequestParam("companyId") Long companyId,
                           @RequestParam("lock") boolean lock,
                           @RequestParam("reason") String reason) {
        return AjaxResult.success(service.lock(companyId, id, lock, reason));
    }
}
