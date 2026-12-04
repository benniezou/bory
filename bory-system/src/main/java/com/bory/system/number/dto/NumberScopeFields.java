package com.bory.system.number.dto;

import java.util.List;

/**
 * 自定义流水范围字段配置（sys_number_rule.scope_fields）
 * <p>
 * 结构：{"fields":["companyCode","purchaseType"]}；后端按固定顺序规范化字段值生成 sequence_key，
 * 不允许直接拼接未经处理的字符串。
 *
 * @author bory
 */
public class NumberScopeFields
{
    /** 参与流水隔离的上下文字段 */
    private List<String> fields;

    public List<String> getFields() { return fields; }
    public void setFields(List<String> fields) { this.fields = fields; }
}
