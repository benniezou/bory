package com.bory.gad.asset.domain.vo;

import java.math.BigDecimal;
import java.util.List;

import com.bory.gad.asset.domain.AssetChangeRecord;
import com.bory.gad.asset.domain.AssetDepreciationDetail;
import com.bory.gad.asset.domain.AssetInfo;

/**
 * 《财产设备管制卡》资产侧聚合视图。
 * <p>
 * 上半部：资产主档（财务与基础属性）；下半部：折旧情况明细 + 移动情形履历。
 * 已计提月数与每月折旧额由折旧明细实时推导，不在 asset_info 冗余存储，避免账实漂移。
 * </p>
 *
 * @author bory
 */
public class AssetControlCardVO
{
    /** 资产主档 */
    private AssetInfo asset;

    /** 主项类别名称（分类树第一级） */
    private String mainCategoryName;

    /** 已计提月数（CHARGE 行数 - REVERSAL 行数） */
    private Integer depreciatedMonths;

    /** 每月折旧额（最近一期计提口径；无计提记录时按直线法推导） */
    private BigDecimal monthlyDepreciation;

    /** 折旧情况明细（按期间倒序） */
    private List<AssetDepreciationDetail> depreciations;

    /** 移动情形履历（调拨/地点/保管人/报废，按发生时间倒序） */
    private List<AssetChangeRecord> movements;

    public AssetInfo getAsset() { return asset; }
    public void setAsset(AssetInfo asset) { this.asset = asset; }

    public String getMainCategoryName() { return mainCategoryName; }
    public void setMainCategoryName(String mainCategoryName) { this.mainCategoryName = mainCategoryName; }

    public Integer getDepreciatedMonths() { return depreciatedMonths; }
    public void setDepreciatedMonths(Integer depreciatedMonths) { this.depreciatedMonths = depreciatedMonths; }

    public BigDecimal getMonthlyDepreciation() { return monthlyDepreciation; }
    public void setMonthlyDepreciation(BigDecimal monthlyDepreciation) { this.monthlyDepreciation = monthlyDepreciation; }

    public List<AssetDepreciationDetail> getDepreciations() { return depreciations; }
    public void setDepreciations(List<AssetDepreciationDetail> depreciations) { this.depreciations = depreciations; }

    public List<AssetChangeRecord> getMovements() { return movements; }
    public void setMovements(List<AssetChangeRecord> movements) { this.movements = movements; }
}
