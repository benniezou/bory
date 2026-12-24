package com.bory.system.number.enums;

/**
 * 流水号范围
 * <p>
 * 决定「流水是否独立」，不一定要求编码里包含该字段；CUSTOM 由 scope_fields 指定字段组合。
 *
 * @author bory
 */
public enum NumberSequenceScope
{
    /** 整条规则共享流水 */
    GLOBAL(null),
    /** 每个公司独立流水 */
    COMPANY("companyCode"),
    /** 每个工厂独立流水 */
    SITE("siteCode"),
    /** 每个分类独立流水 */
    CATEGORY("categoryCode"),
    /** 管理员指定字段组合独立流水 */
    CUSTOM(null);

    /** 该范围对应的默认上下文字段 */
    private final String defaultField;

    NumberSequenceScope(String defaultField)
    {
        this.defaultField = defaultField;
    }

    public String getDefaultField()
    {
        return defaultField;
    }

    public static NumberSequenceScope fromCode(String code)
    {
        if (code == null || code.trim().isEmpty())
        {
            return GLOBAL;
        }
        try
        {
            return NumberSequenceScope.valueOf(code.trim().toUpperCase());
        }
        catch (IllegalArgumentException e)
        {
            return null;
        }
    }
}
