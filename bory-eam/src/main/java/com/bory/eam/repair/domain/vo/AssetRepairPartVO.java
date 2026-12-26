package com.bory.eam.repair.domain.vo;

import java.math.BigDecimal;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 工单备件行展示：备件行 + 领料单 + 出库明细快照（一次左连查出，不做 N+1）
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetRepairPartVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long repairId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    private Integer lineNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    private String materialCode;

    private String materialName;

    private String specModel;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long unitId;

    private String unitName;

    private BigDecimal planQty;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long issueId;

    /** 领料单号（无草稿/已作废时为空） */
    private String issueNo;

    /** 领料单状态：DRAFT / POSTED / CANCELLED */
    private String issueStatus;

    /** 实领数量（未过账为空） */
    private BigDecimal issuedQty;

    /** 过账时点成本单价 */
    private BigDecimal unitCost;

    private String lotNo;

    /** 本行已领成本；未过账时为 0 */
    public BigDecimal getPartCost()
    {
        if (issuedQty == null || unitCost == null)
        {
            return BigDecimal.ZERO;
        }
        return issuedQty.multiply(unitCost).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRepairId() { return repairId; }
    public void setRepairId(Long repairId) { this.repairId = repairId; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }

    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }

    public BigDecimal getPlanQty() { return planQty; }
    public void setPlanQty(BigDecimal planQty) { this.planQty = planQty; }

    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }

    public String getIssueNo() { return issueNo; }
    public void setIssueNo(String issueNo) { this.issueNo = issueNo; }

    public String getIssueStatus() { return issueStatus; }
    public void setIssueStatus(String issueStatus) { this.issueStatus = issueStatus; }

    public BigDecimal getIssuedQty() { return issuedQty; }
    public void setIssuedQty(BigDecimal issuedQty) { this.issuedQty = issuedQty; }

    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
}
