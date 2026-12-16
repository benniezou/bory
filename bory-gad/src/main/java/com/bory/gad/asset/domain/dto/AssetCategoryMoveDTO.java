package com.bory.gad.asset.domain.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 资产分类移动入参
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCategoryMoveDTO
{
    /** 被移动的分类ID */
    @NotNull(message = "分类ID不能为空")
    private Long id;

    /** 目标父级分类ID（空=移动为一级分类） */
    private Long parentId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
}
