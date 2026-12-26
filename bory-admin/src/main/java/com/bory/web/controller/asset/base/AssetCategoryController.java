package com.bory.web.controller.asset.base;

import com.bory.fms.asset.domain.dto.AssetCategoryDepreciationSaveDTO;
import com.bory.fms.asset.domain.dto.AssetCategoryMoveDTO;
import com.bory.fms.asset.domain.dto.AssetCategoryQuery;
import com.bory.fms.asset.domain.dto.AssetCategorySaveDTO;
import com.bory.fms.asset.domain.dto.AssetCategoryStatusDTO;
import com.bory.fms.asset.service.IAssetCategoryDepreciationService;
import com.bory.fms.asset.service.IAssetCategoryService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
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
 * 固定资产分类字典Controller
 * <p>
 * 分类只回答「这项固定资产属于哪一类」；部门、地点、保管人、点检、模具业务不在本模块。
 * 树结构、引用校验、层级限制等规则全部在 Service 层，本层只做权限、参数校验与透传。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@RestController
@RequestMapping("/asset/category")
public class AssetCategoryController extends BaseController
{
    @Autowired
    private IAssetCategoryService categoryService;

    @Autowired
    private IAssetCategoryDepreciationService depreciationService;

    /**
     * 查询资产分类树（管理端，包含停用节点）
     * <p>资产台账的分类筛选也需要加载整棵树，因此同时放行 asset:info:list。</p>
     */
    @PreAuthorize("@ss.hasAnyPermi('asset:category:list,asset:info:list')")
    @GetMapping("/tree")
    public AjaxResult tree(AssetCategoryQuery query)
    {
        return success(categoryService.selectCategoryTree(query));
    }

    /**
     * 查询可选末级分类树（资产建档使用，仅启用节点）
     */
    @PreAuthorize("@ss.hasAnyPermi('asset:category:list,asset:info:list,asset:info:add,asset:info:edit')")
    @GetMapping("/leaf")
    public AjaxResult leaf()
    {
        return success(categoryService.selectAvailableLeafTree());
    }

    /**
     * 查询分类详情（分类信息 + 引用数量 + 默认折旧规则）
     */
    @PreAuthorize("@ss.hasPermi('asset:category:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(categoryService.selectCategoryDetail(id));
    }

    /**
     * 查询分类使用情况（引用数量 + 资产摘要）
     */
    @PreAuthorize("@ss.hasPermi('asset:category:query')")
    @GetMapping("/usage/{id}")
    public AjaxResult usage(@PathVariable Long id)
    {
        return success(categoryService.selectUsage(id));
    }

    /**
     * 新增分类
     */
    @PreAuthorize("@ss.hasPermi('asset:category:add')")
    @Log(title = "资产分类", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody AssetCategorySaveDTO dto)
    {
        dto.setId(null);
        return success(categoryService.createCategory(dto));
    }

    /**
     * 修改分类（编码被资产引用后禁止修改；parentId 变更请走移动接口）
     */
    @PreAuthorize("@ss.hasPermi('asset:category:edit')")
    @Log(title = "资产分类", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody AssetCategorySaveDTO dto)
    {
        categoryService.updateCategory(dto);
        return success();
    }

    /**
     * 移动分类节点（重算子树层级与路径）
     */
    @PreAuthorize("@ss.hasPermi('asset:category:edit')")
    @Log(title = "资产分类", businessType = BusinessType.UPDATE)
    @PutMapping("/move")
    public AjaxResult move(@Validated @RequestBody AssetCategoryMoveDTO dto)
    {
        categoryService.moveCategory(dto);
        return success();
    }

    /**
     * 启用/停用分类（停用要求下级先停用，启用要求上级已启用）
     */
    @PreAuthorize("@ss.hasPermi('asset:category:edit')")
    @Log(title = "资产分类", businessType = BusinessType.UPDATE)
    @PutMapping("/status")
    public AjaxResult changeStatus(@Validated @RequestBody AssetCategoryStatusDTO dto)
    {
        categoryService.changeStatus(dto.getId(), dto.getStatus());
        return success();
    }

    /**
     * 逻辑删除分类（有子分类或已被资产引用时拒绝）
     */
    @PreAuthorize("@ss.hasPermi('asset:category:remove')")
    @Log(title = "资产分类", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        categoryService.deleteCategory(id);
        return success();
    }

    /**
     * 查询分类默认折旧规则（资产建档带出默认值）
     */
    @PreAuthorize("@ss.hasAnyPermi('asset:category:list,asset:category:depreciation,asset:info:add,asset:info:edit')")
    @GetMapping("/{id}/depreciation")
    public AjaxResult getDepreciation(@PathVariable Long id)
    {
        return success(depreciationService.selectByCategoryId(id));
    }

    /**
     * 保存分类默认折旧规则（仅末级分类；只影响之后新建或重新选择该分类的资产）
     */
    @PreAuthorize("@ss.hasPermi('asset:category:depreciation')")
    @Log(title = "资产分类折旧规则", businessType = BusinessType.UPDATE)
    @PutMapping("/depreciation")
    public AjaxResult saveDepreciation(@Validated @RequestBody AssetCategoryDepreciationSaveDTO dto)
    {
        depreciationService.saveDefaultRule(dto);
        return success();
    }

    /**
     * 初始化固定资产分类模板（幂等，仅超级管理员）
     */
    @PreAuthorize("@ss.hasRole('admin')")
    @Log(title = "资产分类初始化", businessType = BusinessType.INSERT)
    @PostMapping("/seed")
    public AjaxResult seed()
    {
        return success(categoryService.seedDefaultCategories());
    }

    /**
     * 导入国标细类分类字典（幂等，仅超级管理员）。
     * <p>数据源：classpath:asset-category/national-category.tsv，共 510 条 1~5 级，
     * 同时写入每条分类的默认折旧参数（含年折旧率）。</p>
     */
    @PreAuthorize("@ss.hasRole('admin')")
    @Log(title = "资产分类初始化", businessType = BusinessType.INSERT)
    @PostMapping("/import-national")
    public AjaxResult importNational()
    {
        return success(categoryService.importNationalCategories());
    }

    /**
     * 查询固定资产折旧口径（税法口径参考表，分类页面底部展示；只读）
     */
    @PreAuthorize("@ss.hasAnyPermi('asset:category:list,asset:info:list')")
    @GetMapping("/depreciation-policy")
    public AjaxResult depreciationPolicy()
    {
        return success(categoryService.selectDepreciationPolicy());
    }
}
