package com.bory.web.controller.asset;

import com.bory.asset.domain.AssetInspectionTemplate;
import com.bory.asset.domain.dto.AssetInspectionTemplateSaveDTO;
import com.bory.asset.service.IAssetInspectionService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 点检模板Controller
 * <p>
 * 修改与新增共用 saveTemplate：明细整体替换；删除时若模板已被点检记录引用则仅允许停用。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/asset/inspect-template")
public class AssetInspectionTemplateController extends BaseController
{
    @Autowired
    private IAssetInspectionService inspectionService;

    /**
     * 点检模板分页（编码/名称/大类/周期/状态）
     */
    @PreAuthorize("@ss.hasPermi('asset:inspectTemplate:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetInspectionTemplate query)
    {
        return getDataTable(inspectionService.selectTemplatePage(startPage(), query));
    }

    /**
     * 点检模板详情（含明细项）
     */
    @PreAuthorize("@ss.hasPermi('asset:inspectTemplate:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(inspectionService.selectTemplateDetail(id));
    }

    /**
     * 新增点检模板
     */
    @PreAuthorize("@ss.hasPermi('asset:inspectTemplate:add')")
    @Log(title = "点检模板", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody AssetInspectionTemplateSaveDTO dto)
    {
        // add/edit 共用 saveTemplate，REST 层分隔权限语义：POST 只能新建
        if (dto.getId() != null)
        {
            throw new ServiceException("新增点检模板不允许携带模板ID");
        }
        return success(inspectionService.saveTemplate(dto));
    }

    /**
     * 修改点检模板（明细整体替换）
     */
    @PreAuthorize("@ss.hasPermi('asset:inspectTemplate:edit')")
    @Log(title = "点检模板", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody AssetInspectionTemplateSaveDTO dto)
    {
        // add/edit 共用 saveTemplate，REST 层分隔权限语义：PUT 只能修改
        if (dto.getId() == null)
        {
            throw new ServiceException("修改点检模板必须携带模板ID");
        }
        return success(inspectionService.saveTemplate(dto));
    }

    /**
     * 删除点检模板（已被点检记录引用时拒绝）
     */
    @PreAuthorize("@ss.hasPermi('asset:inspectTemplate:remove')")
    @Log(title = "点检模板", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        inspectionService.deleteTemplate(id);
        return success();
    }
}
