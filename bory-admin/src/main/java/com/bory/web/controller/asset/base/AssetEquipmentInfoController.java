package com.bory.web.controller.asset.base;

import jakarta.validation.Valid;

import com.bory.fms.asset.domain.dto.AssetEquipmentBundleDTO;
import com.bory.fms.asset.domain.AssetEquipmentInfo;
import com.bory.fms.asset.domain.AssetEquipmentInspectionBinding;
import com.bory.fms.asset.domain.AssetEquipmentProductRelation;
import com.bory.fms.asset.service.IAssetEquipmentInfoService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;

/**
 * 生产设备台账Controller
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/asset/equipment")
public class AssetEquipmentInfoController extends BaseController {

    private final IAssetEquipmentInfoService equipmentInfoService;

    public AssetEquipmentInfoController(IAssetEquipmentInfoService equipmentInfoService) {
        this.equipmentInfoService = equipmentInfoService;
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetEquipmentInfo query) {
        return getDataTable(equipmentInfoService.pageEquipments(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(equipmentInfoService.getEquipmentById(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:query')")
    @GetMapping("/{id}/bundle")
    public AjaxResult getBundle(@PathVariable Long id) {
        return success(equipmentInfoService.getEquipmentBundle(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:add')")
    @Log(title = "生产设备台账", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody AssetEquipmentBundleDTO dto) {
        Long id = equipmentInfoService.createEquipment(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:edit')")
    @Log(title = "生产设备台账", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody AssetEquipmentBundleDTO dto) {
        return toAjax(equipmentInfoService.updateEquipment(dto));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:remove')")
    @Log(title = "生产设备台账", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(equipmentInfoService.deleteEquipments(Arrays.asList(ids)));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:query')")
    @GetMapping("/{equipmentId}/inspection-bindings")
    public AjaxResult listInspectionBindings(@PathVariable Long equipmentId) {
        return success(equipmentInfoService.listInspectionBindings(equipmentId));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:edit')")
    @Log(title = "设备点检模板绑定", businessType = BusinessType.UPDATE)
    @PostMapping("/inspection-binding")
    public AjaxResult saveInspectionBinding(@Valid @RequestBody AssetEquipmentInspectionBinding binding) {
        Long id = equipmentInfoService.saveInspectionBinding(binding);
        return AjaxResult.success("保存成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:edit')")
    @Log(title = "设备点检模板绑定", businessType = BusinessType.DELETE)
    @DeleteMapping("/inspection-binding/{ids}")
    public AjaxResult deleteInspectionBindings(@PathVariable Long[] ids) {
        return toAjax(equipmentInfoService.deleteInspectionBindings(Arrays.asList(ids)));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:query')")
    @GetMapping("/{equipmentId}/product-relations")
    public AjaxResult listProductRelations(@PathVariable Long equipmentId) {
        return success(equipmentInfoService.listProductRelations(equipmentId));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:edit')")
    @Log(title = "设备产品工艺映射", businessType = BusinessType.UPDATE)
    @PostMapping("/product-relation")
    public AjaxResult saveProductRelation(@Valid @RequestBody AssetEquipmentProductRelation relation) {
        Long id = equipmentInfoService.saveProductRelation(relation);
        return AjaxResult.success("保存成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:equipment:edit')")
    @Log(title = "设备产品工艺映射", businessType = BusinessType.DELETE)
    @DeleteMapping("/product-relation/{ids}")
    public AjaxResult deleteProductRelations(@PathVariable Long[] ids) {
        return toAjax(equipmentInfoService.deleteProductRelations(Arrays.asList(ids)));
    }
}
