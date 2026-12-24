package com.bory.gad.asset.domain.vo;

import com.bory.gad.asset.domain.AssetCategory;

/**
 * 资产分类详情（分类信息 + 引用资产数量 + 默认折旧规则）
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCategoryDetailVO
{
    /** 分类信息 */
    private AssetCategory category;

    /** 引用资产数量（未删除资产） */
    private long assetCount;

    /** 默认折旧规则 */
    private AssetCategoryDepreciationVO depreciation;

    public AssetCategory getCategory() { return category; }
    public void setCategory(AssetCategory category) { this.category = category; }

    public long getAssetCount() { return assetCount; }
    public void setAssetCount(long assetCount) { this.assetCount = assetCount; }

    public AssetCategoryDepreciationVO getDepreciation() { return depreciation; }
    public void setDepreciation(AssetCategoryDepreciationVO depreciation) { this.depreciation = depreciation; }
}
