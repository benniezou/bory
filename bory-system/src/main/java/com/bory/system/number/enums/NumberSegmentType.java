package com.bory.system.number.enums;

/**
 * 编码片段类型
 * <p>
 * 每种类型对应一个 NumberSegmentProcessor 实现；管理员可自由组合，但不能执行任意表达式。
 *
 * @author bory
 */
public enum NumberSegmentType
{
    /** 固定文本，取 segment_value */
    FIXED("固定文本", "任意固定字符串，如 PO、-"),
    /** 日期，取 format_pattern（如 yyyyMMdd） */
    DATE("日期", "按格式取业务日，如 yyyyMMdd/yyyyMM/yyMM"),
    /** 公司代码，取 context.companyCode（可被 source_field 覆盖） */
    COMPANY("公司代码", "取公司代码字段，默认 companyCode"),
    /** 工厂代码，取 context.siteCode（可被 source_field 覆盖） */
    SITE("工厂/仓库代码", "取工厂或仓库代码，默认 siteCode"),
    /** 部门代码，取 context.deptCode（可被 source_field 覆盖） */
    DEPARTMENT("部门代码", "取部门代码，默认 deptCode"),
    /** 业务字段，取 source_field 指向的 context 值 */
    FIELD("业务字段", "取字段目录中的任意业务字段"),
    /** 分类代码，取 source_field 或 context.categoryCode，支持 mapping_config 映射 */
    CATEGORY("分类代码", "取分类字段，可选映射，默认 categoryCode"),
    /** 自定义映射，取 source_field 再按 mapping_config 转换 */
    MAPPING("自定义映射", "字段值按映射表转换后输出"),
    /** 流水号，由流水分配器产出后按 sequence_length 补零 */
    SEQUENCE("流水号", "自动递增，长度/起始/重置在规则头配置"),
    /** 分隔符，取 segment_value，默认 "-" */
    SEPARATOR("分隔符", "片段间连接符，默认 -");

    private final String label;

    private final String description;

    NumberSegmentType(String label, String description)
    {
        this.label = label;
        this.description = description;
    }

    public String getLabel()
    {
        return label;
    }

    public String getDescription()
    {
        return description;
    }

    public static NumberSegmentType fromCode(String code)
    {
        if (code == null || code.trim().isEmpty())
        {
            return null;
        }
        try
        {
            return NumberSegmentType.valueOf(code.trim().toUpperCase());
        }
        catch (IllegalArgumentException e)
        {
            return null;
        }
    }
}
