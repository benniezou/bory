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
import java.time.LocalDateTime;

/** 统一巡检引擎表 eam_maintenance_standard_item 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("eam_maintenance_standard_item")
public class EamMaintenanceStandardItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("standard_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long standardId; // 保养标准ID，eam_maintenance_standard.id
    @TableField("item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long itemId; // 共享项目ID，insp_item.id
    @TableField("item_version_no")
    private Integer itemVersionNo; // 项目版本号
    @TableField("operation_type")
    private String operationType; // 作业类型：CHECK/CLEAN/LUBRICATE/REPLACE/ADJUST/TEST/OTHER
    @TableField("operation_description")
    private String operationDescription; // 作业说明
    @TableField("acceptance_criteria")
    private String acceptanceCriteria; // 验收标准
    @TableField("estimated_minutes")
    private Integer estimatedMinutes; // 预计工时
    @TableField("is_required")
    private Integer isRequired; // 是否必做：0否1是
    @TableField("require_photo")
    private Integer requirePhoto; // 是否要求照片：0否1是
    @TableField("safety_notice")
    private String safetyNotice; // 安全提示
    @TableField("sort_no")
    private Integer sortNo; // 排序号
    @TableField("item_override")
    private String itemOverride; // 保养标准级项目配置覆盖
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

    public Long getStandardId() {
        return standardId;
    }

    public void setStandardId(Long standardId) {
        this.standardId = standardId;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public Integer getItemVersionNo() {
        return itemVersionNo;
    }

    public void setItemVersionNo(Integer itemVersionNo) {
        this.itemVersionNo = itemVersionNo;
    }

    public String getOperationType() {
        return operationType;
    }

    public void setOperationType(String operationType) {
        this.operationType = operationType;
    }

    public String getOperationDescription() {
        return operationDescription;
    }

    public void setOperationDescription(String operationDescription) {
        this.operationDescription = operationDescription;
    }

    public String getAcceptanceCriteria() {
        return acceptanceCriteria;
    }

    public void setAcceptanceCriteria(String acceptanceCriteria) {
        this.acceptanceCriteria = acceptanceCriteria;
    }

    public Integer getEstimatedMinutes() {
        return estimatedMinutes;
    }

    public void setEstimatedMinutes(Integer estimatedMinutes) {
        this.estimatedMinutes = estimatedMinutes;
    }

    public Integer getIsRequired() {
        return isRequired;
    }

    public void setIsRequired(Integer isRequired) {
        this.isRequired = isRequired;
    }

    public Integer getRequirePhoto() {
        return requirePhoto;
    }

    public void setRequirePhoto(Integer requirePhoto) {
        this.requirePhoto = requirePhoto;
    }

    public String getSafetyNotice() {
        return safetyNotice;
    }

    public void setSafetyNotice(String safetyNotice) {
        this.safetyNotice = safetyNotice;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }

    public String getItemOverride() {
        return itemOverride;
    }

    public void setItemOverride(String itemOverride) {
        this.itemOverride = itemOverride;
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
