package com.bory.fms.asset.domain.vo;

import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 资产分类使用情况（引用数量 + 资产摘要）
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCategoryUsageVO
{
    /** 分类ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 分类编码 */
    private String categoryCode;

    /** 分类名称 */
    private String categoryName;

    /** 引用资产数量 */
    private long assetCount;

    /** 资产摘要（最多 20 条） */
    private List<AssetCategoryUsageAssetVO> assets = new ArrayList<>();

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public long getAssetCount() { return assetCount; }
    public void setAssetCount(long assetCount) { this.assetCount = assetCount; }

    public List<AssetCategoryUsageAssetVO> getAssets() { return assets; }
    public void setAssets(List<AssetCategoryUsageAssetVO> assets) { this.assets = assets; }
}
