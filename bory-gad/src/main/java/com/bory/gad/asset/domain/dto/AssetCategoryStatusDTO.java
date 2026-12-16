package com.bory.gad.asset.domain.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 资产分类启用/停用入参
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCategoryStatusDTO
{
    /** 分类ID */
    @NotNull(message = "分类ID不能为空")
    private Long id;

    /** 目标状态：1启用，0停用 */
    @NotNull(message = "状态不能为空")
    private Integer status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
