package com.bory.eam.inspection.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 统一巡检引擎表 insp_task_item 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("insp_task_item")
public class InspTaskItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("task_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskId; // 任务ID，insp_task.id
    @TableField("item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long itemId; // 项目ID，insp_item.id
    @TableField("item_code_snapshot")
    private String itemCodeSnapshot; // 项目编码快照
    @TableField("item_name_snapshot")
    private String itemNameSnapshot; // 项目名称快照
    @TableField("item_version_no")
    private Integer itemVersionNo; // 项目版本号快照
    @TableField("data_type_snapshot")
    private String dataTypeSnapshot; // 数据类型快照：BOOLEAN/NUMBER/SINGLE_SELECT/MULTI_SELECT/TEXT/DATE/D
    @TableField("data_source_snapshot")
    private String dataSourceSnapshot; // 数据来源快照：MANUAL/API/SYSTEM
    @TableField("collection_strategy_snapshot")
    private String collectionStrategySnapshot; // 采集策略快照：READ_ONLY/EDITABLE
    @TableField("field_config_snapshot")
    private String fieldConfigSnapshot; // 字段/控件配置快照
    @TableField("rule_snapshot")
    private String ruleSnapshot; // 规则快照
    @TableField("sort_no")
    private Integer sortNo; // 排序号
    @TableField("is_required")
    private Integer isRequired; // 是否必填：0否1是
    @TableField("allow_na")
    private Integer allowNa; // 是否允许不适用：0否1是
    @TableField("require_photo")
    private Integer requirePhoto; // 是否要求照片：0否1是
    @TableField("require_remark")
    private Integer requireRemark; // 是否要求备注：0否1是
    @TableField("item_status")
    private String itemStatus; // 项目状态：PENDING/COMPLETED/FAILED/NOT_APPLICABLE
    @TableField("version")
    private Integer version; // 乐观锁版本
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

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public String getItemCodeSnapshot() {
        return itemCodeSnapshot;
    }

    public void setItemCodeSnapshot(String itemCodeSnapshot) {
        this.itemCodeSnapshot = itemCodeSnapshot;
    }

    public String getItemNameSnapshot() {
        return itemNameSnapshot;
    }

    public void setItemNameSnapshot(String itemNameSnapshot) {
        this.itemNameSnapshot = itemNameSnapshot;
    }

    public Integer getItemVersionNo() {
        return itemVersionNo;
    }

    public void setItemVersionNo(Integer itemVersionNo) {
        this.itemVersionNo = itemVersionNo;
    }

    public String getDataTypeSnapshot() {
        return dataTypeSnapshot;
    }

    public void setDataTypeSnapshot(String dataTypeSnapshot) {
        this.dataTypeSnapshot = dataTypeSnapshot;
    }

    public String getDataSourceSnapshot() {
        return dataSourceSnapshot;
    }

    public void setDataSourceSnapshot(String dataSourceSnapshot) {
        this.dataSourceSnapshot = dataSourceSnapshot;
    }

    public String getCollectionStrategySnapshot() {
        return collectionStrategySnapshot;
    }

    public void setCollectionStrategySnapshot(String collectionStrategySnapshot) {
        this.collectionStrategySnapshot = collectionStrategySnapshot;
    }

    public String getFieldConfigSnapshot() {
        return fieldConfigSnapshot;
    }

    public void setFieldConfigSnapshot(String fieldConfigSnapshot) {
        this.fieldConfigSnapshot = fieldConfigSnapshot;
    }

    public String getRuleSnapshot() {
        return ruleSnapshot;
    }

    public void setRuleSnapshot(String ruleSnapshot) {
        this.ruleSnapshot = ruleSnapshot;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }

    public Integer getIsRequired() {
        return isRequired;
    }

    public void setIsRequired(Integer isRequired) {
        this.isRequired = isRequired;
    }

    public Integer getAllowNa() {
        return allowNa;
    }

    public void setAllowNa(Integer allowNa) {
        this.allowNa = allowNa;
    }

    public Integer getRequirePhoto() {
        return requirePhoto;
    }

    public void setRequirePhoto(Integer requirePhoto) {
        this.requirePhoto = requirePhoto;
    }

    public Integer getRequireRemark() {
        return requireRemark;
    }

    public void setRequireRemark(Integer requireRemark) {
        this.requireRemark = requireRemark;
    }

    public String getItemStatus() {
        return itemStatus;
    }

    public void setItemStatus(String itemStatus) {
        this.itemStatus = itemStatus;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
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
