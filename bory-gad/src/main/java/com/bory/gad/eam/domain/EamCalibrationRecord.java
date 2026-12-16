package com.bory.gad.eam.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 设备校准台账（一台设备一条有效台账，续期原地更新）。
 *
 * @author bory
 * @date 2026-12-05
 */
@TableName("md_equipment_calibration_record")
public class EamCalibrationRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("factory_id")
    private Long factoryId;

    @TableField("plant_code")
    private String plantCode;

    @TableField("equip_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipId;

    /** 设备编码快照 */
    @TableField("equip_code")
    private String equipCode;

    /** 设备名称快照 */
    @TableField("equip_name")
    private String equipName;

    /** 校准证书编号 */
    @TableField("cert_no")
    private String certNo;

    /** 精度等级/允许误差 */
    @TableField("accuracy_class")
    private String accuracyClass;

    /** 校准周期（月） */
    @TableField("calibration_cycle_months")
    private Integer calibrationCycleMonths;

    /** 上次校准日期 */
    @TableField("last_cal_date")
    private LocalDate lastCalDate;

    /** 下次到期日期 */
    @TableField("next_cal_date")
    private LocalDate nextCalDate;

    /** 校准/检定机构 */
    @TableField("agency")
    private String agency;

    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    @TableLogic(value = "0", delval = "1")
    @TableField("is_deleted")
    private Integer isDeleted;

    @Version
    @TableField("version")
    private Integer version;

    /** 校准状态（查询时计算，不落库：VALID/EXPIRING_SOON/EXPIRED） */
    @TableField(exist = false)
    private String status;

    /** 到期日期起（查询条件，不落库） */
    @TableField(exist = false)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginNextCalDate;

    /** 到期日期止（查询条件，不落库） */
    @TableField(exist = false)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endNextCalDate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }

    public String getPlantCode() { return plantCode; }
    public void setPlantCode(String plantCode) { this.plantCode = plantCode; }

    public Long getEquipId() { return equipId; }
    public void setEquipId(Long equipId) { this.equipId = equipId; }

    public String getEquipCode() { return equipCode; }
    public void setEquipCode(String equipCode) { this.equipCode = equipCode; }

    public String getEquipName() { return equipName; }
    public void setEquipName(String equipName) { this.equipName = equipName; }

    public String getCertNo() { return certNo; }
    public void setCertNo(String certNo) { this.certNo = certNo; }

    public String getAccuracyClass() { return accuracyClass; }
    public void setAccuracyClass(String accuracyClass) { this.accuracyClass = accuracyClass; }

    public Integer getCalibrationCycleMonths() { return calibrationCycleMonths; }
    public void setCalibrationCycleMonths(Integer calibrationCycleMonths) { this.calibrationCycleMonths = calibrationCycleMonths; }

    public LocalDate getLastCalDate() { return lastCalDate; }
    public void setLastCalDate(LocalDate lastCalDate) { this.lastCalDate = lastCalDate; }

    public LocalDate getNextCalDate() { return nextCalDate; }
    public void setNextCalDate(LocalDate nextCalDate) { this.nextCalDate = nextCalDate; }

    public String getAgency() { return agency; }
    public void setAgency(String agency) { this.agency = agency; }

    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDate getBeginNextCalDate() { return beginNextCalDate; }
    public void setBeginNextCalDate(LocalDate beginNextCalDate) { this.beginNextCalDate = beginNextCalDate; }

    public LocalDate getEndNextCalDate() { return endNextCalDate; }
    public void setEndNextCalDate(LocalDate endNextCalDate) { this.endNextCalDate = endNextCalDate; }
}
