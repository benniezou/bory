package com.bory.web.controller.outsource.support;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.outsource.domain.OsOutsideWarehouse;
import com.bory.outsource.domain.dto.OsOutsideWarehouseSaveDTO;
import com.bory.outsource.service.IOutsourceWarehouseService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 外协仓配置 Controller：本层只做权限、分页与操作人透传。
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/outsource/outside-warehouses")
public class OutsourceWarehouseController extends BaseController
{
    @Autowired
    private IOutsourceWarehouseService warehouseService;

    /**
     * 外协仓映射分页列表
     */
    @PreAuthorize("@ss.hasPermi('outsource:warehouse:list')")
    @GetMapping("/list")
    public TableDataInfo list(OsOutsideWarehouse query)
    {
        return getDataTable(warehouseService.selectWarehousePage(startPage(), query));
    }

    /**
     * 新增映射
     */
    @PreAuthorize("@ss.hasPermi('outsource:warehouse:add')")
    @Log(title = "外协仓配置", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody OsOutsideWarehouseSaveDTO dto)
    {
        return success(warehouseService.saveWarehouse(dto, getUsername()));
    }

    /**
     * 修改/停用映射
     */
    @PreAuthorize("@ss.hasPermi('outsource:warehouse:edit')")
    @Log(title = "外协仓配置", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody OsOutsideWarehouseSaveDTO dto)
    {
        warehouseService.updateWarehouse(id, dto, getUsername());
        return success();
    }
}
