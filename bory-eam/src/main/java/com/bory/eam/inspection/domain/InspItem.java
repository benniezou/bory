package com.bory.eam.inspection.domain;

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

/** 统一巡检引擎表 insp_item 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("insp_item")
public class InspItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("item_code")
    private String itemCode; // 项目编码
    @TableField("item_name")
    private String itemName; // 项目名称
    @TableField("business_domain")
    private String businessDomain; // 业务域：ADM/EAM
    @TableField("item_usage")
    private String itemUsage; // 用途：INSPECTION巡检点检/SPECIAL专项/MAINTENANCE保养
    @TableField("category_code")
    private String categoryCode; // 项目分类编码
    @TableField("data_type")
    private String dataType; // 数据类型：BOOLEAN/NUMBER/SINGLE_SELECT/MULTI_SELECT/TEXT/DATE/DAT
    @TableField("data_source")
    private String dataSource; // 数据来源：MANUAL/API/SYSTEM
    @TableField("collection_strategy")
    private String collectionStrategy; // 采集策略：READ_ONLY/EDITABLE
    @TableField("unit")
    private String unit; // 计量单位
    @TableField("default_value")
    private String defaultValue; // 默认值
    @TableField("field_config")
    private String fieldConfig; // 控件配置、校验配置
    @TableField("description")
    private String description; // 项目说明
    @TableField("is_required")
    private Integer isRequired; // 是否必填：0否1是
    @TableField("allow_na")
    private Integer allowNa; // 是否允许不适用：0否1是
    @TableField("require_remark_on_abnormal")
    private Integer requireRemarkOnAbnormal; // 异常时必须填说明：0否1是
    @TableField("require_photo_on_abnormal")
    private Integer requirePhotoOnAbnormal; // 异常时必须传照片：0否1是
    @TableField("sort_no")
    private Integer sortNo; // 排序号
    @TableField("status")
    private String status; // 状态：ACTIVE/INACTIVE
    @TableField("version_no")
    private Integer versionNo; // 项目配置版本号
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

    public String getItemCode() {
        return itemCode;
    }

    public void setItemCode(String itemCode) {
        this.itemCode = itemCode;
    }

    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public String getBusinessDomain() {
        return businessDomain;
    }

    public void setBusinessDomain(String businessDomain) {
        this.businessDomain = businessDomain;
    }

    public String getItemUsage() {
        return itemUsage;
    }

    public void setItemUsage(String itemUsage) {
        this.itemUsage = itemUsage;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
    }

    public String getDataType() {
        return dataType;
    }

    public void setDataType(String dataType) {
        this.dataType = dataType;
    }

    public String getDataSource() {
        return dataSource;
    }

    public void setDataSource(String dataSource) {
        this.dataSource = dataSource;
    }

    public String getCollectionStrategy() {
        return collectionStrategy;
    }

    public void setCollectionStrategy(String collectionStrategy) {
        this.collectionStrategy = collectionStrategy;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public String getDefaultValue() {
        return defaultValue;
    }

    public void setDefaultValue(String defaultValue) {
        this.defaultValue = defaultValue;
    }

    public String getFieldConfig() {
        return fieldConfig;
    }

    public void setFieldConfig(String fieldConfig) {
        this.fieldConfig = fieldConfig;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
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

    public Integer getRequireRemarkOnAbnormal() {
        return requireRemarkOnAbnormal;
    }

    public void setRequireRemarkOnAbnormal(Integer requireRemarkOnAbnormal) {
        this.requireRemarkOnAbnormal = requireRemarkOnAbnormal;
    }

    public Integer getRequirePhotoOnAbnormal() {
        return requirePhotoOnAbnormal;
    }

    public void setRequirePhotoOnAbnormal(Integer requirePhotoOnAbnormal) {
        this.requirePhotoOnAbnormal = requirePhotoOnAbnormal;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getVersionNo() {
        return versionNo;
    }

    public void setVersionNo(Integer versionNo) {
        this.versionNo = versionNo;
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
