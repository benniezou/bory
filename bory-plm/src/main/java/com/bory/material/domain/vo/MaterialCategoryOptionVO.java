package com.bory.material.domain.vo;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 物料分类下拉选项
 * <p>
 * material.category_id 存的是字典 erp_material_category 的 dict_code，
 * 前端 useDict 只拿得到 dictValue（如 A01），取不到 dictCode，因此由服务端直出 value/label。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class MaterialCategoryOptionVO
{
    /** 分类ID（sys_dict_data.dict_code），即物料落库的 category_id */
    private Long value;

    /** 分类名称（sys_dict_data.dict_label） */
    private String label;

    public Long getValue() { return value; }
    public void setValue(Long value) { this.value = value; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("value", getValue())
                .append("label", getLabel())
                .toString();
    }
}
