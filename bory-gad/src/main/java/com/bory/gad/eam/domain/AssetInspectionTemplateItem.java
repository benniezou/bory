package com.bory.gad.eam.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.math.BigDecimal;

@TableName("asset_inspection_template_item")
public class AssetInspectionTemplateItem extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("factory_id")
    private Long factoryId;

    @TableField("plant_code")
    private String plantCode;

    @TableField("template_id")
    private Long templateId;

    @TableField("item_id")
    private Long itemId;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("required")
    private Integer requiredFlag;

    @TableField("standard_value")
    private String standardValue;

    @TableField("min_value")
    private BigDecimal minValue;

    @TableField("max_value")
    private BigDecimal maxValue;

    @TableLogic(value = "0", delval = "1")
    @TableField("is_deleted")
    private Integer isDeleted;

    @Version
    @TableField("version")
    private Integer version;

    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    /** 项目编码（项目库展示回填，不落库） */
    @TableField(exist = false)
    private String itemCode;

    /** 项目名称（项目库展示回填，不落库） */
    @TableField(exist = false)
    private String itemName;

    /** 检查方式（项目库展示回填，不落库） */
    @TableField(exist = false)
    private String checkMethod;

    /** 单位（项目库展示回填，不落库） */
    @TableField(exist = false)
    private String unit;

    /** 项目库标准值（展示回填，模板级 standardValue 未覆盖时前端回落使用） */
    @TableField(exist = false)
    private String itemStandardValue;

    /** 项目库下限（展示回填） */
    @TableField(exist = false)
    private BigDecimal itemMinValue;

    /** 项目库上限（展示回填） */
    @TableField(exist = false)
    private BigDecimal itemMaxValue;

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

    public String getCheckMethod() {
        return checkMethod;
    }

    public void setCheckMethod(String checkMethod) {
        this.checkMethod = checkMethod;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public String getItemStandardValue() {
        return itemStandardValue;
    }

    public void setItemStandardValue(String itemStandardValue) {
        this.itemStandardValue = itemStandardValue;
    }

    public BigDecimal getItemMinValue() {
        return itemMinValue;
    }

    public void setItemMinValue(BigDecimal itemMinValue) {
        this.itemMinValue = itemMinValue;
    }

    public BigDecimal getItemMaxValue() {
        return itemMaxValue;
    }

    public void setItemMaxValue(BigDecimal itemMaxValue) {
        this.itemMaxValue = itemMaxValue;
    }

    public String getUpdateByName() {
        return updateByName;
    }

    public void setUpdateByName(String updateByName) {
        this.updateByName = updateByName;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getFactoryId() {
        return factoryId;
    }

    public void setFactoryId(Long factoryId) {
        this.factoryId = factoryId;
    }

    public String getPlantCode() {
        return plantCode;
    }

    public void setPlantCode(String plantCode) {
        this.plantCode = plantCode;
    }

    public Long getTemplateId() {
        return templateId;
    }

    public void setTemplateId(Long templateId) {
        this.templateId = templateId;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Integer getRequiredFlag() {
        return requiredFlag;
    }

    public void setRequiredFlag(Integer requiredFlag) {
        this.requiredFlag = requiredFlag;
    }

    public String getStandardValue() {
        return standardValue;
    }

    public void setStandardValue(String standardValue) {
        this.standardValue = standardValue;
    }

    public BigDecimal getMinValue() {
        return minValue;
    }

    public void setMinValue(BigDecimal minValue) {
        this.minValue = minValue;
    }

    public BigDecimal getMaxValue() {
        return maxValue;
    }

    public void setMaxValue(BigDecimal maxValue) {
        this.maxValue = maxValue;
    }

    public Integer getIsDeleted() {
        return isDeleted;
    }

    public void setIsDeleted(Integer isDeleted) {
        this.isDeleted = isDeleted;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
}
