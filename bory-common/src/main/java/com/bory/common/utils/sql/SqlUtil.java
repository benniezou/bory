package com.bory.common.utils.sql;

import com.bory.common.exception.UtilException;
import com.bory.common.utils.StringUtils;

/**
 * sql操作工具类
 * 
 * @author bory
 */
public class SqlUtil
{
    /**
     * 仅支持单个排序列：字母、数字、下划线、小数点，以及可选的 asc/desc 方向。
     */
    public static String SQL_PATTERN = "[a-zA-Z0-9_.]+(?:\\s+(?i:asc|desc))?";

    /**
     * 限制orderBy最大长度
     */
    private static final int ORDER_BY_MAX_LENGTH = 500;

    /**
     * 校验单列排序表达式并原样返回（不做 SQL 转义，仅做白名单校验）。
     */
    public static String validateOrderBySql(String value)
    {
        if (StringUtils.isNotEmpty(value) && !isValidOrderBySql(value))
        {
            throw new UtilException("参数不符合规范，不能进行查询");
        }
        if (StringUtils.length(value) > ORDER_BY_MAX_LENGTH)
        {
            throw new UtilException("参数已超过最大限制，不能进行查询");
        }
        return value;
    }

    /**
     * 验证 order by 语法是否符合规范（单列 + 可选方向）
     */
    public static boolean isValidOrderBySql(String value)
    {
        return value.matches(SQL_PATTERN);
    }
}
