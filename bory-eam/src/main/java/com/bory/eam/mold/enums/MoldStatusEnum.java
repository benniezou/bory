package com.bory.eam.mold.enums;

/**
 * 模具状态（design §4.3 / 字典 erp_mold_status）
 * <p>
 * 状态迁移关系不放在枚举里：合法迁移表按设计硬编码在 MoldStateServiceImpl，
 * 本枚举只提供编码校验与中文标签，避免两处定义漂移。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public enum MoldStatusEnum
{
    /** 草稿（建档初始状态） */
    DRAFT("草稿"),

    /** 待验收（已提交验收） */
    PENDING_ACCEPTANCE("待验收"),

    /** 可用（可上模） */
    AVAILABLE("可用"),

    /** 使用中（已上模） */
    IN_USE("使用中"),

    /** 保养中 */
    MAINTENANCE("保养中"),

    /** 维修中 */
    REPAIRING("维修中"),

    /** 已锁定（寿命达上限，需放行） */
    LOCKED("已锁定"),

    /** 已报废（不可逆） */
    SCRAPPED("已报废");

    private final String label;

    MoldStatusEnum(String label)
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
        for (MoldStatusEnum status : values())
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
        for (MoldStatusEnum status : values())
        {
            if (status.name().equals(code))
            {
                return status.label;
            }
        }
        return code;
    }
}
