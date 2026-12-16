package com.bory.gad.asset.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 折旧明细，对应数据库表 asset_depreciation_detail
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_depreciation_detail")
public class AssetDepreciationDetail extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 折旧批次ID（asset_depreciation.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long depreciationId;

    /** 计提期间（yyyy-MM） */
    private String periodMonth;

    /** 资产ID（asset_info.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 资产编号快照 */
    private String assetCode;

    /** 资产名称快照 */
    private String assetName;

    /** 原值快照 */
    private BigDecimal originalValue;

    /** 本月折旧额 */
    private BigDecimal monthDepreciationAmount;

    /** 分录类型：CHARGE 计提 / REVERSAL 冲销（字典 erp_asset_depreciation_entry） */
    private String entryType;

    /** 冲销行指向被冲销的 CHARGE 行 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reversalOfDetailId;

    /** 计提后累计折旧 */
    private BigDecimal accumulatedAfter;

    /** 计提后净值 */
    private BigDecimal netValueAfter;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getDepreciationId() { return depreciationId; }
    public void setDepreciationId(Long depreciationId) { this.depreciationId = depreciationId; }

    public String getPeriodMonth() { return periodMonth; }
    public void setPeriodMonth(String periodMonth) { this.periodMonth = periodMonth; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }

    public BigDecimal getOriginalValue() { return originalValue; }
    public void setOriginalValue(BigDecimal originalValue) { this.originalValue = originalValue; }

    public BigDecimal getMonthDepreciationAmount() { return monthDepreciationAmount; }
    public void setMonthDepreciationAmount(BigDecimal monthDepreciationAmount) { this.monthDepreciationAmount = monthDepreciationAmount; }

    public String getEntryType() { return entryType; }
    public void setEntryType(String entryType) { this.entryType = entryType; }

    public Long getReversalOfDetailId() { return reversalOfDetailId; }
    public void setReversalOfDetailId(Long reversalOfDetailId) { this.reversalOfDetailId = reversalOfDetailId; }

    public BigDecimal getAccumulatedAfter() { return accumulatedAfter; }
    public void setAccumulatedAfter(BigDecimal accumulatedAfter) { this.accumulatedAfter = accumulatedAfter; }

    public BigDecimal getNetValueAfter() { return netValueAfter; }
    public void setNetValueAfter(BigDecimal netValueAfter) { this.netValueAfter = netValueAfter; }
}
