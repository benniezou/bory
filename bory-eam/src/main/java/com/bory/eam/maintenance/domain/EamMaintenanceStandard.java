package com.bory.eam.maintenance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 统一巡检引擎表 eam_maintenance_standard 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("eam_maintenance_standard")
public class EamMaintenanceStandard implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("standard_code")
    private String standardCode; // 保养标准编码
    @TableField("standard_name")
    private String standardName; // 保养标准名称
    @TableField("template_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long templateId; // 共享检查模板ID，insp_template.id
    @TableField("equipment_category_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentCategoryId; // 设备分类ID
    @TableField("equipment_model")
    private String equipmentModel; // 设备型号
    @TableField("maintenance_type")
    private String maintenanceType; // 保养类型：ROUTINE/PREVENTIVE/OVERHAUL
    @TableField("standard_version")
    private Integer standardVersion; // 标准版本号
    @TableField("estimated_minutes")
    private Integer estimatedMinutes; // 预计工时
    @TableField("safety_requirement")
    private String safetyRequirement; // 安全要求
    @TableField("tool_requirement")
    private String toolRequirement; // 工具要求
    @TableField("material_requirement")
    private String materialRequirement; // 物料要求
    @TableField("status")
    private String status; // 状态：DRAFT/ACTIVE/INACTIVE
    @TableField("effective_from")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveFrom; // 生效日期
    @TableField("effective_to")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveTo; // 失效日期
    @TableField("remark")
    private String remark; // 备注
    @TableField("create_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createBy; // 创建人ID
    @TableField("create_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime; // 创建时间
    @TableField("update_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updateBy; // 更新人ID
    @TableField("update_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime; // 更新时间
    @TableField("del_flag")
    @TableLogic(value = "0", delval = "2")
    private String delFlag; // 删除标志

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getStandardCode() {
        return standardCode;
    }

    public void setStandardCode(String standardCode) {
        this.standardCode = standardCode;
    }

    public String getStandardName() {
        return standardName;
    }

    public void setStandardName(String standardName) {
        this.standardName = standardName;
    }

    public Long getTemplateId() {
        return templateId;
    }

    public void setTemplateId(Long templateId) {
        this.templateId = templateId;
    }

    public Long getEquipmentCategoryId() {
        return equipmentCategoryId;
    }

    public void setEquipmentCategoryId(Long equipmentCategoryId) {
        this.equipmentCategoryId = equipmentCategoryId;
    }

    public String getEquipmentModel() {
        return equipmentModel;
    }

    public void setEquipmentModel(String equipmentModel) {
        this.equipmentModel = equipmentModel;
    }

    public String getMaintenanceType() {
        return maintenanceType;
    }

    public void setMaintenanceType(String maintenanceType) {
        this.maintenanceType = maintenanceType;
    }

    public Integer getStandardVersion() {
        return standardVersion;
    }

    public void setStandardVersion(Integer standardVersion) {
        this.standardVersion = standardVersion;
    }

    public Integer getEstimatedMinutes() {
        return estimatedMinutes;
    }

    public void setEstimatedMinutes(Integer estimatedMinutes) {
        this.estimatedMinutes = estimatedMinutes;
    }

    public String getSafetyRequirement() {
        return safetyRequirement;
    }

    public void setSafetyRequirement(String safetyRequirement) {
        this.safetyRequirement = safetyRequirement;
    }

    public String getToolRequirement() {
        return toolRequirement;
    }

    public void setToolRequirement(String toolRequirement) {
        this.toolRequirement = toolRequirement;
    }

    public String getMaterialRequirement() {
        return materialRequirement;
    }

    public void setMaterialRequirement(String materialRequirement) {
        this.materialRequirement = materialRequirement;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public void setEffectiveFrom(LocalDate effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public void setEffectiveTo(LocalDate effectiveTo) {
        this.effectiveTo = effectiveTo;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Long getCreateBy() {
        return createBy;
    }

    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Long getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
