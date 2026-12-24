package com.bory.system.number.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;

/**
 * N-209：条件比较的类型归一与组操作符口径。
 * <p>
 * 钉住的核心行为是「同一个值不同写法必须判等」：规则 JSON 里的数字与上下文里的
 * BigDecimal/Long 是不同 Java 类型，落错编码段不报错、只发不合规的号，所以只能靠用例守。
 */
class NumberConditionEvaluatorTest
{
    private final NumberConditionEvaluator evaluator = new NumberConditionEvaluator();

    private Map<String, Object> context(String field, Object value)
    {
        Map<String, Object> context = new HashMap<>();
        context.put(field, value);
        return context;
    }

    private String rule(String operator, String field, String conditionOperator, String valueJson)
    {
        String group = operator == null ? "" : "\"operator\":\"" + operator + "\",";
        return "{" + group + "\"conditions\":[{\"field\":\"" + field
                + "\",\"operator\":\"" + conditionOperator + "\",\"value\":" + valueJson + "}]}";
    }

    @Test
    void integerRuleValueMatchesBigDecimalContext()
    {
        assertTrue(evaluator.matches(rule(null, "amount", "EQ", "1000"),
                context("amount", new BigDecimal("1000.00"))));
    }

    @Test
    void trailingZeroRuleValueMatchesIntegerContext()
    {
        assertTrue(evaluator.matches(rule(null, "amount", "EQ", "1000.00"),
                context("amount", Integer.valueOf(1000))));
    }

    @Test
    void notEqualTreatsSameNumberAsEqual()
    {
        assertFalse(evaluator.matches(rule(null, "amount", "NE", "1000"),
                context("amount", new BigDecimal("1000.000"))));
    }

    @Test
    void inListMatchesBigDecimalContext()
    {
        assertTrue(evaluator.matches(rule(null, "amount", "IN", "[1000,2000]"),
                context("amount", new BigDecimal("2000.00"))));
    }

    @Test
    void notInListExcludesBigDecimalContext()
    {
        assertFalse(evaluator.matches(rule(null, "amount", "NOT_IN", "[1000]"),
                context("amount", new BigDecimal("1000.00"))));
    }

    @Test
    void longIdContextMatchesQuotedRuleValue()
    {
        assertTrue(evaluator.matches(rule(null, "materialId", "EQ", "\"5001\""),
                context("materialId", Long.valueOf(5001L))));
    }

    @Test
    void stringRuleContextKeepsTextComparison()
    {
        assertTrue(evaluator.matches(rule(null, "sourceType", "EQ", "\"a1\""),
                context("sourceType", "A1")));
    }

    @Test
    void leadingZeroCodeStaysDistinctWhenBothSidesAreText()
    {
        assertFalse(evaluator.matches(rule(null, "serial", "EQ", "\"007\""),
                context("serial", "7")));
    }

    @Test
    void localDateContextMatchesIsoRuleText()
    {
        assertTrue(evaluator.matches(rule(null, "businessDate", "EQ", "\"2026-12-24\""),
                context("businessDate", LocalDate.of(2026, 12, 24))));
    }

    @Test
    void numericRuleValueAgainstNonNumericTextDoesNotMatch()
    {
        assertFalse(evaluator.matches(rule(null, "grade", "EQ", "1"),
                context("grade", "A")));
    }

    @Test
    void invalidGroupOperatorFailsLoudInsteadOfSilentAnd()
    {
        ServiceException error = assertThrows(ServiceException.class,
                () -> evaluator.matches(rule("ANY", "amount", "EQ", "1000"), context("amount", Integer.valueOf(1000))));
        assertTrue(error.getMessage().contains("AND"), error.getMessage());
    }

    @Test
    void emptyGroupOperatorStillMeansAnd()
    {
        assertTrue(evaluator.matches(rule(null, "amount", "EQ", "1000"), context("amount", Integer.valueOf(1000))));
        assertFalse(evaluator.matches(rule("", "amount", "EQ", "1000"), context("amount", Integer.valueOf(1001))));
    }

    @Test
    void unknownConditionOperatorFailsLoud()
    {
        assertThrows(ServiceException.class,
                () -> evaluator.matches(rule(null, "amount", "GT", "1000"), context("amount", Integer.valueOf(1000))));
    }

    @Test
    void blankOrEmptyConditionsMatchEverything()
    {
        assertTrue(evaluator.matches(null, context("amount", Integer.valueOf(1))));
        assertTrue(evaluator.matches("", context("amount", Integer.valueOf(1))));
        assertTrue(evaluator.matches("{\"conditions\":[]}", context("amount", Integer.valueOf(1))));
    }

    @Test
    void missingContextFieldDoesNotMatchExceptIsNull()
    {
        assertFalse(evaluator.matches(rule(null, "amount", "EQ", "1000"), new HashMap<>()));
        assertTrue(evaluator.matches(rule(null, "amount", "IS_NULL", "null"), new HashMap<>()));
    }

    @Test
    void orModeNeedsAtLeastOneHit()
    {
        assertFalse(evaluator.matches(rule("OR", "amount", "EQ", "1000"), context("other", "X")));
        assertTrue(evaluator.matches("{\"operator\":\"OR\",\"conditions\":["
                + "{\"field\":\"amount\",\"operator\":\"EQ\",\"value\":1000},"
                + "{\"field\":\"batchNo\",\"operator\":\"EQ\",\"value\":\"B7\"}]}",
                context("batchNo", "B7")));
    }

    @Test
    void validateRejectsTheSameOperatorsMatchesRejects()
    {
        assertThrows(ServiceException.class,
                () -> evaluator.validate(rule("ANY", "amount", "EQ", "1000")));
        assertThrows(ServiceException.class,
                () -> evaluator.validate(rule("AND", "amount", "GT", "1000")));
    }
}
