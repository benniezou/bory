package com.bory.hrm.support;

/**
 * HRM 人员类别与工号前缀映射。
 * <p>
 * 正式工 202612001、劳务工 L202612001、合约工 H202612001、宝妈 X202612001；
 * 编号规则为「类别前缀（正式工为空）+ yyyyMM + 3 位月流水」，按月重置。
 * </p>
 *
 * @author bory
 * @date 2026-12-21
 */
public enum EmployeeCategory
{
    EMPLOYEE("EMPLOYEE", "正式工", ""),
    LABOR("LABOR", "劳务工", "L"),
    CONTRACT("CONTRACT", "合约工", "H"),
    MOM("MOM", "宝妈", "X");

    private final String code;

    private final String label;

    private final String prefix;

    EmployeeCategory(String code, String label, String prefix)
    {
        this.code = code;
        this.label = label;
        this.prefix = prefix;
    }

    public String getCode()
    {
        return code;
    }

    public String getLabel()
    {
        return label;
    }

    public String getPrefix()
    {
        return prefix;
    }

    public static EmployeeCategory fromCode(String code)
    {
        if (code == null)
        {
            return null;
        }
        for (EmployeeCategory category : values())
        {
            if (category.code.equals(code))
            {
                return category;
            }
        }
        return null;
    }
}
