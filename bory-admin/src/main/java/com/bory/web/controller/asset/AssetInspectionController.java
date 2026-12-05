package com.bory.web.controller.asset;

import com.bory.asset.domain.dto.AssetInspectionRecordBundleDTO;
import com.bory.asset.domain.dto.AssetInspectionTemplateBundleDTO;
import com.bory.asset.domain.AssetInspectionItem;
import com.bory.asset.domain.AssetInspectionRecord;
import com.bory.asset.domain.AssetInspectionTemplate;
import com.bory.asset.service.IAssetInspectionItemService;
import com.bory.asset.service.IAssetInspectionRecordService;
import com.bory.asset.service.IAssetInspectionTemplateService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;

/**
 * 点检（项目/模板/记录）Controller
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/asset/inspection")
public class AssetInspectionController extends BaseController {

    private final IAssetInspectionItemService itemService;
    private final IAssetInspectionTemplateService templateService;
    private final IAssetInspectionRecordService recordService;

    public AssetInspectionController(IAssetInspectionItemService itemService,
                                     IAssetInspectionTemplateService templateService,
                                     IAssetInspectionRecordService recordService) {
        this.itemService = itemService;
        this.templateService = templateService;
        this.recordService = recordService;
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionItem:list')")
    @GetMapping("/item/list")
    public TableDataInfo listItems(AssetInspectionItem query) {
        return getDataTable(itemService.pageItems(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionItem:query')")
    @GetMapping("/item/{id}")
    public AjaxResult itemDetail(@PathVariable Long id) {
        return success(itemService.getItemById(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionItem:add')")
    @Log(title = "点检项目", businessType = BusinessType.INSERT)
    @PostMapping("/item")
    public AjaxResult createItem(@RequestBody AssetInspectionItem item) {
        Long id = itemService.createItem(item);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionItem:edit')")
    @Log(title = "点检项目", businessType = BusinessType.UPDATE)
    @PutMapping("/item")
    public AjaxResult updateItem(@RequestBody AssetInspectionItem item) {
        return toAjax(itemService.updateItem(item));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionItem:remove')")
    @Log(title = "点检项目", businessType = BusinessType.DELETE)
    @DeleteMapping("/item/{ids}")
    public AjaxResult deleteItems(@PathVariable Long[] ids) {
        return toAjax(itemService.deleteItems(Arrays.asList(ids)));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionTemplate:list')")
    @GetMapping("/template/list")
    public TableDataInfo listTemplates(AssetInspectionTemplate query) {
        return getDataTable(templateService.pageTemplates(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionTemplate:query')")
    @GetMapping("/template/{id}")
    public AjaxResult templateDetail(@PathVariable Long id) {
        return success(templateService.getTemplateBundle(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionTemplate:add')")
    @Log(title = "点检模板", businessType = BusinessType.INSERT)
    @PostMapping("/template")
    public AjaxResult createTemplate(@RequestBody AssetInspectionTemplateBundleDTO dto) {
        Long id = templateService.createTemplate(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionTemplate:edit')")
    @Log(title = "点检模板", businessType = BusinessType.UPDATE)
    @PutMapping("/template")
    public AjaxResult updateTemplate(@RequestBody AssetInspectionTemplateBundleDTO dto) {
        return toAjax(templateService.updateTemplate(dto));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionTemplate:remove')")
    @Log(title = "点检模板", businessType = BusinessType.DELETE)
    @DeleteMapping("/template/{ids}")
    public AjaxResult deleteTemplates(@PathVariable Long[] ids) {
        return toAjax(templateService.deleteTemplates(Arrays.asList(ids)));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionRecord:list')")
    @GetMapping("/record/list")
    public TableDataInfo listRecords(AssetInspectionRecord query) {
        return getDataTable(recordService.pageRecords(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionRecord:query')")
    @GetMapping("/record/{id}")
    public AjaxResult recordDetail(@PathVariable Long id) {
        return success(recordService.getRecordBundle(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionRecord:add')")
    @Log(title = "点检执行记录", businessType = BusinessType.INSERT)
    @PostMapping("/record")
    public AjaxResult createRecord(@RequestBody AssetInspectionRecordBundleDTO dto) {
        Long id = recordService.createRecord(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionRecord:edit')")
    @Log(title = "点检执行记录", businessType = BusinessType.UPDATE)
    @PutMapping("/record")
    public AjaxResult updateRecord(@RequestBody AssetInspectionRecordBundleDTO dto) {
        return toAjax(recordService.updateRecord(dto));
    }

    @PreAuthorize("@ss.hasPermi('asset:inspectionRecord:remove')")
    @Log(title = "点检执行记录", businessType = BusinessType.DELETE)
    @DeleteMapping("/record/{ids}")
    public AjaxResult deleteRecords(@PathVariable Long[] ids) {
        return toAjax(recordService.deleteRecords(Arrays.asList(ids)));
    }
}
