package com.bory.web.controller.qms.masterdata;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qms.inspection.domain.InspectionItem;
import com.bory.qms.masterdata.service.IMasterDataService;

import jakarta.validation.Valid;

/**
 * 检验项目Controller
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/item")
public class ItemController extends BaseController
{
    @Autowired
    private IMasterDataService masterDataService;

    @PreAuthorize("@ss.hasPermi('qms:item:list')")
    @GetMapping("/list")
    public TableDataInfo list(InspectionItem query)
    {
        return getDataTable(masterDataService.selectItemPage(startPage(), query));
    }

    /**
     * 下拉选项（仅启用）
     */
    @PreAuthorize("@ss.hasPermi('qms:item:list')")
    @GetMapping("/options")
    public AjaxResult options()
    {
        return success(masterDataService.selectItemList());
    }

    @PreAuthorize("@ss.hasPermi('qms:item:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(masterDataService.selectItem(id));
    }

    @PreAuthorize("@ss.hasPermi('qms:item:add')")
    @Log(title = "检验项目", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody InspectionItem item)
    {
        masterDataService.createItem(item, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:item:edit')")
    @Log(title = "检验项目", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody InspectionItem item)
    {
        masterDataService.updateItem(item, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:item:remove')")
    @Log(title = "检验项目", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        masterDataService.deleteItem(id);
        return success();
    }
}
