package com.bory.fms.gl.support;

import java.math.BigDecimal;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bory.fms.support.AmountUtils;
/**
 * 模板取数表达式求值：优先级/括号/一元负号/变量/小数/除法，以及非法输入必须拒绝。
 */
class SafeAmountExpressionTest
{
    @Test
    void evaluatesPrecedenceAndParentheses()
    {
        assertAmount("7.000000", SafeAmountExpression.evaluate("1 + 2 * 3", Map.of()));
        assertAmount("9.000000", SafeAmountExpression.evaluate("(1 + 2) * 3", Map.of()));
        assertAmount("7.000000", SafeAmountExpression.evaluate("10 - 6 / 2", Map.of()));
    }

    @Test
    void evaluatesUnaryMinus()
    {
        assertAmount("-3.000000", SafeAmountExpression.evaluate("-5 + 2", Map.of()));
        assertAmount("-6.000000", SafeAmountExpression.evaluate("2 * -3", Map.of()));
        assertAmount("-5.000000", SafeAmountExpression.evaluate("-(2 + 3)", Map.of()));
        assertAmount("5.000000", SafeAmountExpression.evaluate("--5", Map.of()));
    }

    @Test
    void evaluatesDecimalsAndDivision()
    {
        assertAmount("24.680000", SafeAmountExpression.evaluate("12.34 * 2", Map.of()));
        assertAmount("2.500000", SafeAmountExpression.evaluate("10 / 4", Map.of()));
        // 除不尽时先按 12 位中间精度计算，再收敛到 6 位（HALF_UP）
        assertAmount("3.333333", SafeAmountExpression.evaluate("10 / 3", Map.of()));
    }

    @Test
    void resolvesVariablesAndWhitespace()
    {
        Map<String, BigDecimal> variables = Map.of(
                "amount", new BigDecimal("100"),
                "taxRate", new BigDecimal("0.13"));
        assertAmount("13.000000", SafeAmountExpression.evaluate(" amount * taxRate ", variables));
        assertAmount("87.000000", SafeAmountExpression.evaluate("amount - amount * taxRate", variables));
    }

    @Test
    void rejectsUnknownVariable()
    {
        ServiceException exception = assertThrows(ServiceException.class,
                () -> SafeAmountExpression.evaluate("amount + missing", Map.of("amount", BigDecimal.ONE)));
        assertTrue(exception.getMessage().contains("未知变量"));
        assertTrue(exception.getMessage().contains("missing"));
    }

    @Test
    void rejectsDivisionByZero()
    {
        ServiceException exception = assertThrows(ServiceException.class,
                () -> SafeAmountExpression.evaluate("10 / (amount - amount)", Map.of("amount", BigDecimal.TEN)));
        assertTrue(exception.getMessage().contains("除以零"));
    }

    @Test
    void rejectsIllegalCharacter()
    {
        ServiceException exception = assertThrows(ServiceException.class,
                () -> SafeAmountExpression.evaluate("1 + $2", Map.of()));
        assertTrue(exception.getMessage().contains("非法"));
    }

    @Test
    void rejectsTrailingGarbage()
    {
        ServiceException exception = assertThrows(ServiceException.class,
                () -> SafeAmountExpression.evaluate("1 2", Map.of()));
        assertTrue(exception.getMessage().contains("无法识别的内容"));
    }

    @Test
    void rejectsUnbalancedParenthesis()
    {
        ServiceException exception = assertThrows(ServiceException.class,
                () -> SafeAmountExpression.evaluate("(1 + 2", Map.of()));
        assertTrue(exception.getMessage().contains("括号不匹配"));
    }

    @Test
    void rejectsEmptyExpression()
    {
        ServiceException exception = assertThrows(ServiceException.class,
                () -> SafeAmountExpression.evaluate("   ", Map.of()));
        assertTrue(exception.getMessage().contains("不能为空"));
    }

    private void assertAmount(String expected, BigDecimal actual)
    {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "金额不相等");
        assertEquals(6, actual.scale(), "结果必须按 AmountUtils 口径保留 6 位小数");
    }
}
