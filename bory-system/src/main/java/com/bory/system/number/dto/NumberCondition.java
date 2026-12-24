package com.bory.system.number.dto;

/**
 * 规则匹配条件（condition_config.conditions 的元素）
 * <p>
 * 字段必须来自后端注册的字段目录（NumberFieldCatalog），引擎只从上下文 Map 取值，
 * 不反射 Java 对象、不执行表达式。
 *
 * @author bory
 */
public class NumberCondition
{
    /** 上下文字段名，如 purchaseType */
    private String field;

    /** 比较操作符 EQ/NE/IN/NOT_IN/IS_NULL/NOT_NULL */
    private String operator;

    /** 比较值；IN/NOT_IN 支持数组或逗号分隔字符串 */
    private Object value;

    public String getField() { return field; }
    public void setField(String field) { this.field = field; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public Object getValue() { return value; }
    public void setValue(Object value) { this.value = value; }
}
