package com.bory.system.number.engine;

/**
 * 编码字段目录条目（供前端下拉与发布校验）
 *
 * @author bory
 */
public class NumberFieldDef
{
    /** 字段标识（context key） */
    private final String field;

    /** 字段名称 */
    private final String label;

    public NumberFieldDef(String field, String label)
    {
        this.field = field;
        this.label = label;
    }

    public String getField() { return field; }

    public String getLabel() { return label; }
}
