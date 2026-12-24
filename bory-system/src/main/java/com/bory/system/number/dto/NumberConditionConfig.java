package com.bory.system.number.dto;

import java.util.List;

/**
 * 规则适用条件配置（sys_number_rule.condition_config）
 * <p>
 * 结构：{"operator":"AND","conditions":[{"field":"purchaseType","operator":"EQ","value":"RAW"}]}；
 * 空配置表示无条件匹配。
 *
 * @author bory
 */
public class NumberConditionConfig
{
    /** 组合方式 AND/OR，默认 AND */
    private String operator;

    /** 条件列表 */
    private List<NumberCondition> conditions;

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public List<NumberCondition> getConditions() { return conditions; }
    public void setConditions(List<NumberCondition> conditions) { this.conditions = conditions; }
}
