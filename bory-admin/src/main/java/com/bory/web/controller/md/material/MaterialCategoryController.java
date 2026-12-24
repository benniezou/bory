package com.bory.web.controller.md.material;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.material.domain.dto.MaterialCategoryAssignDTO;
import com.bory.material.domain.dto.MaterialCategoryNodeDTO;
import com.bory.material.service.IMaterialCategoryService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 物料分类层级与未分类治理Controller（Q055 / BORY-12-0128）
 * <p>
 * 分类本体仍是字典 erp_material_category（/material/info/categoryOptions 下拉不变），
 * 本 Controller 在其上叠加树形承载与治理端点：
 * - 树：GET /material/category/tree（含直接/汇总物料计数）
 * - 层级维护：POST /material/category/node（upsert，含移动）、DELETE /material/category/node/{dictCode}
 * - 未分类治理：GET /material/category/uncategorized/stats、POST /material/category/assign（批量归类）
 * 写守卫在 {@link IMaterialCategoryService} 服务层统一收口；业务分类清单属产品决策，系统不预置层级数据。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@RestController
@RequestMapping("/material/category")
public class MaterialCategoryController extends BaseController
{
    @Autowired
    private IMaterialCategoryService materialCategoryService;

    /**
     * 查询物料分类树（字典分类全集 + 层级 + 物料计数）
     */
    @PreAuthorize("@ss.hasPermi('material:category:list')")
    @GetMapping("/tree")
    public AjaxResult tree()
    {
        return success(materialCategoryService.selectCategoryTree());
    }

    /**
     * 未分类治理统计：未分类数量/占比与层级建设进度
     */
    @PreAuthorize("@ss.hasPermi('material:category:list')")
    @GetMapping("/uncategorized/stats")
    public AjaxResult uncategorizedStats()
    {
        return success(materialCategoryService.selectUncategorizedStats());
    }

    /**
     * 维护分类层级（upsert：无行新建、有行视为移动/改排序）
     */
    @PreAuthorize("@ss.hasPermi('material:category:edit')")
    @Log(title = "物料分类层级", businessType = BusinessType.UPDATE)
    @PostMapping("/node")
    public AjaxResult saveNode(@Valid @RequestBody MaterialCategoryNodeDTO dto)
    {
        return success(materialCategoryService.saveCategoryNode(dto));
    }

    /**
     * 移除分类层级配置（存在子节点时禁止，仅回收结构、不动字典值）
     */
    @PreAuthorize("@ss.hasPermi('material:category:remove')")
    @Log(title = "物料分类层级", businessType = BusinessType.DELETE)
    @DeleteMapping("/node/{dictCode}")
    public AjaxResult removeNode(@PathVariable Long dictCode)
    {
        return toAjax(materialCategoryService.removeCategoryNode(dictCode));
    }

    /**
     * 批量归类（未分类治理动作，目标必须是字典启用项）
     */
    @PreAuthorize("@ss.hasPermi('material:category:assign')")
    @Log(title = "物料批量归类", businessType = BusinessType.UPDATE)
    @PostMapping("/assign")
    public AjaxResult assign(@Valid @RequestBody MaterialCategoryAssignDTO dto)
    {
        return success(materialCategoryService.assignMaterials(dto));
    }
}
