package com.bory.common.core.page;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 分页参数严格解析（DEF-008）。
 *
 * 只测 strictInt 这一个纯函数：它守着「非法分页参数不得静默回落默认值」这条契约，
 * 不碰 Servlet，所以直调即可，不需要 MockMvc。
 * HTTP 层的真实表现（code=400 + 可读文案）由
 * erp-test/api/def008_009_contract_smoke.py 覆盖——那里才验证 Spring 绑定与异常处理的接线。
 */
class TableSupportTest
{
    @Test
    @DisplayName("不传参数时回落默认值")
    void defaultsWhenAbsent()
    {
        assertEquals(1, TableSupport.strictInt("pageNum", null, 1));
        assertEquals(1, TableSupport.strictInt("pageNum", "", 1));
        assertEquals(10, TableSupport.strictInt("pageSize", null, 10));
        // 纯空白（URL 里的 %20）按未传处理，不算非法参数
        assertEquals(10, TableSupport.strictInt("pageSize", "   ", 10));
    }

    @Test
    @DisplayName("合法整数原样返回并去掉首尾空白")
    void acceptsValidInteger()
    {
        assertEquals(3, TableSupport.strictInt("pageNum", "3", 1));
        assertEquals(3, TableSupport.strictInt("pageNum", " 3 ", 1));
        assertEquals(500, TableSupport.strictInt("pageSize", "500", 10));
    }

    @ParameterizedTest
    @ValueSource(strings = { "abc", "1.5", "1,2", "0x10", "--1", "2147483648" })
    @DisplayName("非整数直接拒绝，不再回落默认值")
    void rejectsNonInteger(String raw)
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> TableSupport.strictInt("pageNum", raw, 1));
        assertEquals(HttpStatus.BAD_REQUEST, e.getCode(), "非法分页参数必须是 400 语义");
        assertTrue(e.getMessage().contains("pageNum"), "提示未指出参数名：" + e.getMessage());
        assertTrue(e.getMessage().contains("整数"), "提示未说明期望：" + e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = { "0", "-1", "-999" })
    @DisplayName("0 与负数直接拒绝")
    void rejectsNonPositive(String raw)
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> TableSupport.strictInt("pageSize", raw, 10));
        assertEquals(HttpStatus.BAD_REQUEST, e.getCode(), "非正分页参数必须是 400 语义");
        assertTrue(e.getMessage().contains("pageSize"), "提示未指出参数名：" + e.getMessage());
        assertTrue(e.getMessage().contains("大于 0"), "提示未说明期望：" + e.getMessage());
    }

    @Test
    @DisplayName("回显值截断到 50 字符")
    void truncatesLongEcho()
    {
        String longValue = "x".repeat(120);
        ServiceException e = assertThrows(ServiceException.class,
                () -> TableSupport.strictInt("pageNum", longValue, 1));
        assertTrue(e.getMessage().contains("x".repeat(50) + "..."), "回显值未按 50 字符截断");
        assertFalse(e.getMessage().contains("x".repeat(51)), "回显值仍保留超过 50 字符");
    }

    @Test
    @DisplayName("回显值清除 HTML 标签")
    void stripsHtmlInEcho()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> TableSupport.strictInt("pageNum", "<script>alert(1)</script>", 1));
        assertFalse(e.getMessage().contains("<script>"), "标签未被清除：" + e.getMessage());
        assertTrue(e.getMessage().contains("alert(1)"), "标签内文本不应被吞掉：" + e.getMessage());
    }
}
