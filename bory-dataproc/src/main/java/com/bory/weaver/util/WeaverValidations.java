package com.bory.weaver.util;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.weaver.constant.WeaverConstants;

/**
 * 系统集成域的服务层校验。
 *
 * <p>提示语一律带业务名称，让前端不必再翻译是哪一条数据出了问题。
 * 本域本轮只做登记与展示，校验只覆盖字典给出的必填与取值，
 * 不做令牌有效期先后、刷新阈值等对接侧检查。</p>
 *
 * @author bory
 */
public final class WeaverValidations
{
    private WeaverValidations() { }

    /** 必填对象 */
    public static void notNull(Object value, String label)
    {
        if (value == null)
        {
            throw new ServiceException(label + "不能为空");
        }
    }

    /** 必填文本 */
    public static void requireText(String value, String label)
    {
        if (StringUtils.isBlank(value))
        {
            throw new ServiceException(label + "不能为空");
        }
    }

    /** 取库后判空：软删行与错 ID 归到同一句 */
    public static void requireFound(Object stored, String label)
    {
        if (stored == null)
        {
            throw new ServiceException(label + WeaverConstants.NOT_FOUND_MSG);
        }
    }

    /** 计数类下限：累计刷新次数不允许为负 */
    public static void notNegative(Integer value, String label)
    {
        if (value != null && value < 0)
        {
            throw new ServiceException(label + "不能为负数");
        }
    }

    /** 枚举取值：CHAR(1) 状态列按字典给的三个取值判，不做源值转换；空值走库默认值不在此拦 */
    public static void oneOf(String value, String label, String... allowed)
    {
        if (StringUtils.isEmpty(value))
        {
            return;
        }
        for (String one : allowed)
        {
            if (one.equals(value))
            {
                return;
            }
        }
        throw new ServiceException(label + "取值必须是 " + StringUtils.join(allowed, "/"));
    }
}
