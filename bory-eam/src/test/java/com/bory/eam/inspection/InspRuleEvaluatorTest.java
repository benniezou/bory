package com.bory.eam.inspection;

import com.bory.common.exception.ServiceException;
import com.bory.eam.inspection.dto.InspRuleInput;
import com.bory.eam.inspection.dto.InspRuleOutcome;
import com.bory.eam.inspection.support.InspRuleEvaluator;
import com.bory.eam.inspection.support.InspSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InspRuleEvaluatorTest {

    private InspRuleEvaluator evaluator;

    @BeforeEach
    void setUp() {
        evaluator = new InspRuleEvaluator(new InspSupport(new ObjectMapper()));
    }

    @Test
    void numberRuleDetectsUpperBoundViolation() {
        String rules = "[{\"ruleCode\":\"R1\",\"ruleName\":\"温度上限\",\"ruleType\":\"NUMBER\","
                + "\"resultLevel\":\"HIGH\",\"ruleExpression\":{\"min\":0,\"max\":100,\"maxInclusive\":true}}]";

        InspRuleOutcome outcome = evaluator.evaluate(rules, new InspRuleInput("100", null, new BigDecimal("100")));
        assertFalse(outcome.isAbnormal());

        InspRuleOutcome hit = evaluator.evaluate(rules, new InspRuleInput(null, null, new BigDecimal("100.5")));
        assertTrue(hit.isAbnormal());
        assertEquals("HIGH", hit.getLevel());
        assertEquals("温度上限", hit.getReason());
    }

    @Test
    void numberRuleHonorsExclusiveUpperBound() {
        String rules = "[{\"ruleName\":\"边界\",\"ruleType\":\"NUMBER\",\"resultLevel\":\"LOW\","
                + "\"ruleExpression\":{\"min\":0,\"max\":10,\"minInclusive\":true,\"maxInclusive\":false}}]";
        InspRuleOutcome outcome = evaluator.evaluate(rules, new InspRuleInput(null, "10", null));
        assertTrue(outcome.isAbnormal());
        assertEquals("LOW", outcome.getLevel());
    }

    @Test
    void optionRuleSupportsAbnormalValuesAndPicksHighestLevel() {
        String rules = "{\"rules\":["
                + "{\"ruleName\":\"低风险选项\",\"ruleType\":\"OPTION\",\"resultLevel\":\"LOW\","
                + "\"ruleExpression\":{\"abnormalValues\":[\"A\"]}},"
                + "{\"ruleName\":\"高风险选项\",\"ruleType\":\"OPTION\",\"resultLevel\":\"HIGH\","
                + "\"ruleExpression\":{\"abnormalValues\":[\"B\"]}},"
                + "{\"ruleName\":\"已禁用\",\"ruleType\":\"OPTION\",\"resultLevel\":\"HIGH\",\"enabled\":false,"
                + "\"ruleExpression\":{\"abnormalValues\":[\"C\"]}}]}";
        InspRuleOutcome outcome = evaluator.evaluate(rules, new InspRuleInput("[\"A\",\"B\",\"C\"]", null, null));
        assertTrue(outcome.isAbnormal());
        assertEquals("HIGH", outcome.getLevel());
        assertTrue(outcome.getReason().contains("低风险选项"));
        assertTrue(outcome.getReason().contains("高风险选项"));
        assertFalse(outcome.getReason().contains("已禁用"));
    }

    @Test
    void optionRuleNormalValuesRejectsValueOutsideWhitelist() {
        String rules = "[{\"ruleName\":\"白名单\",\"ruleType\":\"OPTION\",\"resultLevel\":\"MEDIUM\","
                + "\"ruleExpression\":{\"normalValues\":[\"OK\",\"GOOD\"]}}]";
        InspRuleOutcome ok = evaluator.evaluate(rules, new InspRuleInput("\"ok\"", null, null));
        assertFalse(ok.isAbnormal());

        InspRuleOutcome bad = evaluator.evaluate(rules, new InspRuleInput(null, "BAD", null));
        assertTrue(bad.isAbnormal());
        assertEquals("MEDIUM", bad.getLevel());
    }

    @Test
    void expressionRuleSupportsNumericAndStringOperators() {
        String gt = "[{\"ruleName\":\"超压\",\"ruleType\":\"EXPRESSION\",\"resultLevel\":\"HIGH\","
                + "\"ruleExpression\":{\"operator\":\"GT\",\"value\":10}}]";
        assertTrue(evaluator.evaluate(gt, new InspRuleInput(null, null, new BigDecimal("10.1"))).isAbnormal());
        assertFalse(evaluator.evaluate(gt, new InspRuleInput(null, null, new BigDecimal("10"))).isAbnormal());

        String eq = "[{\"ruleName\":\"状态异常\",\"ruleType\":\"EXPRESSION\",\"resultLevel\":\"LOW\","
                + "\"ruleExpression\":{\"operator\":\"EQ\",\"value\":\"STOPPED\"}}]";
        assertTrue(evaluator.evaluate(eq, new InspRuleInput("\"stopped\"", null, null)).isAbnormal());
    }

    @Test
    void expressionRuleRejectsUnsupportedOperator() {
        String rules = "[{\"ruleType\":\"EXPRESSION\",\"ruleExpression\":{\"operator\":\"DROP TABLE\",\"value\":1}}]";
        ServiceException ex = assertThrows(ServiceException.class,
                () -> evaluator.evaluate(rules, new InspRuleInput(null, null, new BigDecimal("1"))));
        assertEquals("不支持的规则操作符：DROP TABLE", ex.getMessage());
    }

    @Test
    void numberRuleRequiresNumericResult() {
        String rules = "[{\"ruleType\":\"NUMBER\",\"ruleExpression\":{\"min\":0}}]";
        ServiceException ex = assertThrows(ServiceException.class,
                () -> evaluator.evaluate(rules, new InspRuleInput(null, "abc", null)));
        assertEquals("数值型规则缺少有效数值结果", ex.getMessage());
    }

    @Test
    void emptyOrMalformedSnapshotHandled() {
        InspRuleOutcome empty = evaluator.evaluate(" ", new InspRuleInput(null, "x", null));
        assertFalse(empty.isAbnormal());
        assertNull(empty.getLevel());
        assertThrows(ServiceException.class, () -> evaluator.evaluate("{bad", new InspRuleInput(null, "x", null)));
    }
}
