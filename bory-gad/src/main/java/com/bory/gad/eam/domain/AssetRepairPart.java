package com.bory.gad.eam.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 维修工单备件行，对应数据库表 md_equipment_repair_part
 * <p>只存「计划领用了什么」，不存「实际领了多少/多少钱」：数量与成本在 inv_issue_item 上，
 * 查询时按 {@code source_line_id = md_equipment_repair_part.id} join 得出（design §2.5）。</p>
 *
 * @author bory
 * @date 2026-12-04
 */
@TableName("md_equipment_repair_part")
public class AssetRepairPart extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long repairId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 工单内备件行号（10/20/30…，不与 inv_issue_item.line_no 对齐） */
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

    /** 本行归属的出库单ID；重新登记会开新草稿，所以同一工单可对应多张 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long issueId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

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
}
