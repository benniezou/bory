package com.bory.material.domain.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 物料批量归类 DTO（Q055 / BORY-12-0128 未分类治理）
 * <p>
 * 将一批未分类（或需改类）物料整体挂到目标分类节点下；目标分类必须是字典
 * erp_material_category 启用中的项（复用写侧分类守卫口径），不允许指派回未分类（0）。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public class MaterialCategoryAssignDTO
{
    /** 待归类的物料ID列表（material.id） */
    @NotEmpty(message = "物料ID列表不能为空")
    private List<Long> materialIds;

    /** 目标分类节点（sys_dict_data.dict_code，不允许 0 未分类） */
    @NotNull(message = "目标物料分类不能为空")
    private Long categoryId;

    public List<Long> getMaterialIds() { return materialIds; }
    public void setMaterialIds(List<Long> materialIds) { this.materialIds = materialIds; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
}
