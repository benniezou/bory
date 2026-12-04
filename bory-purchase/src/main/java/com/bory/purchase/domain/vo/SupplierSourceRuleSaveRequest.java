package com.bory.purchase.domain.vo;

import java.util.List;

import com.bory.purchase.domain.SupplierSourceRule;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 分配策略保存请求：一次提交某物料某策略组下的全部供应商行
 *
 * @author bory
 * @date 2026-11-29
 */
public class SupplierSourceRuleSaveRequest
{
    /** 物料ID */
    @NotNull(message = "物料不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 分配策略组，默认 DEFAULT */
    private String allocationGroup;

    /** 组内全部策略行 */
    private List<SupplierSourceRule> rules;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getAllocationGroup() { return allocationGroup; }
    public void setAllocationGroup(String allocationGroup) { this.allocationGroup = allocationGroup; }

    public List<SupplierSourceRule> getRules() { return rules; }
    public void setRules(List<SupplierSourceRule> rules) { this.rules = rules; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("materialId", getMaterialId())
                .append("allocationGroup", getAllocationGroup())
                .append("rules", getRules() == null ? 0 : getRules().size())
                .toString();
    }
}
