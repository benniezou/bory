package com.bory.asset.domain.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 点检模板保存入参
 * <p>
 * id 为空走新建，非空走修改（明细整体替换）；编码唯一性由服务端按 company_id + template_code 校验。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetInspectionTemplateSaveDTO
{
    /** 主键ID（空=新建，非空=修改） */
    private Long id;

    /** 模板编码 */
    @NotBlank(message = "模板编码不能为空")
    @Size(max = 64, message = "模板编码长度不能超过64个字符")
    private String templateCode;

    /** 模板名称 */
    @NotBlank(message = "模板名称不能为空")
    @Size(max = 128, message = "模板名称长度不能超过128个字符")
    private String templateName;

    /** 适用资产大类：字典 erp_asset_category */
    @NotBlank(message = "适用资产大类不能为空")
    @Size(max = 32, message = "资产大类长度不能超过32个字符")
    private String assetCategory;

    /** 点检周期：字典 erp_asset_inspection_cycle */
    @NotBlank(message = "点检周期不能为空")
    @Size(max = 20, message = "点检周期长度不能超过20个字符")
    private String cycleType;

    /** 状态（0正常 1停用），空默认 0 */
    @Size(max = 1, message = "状态长度不能超过1个字符")
    private String status;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500个字符")
    private String remark;

    /** 检查项明细（至少一项） */
    @Valid
    private List<Item> items = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTemplateCode() { return templateCode; }
    public void setTemplateCode(String templateCode) { this.templateCode = templateCode; }

    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }

    public String getAssetCategory() { return assetCategory; }
    public void setAssetCategory(String assetCategory) { this.assetCategory = assetCategory; }

    public String getCycleType() { return cycleType; }
    public void setCycleType(String cycleType) { this.cycleType = cycleType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }

    /**
     * 检查项明细
     */
    public static class Item
    {
        /** 检查项名称 */
        @NotBlank(message = "检查项名称不能为空")
        @Size(max = 128, message = "检查项名称长度不能超过128个字符")
        private String itemName;

        /** 点检方法说明 */
        @Size(max = 255, message = "点检方法长度不能超过255个字符")
        private String checkMethod;

        /** 值类型：BOOLEAN/NUMERIC（字典 erp_asset_value_type） */
        @NotBlank(message = "检查项值类型不能为空")
        @Size(max = 20, message = "值类型长度不能超过20个字符")
        private String valueType;

        /** 上限（NUMERIC 用） */
        private BigDecimal upperLimit;

        /** 下限（NUMERIC 用） */
        private BigDecimal lowerLimit;

        /** 计量单位 */
        @Size(max = 20, message = "计量单位长度不能超过20个字符")
        private String unit;

        /** 排序（空则按提交顺序自动编号） */
        private Integer sortOrder;

        public String getItemName() { return itemName; }
        public void setItemName(String itemName) { this.itemName = itemName; }

        public String getCheckMethod() { return checkMethod; }
        public void setCheckMethod(String checkMethod) { this.checkMethod = checkMethod; }

        public String getValueType() { return valueType; }
        public void setValueType(String valueType) { this.valueType = valueType; }

        public BigDecimal getUpperLimit() { return upperLimit; }
        public void setUpperLimit(BigDecimal upperLimit) { this.upperLimit = upperLimit; }

        public BigDecimal getLowerLimit() { return lowerLimit; }
        public void setLowerLimit(BigDecimal lowerLimit) { this.lowerLimit = lowerLimit; }

        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }

        public Integer getSortOrder() { return sortOrder; }
        public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    }
}
