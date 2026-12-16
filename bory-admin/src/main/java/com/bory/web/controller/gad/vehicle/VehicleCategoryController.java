package com.bory.web.controller.gad.vehicle;

import com.bory.gad.vehicle.domain.VehicleCategory;
import com.bory.gad.vehicle.service.IVehicleCategoryService;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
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
 * 车辆分类接口。
 *
 * <p>权限串按 GAD-01.3 口径 {@code gad:<域>:<功能>:<动作>}，域固定 vehicle。
 * 注意 companyId 一律从请求参数取并由 Service 复核，不接受从 body 里「顺手带一个」。
 */
@RestController
@RequestMapping("/gad/vehicle/category")
public class VehicleCategoryController extends BaseController {

    private final IVehicleCategoryService service;

    public VehicleCategoryController(IVehicleCategoryService service) {
        this.service = service;
    }

    @PreAuthorize("@ss.hasPermi('gad:vehicle:category:list')")
    @GetMapping("/list")
    public AjaxResult list(@RequestParam("companyId") Long companyId,
                           @RequestParam(value = "keyword", required = false) String keyword,
                           @RequestParam(value = "status", required = false) String status) {
        return AjaxResult.success(service.listByCompany(companyId, keyword, status));
    }

    /** 树形数据，供 el-tree-select / el-cascader 使用。 */
    @PreAuthorize("@ss.hasPermi('gad:vehicle:category:list')")
    @GetMapping("/tree")
    public AjaxResult tree(@RequestParam("companyId") Long companyId,
                           @RequestParam(value = "onlyActive", defaultValue = "true") boolean onlyActive) {
        return AjaxResult.success(service.listTree(companyId, onlyActive));
    }

    @PreAuthorize("@ss.hasPermi('gad:vehicle:category:query')")
    @GetMapping("/{id}")
    public AjaxResult get(@PathVariable("id") Long id,
                          @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(service.getInCompany(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('gad:vehicle:category:add')")
    @Log(title = "车辆分类-新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody VehicleCategory entity) {
        if (entity.getCompanyId() == null) {
            return AjaxResult.error("公司ID不能为空");
        }
        return AjaxResult.success(service.saveInCompany(entity));
    }

    @PreAuthorize("@ss.hasPermi('gad:vehicle:category:edit')")
    @Log(title = "车辆分类-修改", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody VehicleCategory entity) {
        if (entity.getCompanyId() == null) {
            return AjaxResult.error("公司ID不能为空");
        }
        return AjaxResult.success(service.updateInCompany(entity));
    }

    @PreAuthorize("@ss.hasPermi('gad:vehicle:category:remove')")
    @Log(title = "车辆分类-删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(service.removeInCompany(companyId, id));
    }
}
