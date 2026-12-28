package com.bory.common.utils.sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.bory.common.exception.UtilException;

/**
 * 排序参数白名单只接受单列（可带 asc/desc），避免多列输入被控制器截断后生成非法 ORDER BY。
 */
class SqlUtilTest
{
    @Test
    void blankOrderByPassesThrough()
    {
        assertNull(SqlUtil.validateOrderBySql(null));
        assertEquals("", SqlUtil.validateOrderBySql(""));
    }

    @Test
    void acceptsSingleColumnWithOptionalDirection()
    {
        assertEquals("create_time", SqlUtil.validateOrderBySql("create_time"));
        assertEquals("create_time asc", SqlUtil.validateOrderBySql("create_time asc"));
        assertEquals("updated_at DESC", SqlUtil.validateOrderBySql("updated_at DESC"));
        assertEquals("u.name desc", SqlUtil.validateOrderBySql("u.name desc"));
    }

    @Test
    void rejectsMultiColumnOrderBy()
    {
        assertThrows(UtilException.class, () -> SqlUtil.validateOrderBySql("name, age"));
        assertThrows(UtilException.class, () -> SqlUtil.validateOrderBySql("name asc, age desc"));
        assertThrows(UtilException.class, () -> SqlUtil.validateOrderBySql("name age"));
        assertThrows(UtilException.class, () -> SqlUtil.validateOrderBySql("name desc extra"));
    }

    @Test
    void rejectsInjectionAndOverlongInput()
    {
        assertThrows(UtilException.class, () -> SqlUtil.validateOrderBySql("name;drop table x"));
        assertThrows(UtilException.class, () -> SqlUtil.validateOrderBySql("name desc".repeat(100)));
    }
}
