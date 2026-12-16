package com.bory.mes.mold.enums;

/**
 * 模具使用类型（design §4.2.4 / 字典 erp_mold_usage_type）
 * <p>
 * PRODUCTION 必须绑定生产工单并校验工单状态与产出物料；
 * TRIAL（试模）/ DEBUG（调试）不校验工单，物料可空，产量基线按 0 处理。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public enum UsageTypeEnum
{
    /** 生产 */
    PRODUCTION("生产"),

    /** 试模 */
    TRIAL("试模"),

    /** 调试 */
    DEBUG("调试");

    private final String label;

    UsageTypeEnum(String label)
    {
        this.label = label;
    }

    public String getLabel()
    {
        return label;
    }

    /**
     * 是否为已定义的使用类型编码。
     */
    public static boolean isKnown(String code)
    {
        if (code == null)
        {
            return false;
        }
        for (UsageTypeEnum type : values())
        {
            if (type.name().equals(code))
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
        for (UsageTypeEnum type : values())
        {
            if (type.name().equals(code))
            {
                return type.label;
            }
        }
        return code;
    }
}
