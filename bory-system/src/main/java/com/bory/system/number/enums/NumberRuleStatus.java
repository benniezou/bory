package com.bory.system.number.enums;

/**
 * 编码规则状态
 *
 * @author bory
 */
public enum NumberRuleStatus
{
    /** 草稿：可编辑、不参与取号 */
    DRAFT(0),
    /** 启用：参与规则匹配 */
    ENABLED(1),
    /** 停用：历史版本保留、不参与取号 */
    DISABLED(2);

    private final int code;

    NumberRuleStatus(int code)
    {
        this.code = code;
    }

    public Integer getCode()
    {
        return code;
    }

    public static NumberRuleStatus fromCode(Integer code)
    {
        if (code == null)
        {
            return null;
        }
        for (NumberRuleStatus status : values())
        {
            if (status.code == code.intValue())
            {
                return status;
            }
        }
        return null;
    }
}
