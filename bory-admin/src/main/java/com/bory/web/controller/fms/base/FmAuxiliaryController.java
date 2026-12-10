package com.bory.web.controller.fms.base;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.FmAuxiliaryItem;
import com.bory.fms.domain.FmAuxiliaryType;
import com.bory.fms.service.IFmAuxiliaryService;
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

/** 辅助核算类型与档案 */
@RestController
@RequestMapping("/fms/base/auxiliary")
public class FmAuxiliaryController extends BaseController
{
    private final IFmAuxiliaryService auxiliaryService;

    public FmAuxiliaryController(IFmAuxiliaryService auxiliaryService)
    {
        this.auxiliaryService = auxiliaryService;
    }

    @PreAuthorize("@ss.hasPermi('fms:aux:list')")
    @GetMapping("/types")
    public AjaxResult types()
    {
        return success(auxiliaryService.selectTypes());
    }

    @PreAuthorize("@ss.hasPermi('fms:aux:add')")
    @Log(title = "辅助核算类型", businessType = BusinessType.INSERT)
    @PostMapping("/types")
    public AjaxResult addType(@RequestBody FmAuxiliaryType type)
    {
        return success(auxiliaryService.createType(type));
    }

    @PreAuthorize("@ss.hasPermi('fms:aux:edit')")
    @Log(title = "辅助核算类型", businessType = BusinessType.UPDATE)
    @PutMapping("/types")
    public AjaxResult editType(@RequestBody FmAuxiliaryType type)
    {
        auxiliaryService.updateType(type);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:aux:remove')")
    @Log(title = "辅助核算类型", businessType = BusinessType.DELETE)
    @DeleteMapping("/types/{id}")
    public AjaxResult removeType(@PathVariable Long id)
    {
        auxiliaryService.deleteType(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:aux:list')")
    @GetMapping("/items")
    public TableDataInfo items(@RequestParam(required = false) Long typeId,
            @RequestParam(required = false) String keyword)
    {
        return getDataTable(auxiliaryService.selectItemPage(startPage(), typeId, keyword));
    }

    @PreAuthorize("@ss.hasPermi('fms:aux:list')")
    @GetMapping("/items/type/{typeId}")
    public AjaxResult itemsByType(@PathVariable Long typeId)
    {
        return success(auxiliaryService.selectItemsByType(typeId));
    }

    @PreAuthorize("@ss.hasPermi('fms:aux:add')")
    @Log(title = "辅助核算档案", businessType = BusinessType.INSERT)
    @PostMapping("/items")
    public AjaxResult addItem(@RequestBody FmAuxiliaryItem item)
    {
        return success(auxiliaryService.createItem(item));
    }

    @PreAuthorize("@ss.hasPermi('fms:aux:edit')")
    @Log(title = "辅助核算档案", businessType = BusinessType.UPDATE)
    @PutMapping("/items")
    public AjaxResult editItem(@RequestBody FmAuxiliaryItem item)
    {
        auxiliaryService.updateItem(item);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:aux:remove')")
    @Log(title = "辅助核算档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/items/{id}")
    public AjaxResult removeItem(@PathVariable Long id)
    {
        auxiliaryService.deleteItem(id);
        return success();
    }
}
