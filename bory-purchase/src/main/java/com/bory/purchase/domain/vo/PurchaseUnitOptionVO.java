package com.bory.purchase.domain.vo;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 计量单位下拉选项
 * <p>
 * 采购明细的 unit_id 存的是字典 erp_material_unit 的 dict_code，
 * 前端 useDict 只拿得到 dictValue，取不到 dictCode，因此由服务端直出 value/label。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class PurchaseUnitOptionVO
{
    /** 单位ID（sys_dict_data.dict_code），即明细落库的 unit_id */
    private Long value;

    /** 单位名称（sys_dict_data.dict_label） */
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
