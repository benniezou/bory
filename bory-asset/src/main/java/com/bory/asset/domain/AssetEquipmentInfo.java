package com.bory.asset.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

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
 * 设备资产扩展，对应数据库表 asset_equipment_info
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_equipment_info")
public class AssetEquipmentInfo extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 资产ID（asset_info.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 设备类型：字典 erp_asset_equipment_type */
    private String equipmentType;

    /** 所属车间 */
    private String workshopName;

    /** 产线编码 */
    private String prodLineCode;

    /** 额定功率(kW) */
    private BigDecimal ratedPowerKw;

    /** 电压规格 */
    private String voltageSpec;

    /** 保养周期(天) */
    private Integer maintenanceCycleDays;

    /** 上次保养日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate lastMaintainDate;

    /** 下次保养日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate nextMaintainDate;

    /** 运行状态：字典 erp_asset_running_status */
    private String runningStatus;

    /** 更新人姓名快照 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getEquipmentType() { return equipmentType; }
    public void setEquipmentType(String equipmentType) { this.equipmentType = equipmentType; }

    public String getWorkshopName() { return workshopName; }
    public void setWorkshopName(String workshopName) { this.workshopName = workshopName; }

    public String getProdLineCode() { return prodLineCode; }
    public void setProdLineCode(String prodLineCode) { this.prodLineCode = prodLineCode; }

    public BigDecimal getRatedPowerKw() { return ratedPowerKw; }
    public void setRatedPowerKw(BigDecimal ratedPowerKw) { this.ratedPowerKw = ratedPowerKw; }

    public String getVoltageSpec() { return voltageSpec; }
    public void setVoltageSpec(String voltageSpec) { this.voltageSpec = voltageSpec; }

    public Integer getMaintenanceCycleDays() { return maintenanceCycleDays; }
    public void setMaintenanceCycleDays(Integer maintenanceCycleDays) { this.maintenanceCycleDays = maintenanceCycleDays; }

    public LocalDate getLastMaintainDate() { return lastMaintainDate; }
    public void setLastMaintainDate(LocalDate lastMaintainDate) { this.lastMaintainDate = lastMaintainDate; }

    public LocalDate getNextMaintainDate() { return nextMaintainDate; }
    public void setNextMaintainDate(LocalDate nextMaintainDate) { this.nextMaintainDate = nextMaintainDate; }

    public String getRunningStatus() { return runningStatus; }
    public void setRunningStatus(String runningStatus) { this.runningStatus = runningStatus; }

    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
}
