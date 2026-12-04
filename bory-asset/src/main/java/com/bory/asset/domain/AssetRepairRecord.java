package com.bory.asset.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 维修工单，对应数据库表 asset_repair_record
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_repair_record")
public class AssetRepairRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 维修单号（编码中心 ASSET_REPAIR 发号） */
    private String repairNo;

    /** 资产ID（asset_info.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 资产编号快照 */
    private String assetCode;

    /** 资产名称快照 */
    private String assetName;

    /** 来源：字典 erp_asset_repair_source */
    private String sourceType;

    /** 来源单据ID（点检记录ID） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceId;

    /** 故障描述 */
    private String faultDesc;

    /** 维修状态：字典 erp_asset_repair_status */
    private String repairStatus;

    /** 维修人姓名 */
    private String repairPersonName;

    /** 维修总成本快照（完结时服务端算 = other_cost + 已过账备件成本，不接受前端直传） */
    private BigDecimal repairCost;

    /** 人工/外包等非备件费用（完结时可填） */
    private BigDecimal otherCost;

    /** 处理方案 */
    private String solutionDesc;

    /** 完结时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime completedTime;

    /** 更新人姓名快照 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getRepairNo() { return repairNo; }
    public void setRepairNo(String repairNo) { this.repairNo = repairNo; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }

    public String getFaultDesc() { return faultDesc; }
    public void setFaultDesc(String faultDesc) { this.faultDesc = faultDesc; }

    public String getRepairStatus() { return repairStatus; }
    public void setRepairStatus(String repairStatus) { this.repairStatus = repairStatus; }

    public String getRepairPersonName() { return repairPersonName; }
    public void setRepairPersonName(String repairPersonName) { this.repairPersonName = repairPersonName; }

    public BigDecimal getRepairCost() { return repairCost; }
    public void setRepairCost(BigDecimal repairCost) { this.repairCost = repairCost; }

    public BigDecimal getOtherCost() { return otherCost; }
    public void setOtherCost(BigDecimal otherCost) { this.otherCost = otherCost; }

    public String getSolutionDesc() { return solutionDesc; }
    public void setSolutionDesc(String solutionDesc) { this.solutionDesc = solutionDesc; }

    public LocalDateTime getCompletedTime() { return completedTime; }
    public void setCompletedTime(LocalDateTime completedTime) { this.completedTime = completedTime; }

    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
}
