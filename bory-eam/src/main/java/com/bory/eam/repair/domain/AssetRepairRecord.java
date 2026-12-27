package com.bory.eam.repair.domain;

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
 * 维修工单，对应数据库表 md_equipment_repair
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("md_equipment_repair")
public class AssetRepairRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;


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

    /** 故障类型（字典 erp_eam_fault_type，可空） */
    @TableField("fault_type")
    private String faultType;

    /** 开始维修时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("start_time")
    private LocalDateTime startTime;

    /** 停机分钟（completed_time - start_time；完工时间复用既有 completedTime，不新增列） */
    @TableField("downtime_minutes")
    private Integer downtimeMinutes;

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

    /** 关联项目ID（pm_project.id），NULL=未关联；下沉方案 A，仅显式关联、无继承（PM-G79） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 更新人姓名快照 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }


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

    public String getFaultType() { return faultType; }
    public void setFaultType(String faultType) { this.faultType = faultType; }

    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

    public Integer getDowntimeMinutes() { return downtimeMinutes; }
    public void setDowntimeMinutes(Integer downtimeMinutes) { this.downtimeMinutes = downtimeMinutes; }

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

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }

    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
}
