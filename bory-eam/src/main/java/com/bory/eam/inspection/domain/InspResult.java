package com.bory.eam.inspection.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 统一巡检引擎表 insp_result 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("insp_result")
public class InspResult implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("task_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskId; // 任务ID，insp_task.id
    @TableField("task_item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskItemId; // 任务项目ID，insp_task_item.id
    @TableField("result_status")
    private String resultStatus; // 结果：PASS/FAIL/NOT_APPLICABLE
    @TableField("value_json")
    private String valueJson; // 结构化结果值
    @TableField("value_text")
    private String valueText; // 文本结果值
    @TableField("numeric_value")
    private BigDecimal numericValue; // 数值结果值
    @TableField("unit_snapshot")
    private String unitSnapshot; // 计量单位快照
    @TableField("is_abnormal")
    private Integer isAbnormal; // 是否异常：0否1是
    @TableField("abnormal_level")
    private String abnormalLevel; // 异常级别：LOW/MEDIUM/HIGH
    @TableField("abnormal_reason")
    private String abnormalReason; // 异常/问题描述
    @TableField("remark")
    private String remark; // 备注
    @TableField("source_type")
    private String sourceType; // 来源：MANUAL/API/SYSTEM
    @TableField("source_log_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceLogId; // 来源API日志ID，insp_api_log.id
    @TableField("collected_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime collectedAt; // 采集时间
    @TableField("collected_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long collectedBy; // 采集人ID
    @TableField("collected_by_name_snapshot")
    private String collectedByNameSnapshot; // 采集人姓名快照
    @TableField("latitude")
    private BigDecimal latitude; // 纬度
    @TableField("longitude")
    private BigDecimal longitude; // 经度
    @TableField("location_accuracy")
    private BigDecimal locationAccuracy; // 定位精度
    @TableField("result_version")
    private Integer resultVersion; // 结果版本号
    @TableField("submitted")
    private Integer submitted; // 是否已提交：0否1是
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

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public Long getTaskItemId() {
        return taskItemId;
    }

    public void setTaskItemId(Long taskItemId) {
        this.taskItemId = taskItemId;
    }

    public String getResultStatus() {
        return resultStatus;
    }

    public void setResultStatus(String resultStatus) {
        this.resultStatus = resultStatus;
    }

    public String getValueJson() {
        return valueJson;
    }

    public void setValueJson(String valueJson) {
        this.valueJson = valueJson;
    }

    public String getValueText() {
        return valueText;
    }

    public void setValueText(String valueText) {
        this.valueText = valueText;
    }

    public BigDecimal getNumericValue() {
        return numericValue;
    }

    public void setNumericValue(BigDecimal numericValue) {
        this.numericValue = numericValue;
    }

    public String getUnitSnapshot() {
        return unitSnapshot;
    }

    public void setUnitSnapshot(String unitSnapshot) {
        this.unitSnapshot = unitSnapshot;
    }

    public Integer getIsAbnormal() {
        return isAbnormal;
    }

    public void setIsAbnormal(Integer isAbnormal) {
        this.isAbnormal = isAbnormal;
    }

    public String getAbnormalLevel() {
        return abnormalLevel;
    }

    public void setAbnormalLevel(String abnormalLevel) {
        this.abnormalLevel = abnormalLevel;
    }

    public String getAbnormalReason() {
        return abnormalReason;
    }

    public void setAbnormalReason(String abnormalReason) {
        this.abnormalReason = abnormalReason;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }

    public Long getSourceLogId() {
        return sourceLogId;
    }

    public void setSourceLogId(Long sourceLogId) {
        this.sourceLogId = sourceLogId;
    }

    public LocalDateTime getCollectedAt() {
        return collectedAt;
    }

    public void setCollectedAt(LocalDateTime collectedAt) {
        this.collectedAt = collectedAt;
    }

    public Long getCollectedBy() {
        return collectedBy;
    }

    public void setCollectedBy(Long collectedBy) {
        this.collectedBy = collectedBy;
    }

    public String getCollectedByNameSnapshot() {
        return collectedByNameSnapshot;
    }

    public void setCollectedByNameSnapshot(String collectedByNameSnapshot) {
        this.collectedByNameSnapshot = collectedByNameSnapshot;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public void setLatitude(BigDecimal latitude) {
        this.latitude = latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public void setLongitude(BigDecimal longitude) {
        this.longitude = longitude;
    }

    public BigDecimal getLocationAccuracy() {
        return locationAccuracy;
    }

    public void setLocationAccuracy(BigDecimal locationAccuracy) {
        this.locationAccuracy = locationAccuracy;
    }

    public Integer getResultVersion() {
        return resultVersion;
    }

    public void setResultVersion(Integer resultVersion) {
        this.resultVersion = resultVersion;
    }

    public Integer getSubmitted() {
        return submitted;
    }

    public void setSubmitted(Integer submitted) {
        this.submitted = submitted;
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
}
