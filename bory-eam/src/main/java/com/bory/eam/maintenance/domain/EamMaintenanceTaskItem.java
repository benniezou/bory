package com.bory.eam.maintenance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 统一巡检引擎表 eam_maintenance_task_item 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("eam_maintenance_task_item")
public class EamMaintenanceTaskItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("maintenance_task_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long maintenanceTaskId; // 保养工单ID，eam_maintenance_task.id
    @TableField("standard_item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long standardItemId; // 保养标准项目ID，eam_maintenance_standard_item.id
    @TableField("item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long itemId; // 共享项目ID，insp_item.id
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
    @TableField("operation_type")
    private String operationType; // 作业类型：CHECK/CLEAN/LUBRICATE/REPLACE/ADJUST/TEST/OTHER
    @TableField("operation_description_snapshot")
    private String operationDescriptionSnapshot; // 作业说明快照
    @TableField("acceptance_criteria_snapshot")
    private String acceptanceCriteriaSnapshot; // 验收标准快照
    @TableField("is_required")
    private Integer isRequired; // 是否必做：0否1是
    @TableField("require_photo")
    private Integer requirePhoto; // 是否要求照片：0否1是
    @TableField("item_status")
    private String itemStatus; // 项目状态：PENDING/COMPLETED/FAILED/NOT_APPLICABLE
    @TableField("result_status")
    private String resultStatus; // 结果状态：PASS/FAIL/NOT_APPLICABLE
    @TableField("execution_result")
    private String executionResult; // 执行结果值
    @TableField("actual_minutes")
    private Integer actualMinutes; // 实际工时
    @TableField("executor_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long executorId; // 执行人ID
    @TableField("executor_name_snapshot")
    private String executorNameSnapshot; // 执行人姓名快照
    @TableField("executed_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime executedAt; // 执行时间
    @TableField("remark")
    private String remark; // 备注
    @TableField("sort_no")
    private Integer sortNo; // 排序号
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

    public Long getMaintenanceTaskId() {
        return maintenanceTaskId;
    }

    public void setMaintenanceTaskId(Long maintenanceTaskId) {
        this.maintenanceTaskId = maintenanceTaskId;
    }

    public Long getStandardItemId() {
        return standardItemId;
    }

    public void setStandardItemId(Long standardItemId) {
        this.standardItemId = standardItemId;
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

    public String getOperationType() {
        return operationType;
    }

    public void setOperationType(String operationType) {
        this.operationType = operationType;
    }

    public String getOperationDescriptionSnapshot() {
        return operationDescriptionSnapshot;
    }

    public void setOperationDescriptionSnapshot(String operationDescriptionSnapshot) {
        this.operationDescriptionSnapshot = operationDescriptionSnapshot;
    }

    public String getAcceptanceCriteriaSnapshot() {
        return acceptanceCriteriaSnapshot;
    }

    public void setAcceptanceCriteriaSnapshot(String acceptanceCriteriaSnapshot) {
        this.acceptanceCriteriaSnapshot = acceptanceCriteriaSnapshot;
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

    public String getItemStatus() {
        return itemStatus;
    }

    public void setItemStatus(String itemStatus) {
        this.itemStatus = itemStatus;
    }

    public String getResultStatus() {
        return resultStatus;
    }

    public void setResultStatus(String resultStatus) {
        this.resultStatus = resultStatus;
    }

    public String getExecutionResult() {
        return executionResult;
    }

    public void setExecutionResult(String executionResult) {
        this.executionResult = executionResult;
    }

    public Integer getActualMinutes() {
        return actualMinutes;
    }

    public void setActualMinutes(Integer actualMinutes) {
        this.actualMinutes = actualMinutes;
    }

    public Long getExecutorId() {
        return executorId;
    }

    public void setExecutorId(Long executorId) {
        this.executorId = executorId;
    }

    public String getExecutorNameSnapshot() {
        return executorNameSnapshot;
    }

    public void setExecutorNameSnapshot(String executorNameSnapshot) {
        this.executorNameSnapshot = executorNameSnapshot;
    }

    public LocalDateTime getExecutedAt() {
        return executedAt;
    }

    public void setExecutedAt(LocalDateTime executedAt) {
        this.executedAt = executedAt;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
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
