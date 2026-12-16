package com.bory.mes.mold.enums;

/**
 * 模具使用记录状态（design §4.2.4 / 字典 erp_mold_usage_status）
 * <p>
 * USING 由 uk_mold_active 生成列保证同一模具仅一条；下模置 COMPLETED，
 * 冲销置 CANCELLED（006）。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public enum UsageStatusEnum
{
    /** 使用中（占用模具） */
    USING("使用中"),

    /** 已完成（下模结算） */
    COMPLETED("已完成"),

    /** 已冲销 */
    CANCELLED("已冲销");

    private final String label;

    UsageStatusEnum(String label)
    {
        this.label = label;
    }

    public String getLabel()
    {
        return label;
    }

    /**
     * 是否为已定义的状态编码。
     */
    public static boolean isKnown(String code)
    {
        if (code == null)
        {
            return false;
        }
        for (UsageStatusEnum status : values())
        {
            if (status.name().equals(code))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * 中文标签；未识别的编码原样返回，便于日志排查。
     */
    public static String labelOf(String code)
    {
        for (UsageStatusEnum status : values())
        {
            if (status.name().equals(code))
            {
                return status.label;
            }
        }
        return code;
    }
}
