package com.bory.qms.service.sampling;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmSamplingRule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 抽样计算纯逻辑单测
 *
 * @author bory
 * @date 2026-12-09
 */
class SamplingCalculatorTest
{
    private static QmSamplingRule rule(String ruleNo, String min, String max, String mode,
            String value, int minSample, Integer maxSample, int ac, int re)
    {
        QmSamplingRule rule = new QmSamplingRule();
        rule.setRuleNo(ruleNo);
        rule.setLotQtyMin(min == null ? null : new BigDecimal(min));
        rule.setLotQtyMax(max == null ? null : new BigDecimal(max));
        rule.setSampleSizeMode(mode);
        rule.setSampleSizeValue(value == null ? null : new BigDecimal(value));
        rule.setMinSampleQty(minSample);
        rule.setMaxSampleQty(maxSample);
        rule.setAcceptQty(ac);
        rule.setRejectQty(re);
        return rule;
    }

    @Test
    void fixedModeMatchesIntervalBoundaries()
    {
        List<QmSamplingRule> rules = Arrays.asList(
                rule("R1", "1", "100", QmsStatus.SamplingMode.FIXED, "5", 1, null, 0, 1),
                rule("R2", "101", null, QmsStatus.SamplingMode.FIXED, "8", 1, null, 0, 1));
        SamplingCalculator.validateRuleSet(rules);

        assertEquals(1, SamplingCalculator.calculate(rules, new BigDecimal("1")).sampleQty());
        assertEquals(5, SamplingCalculator.calculate(rules, new BigDecimal("100")).sampleQty());
        assertEquals(8, SamplingCalculator.calculate(rules, new BigDecimal("101")).sampleQty());
        assertEquals("R2", SamplingCalculator.calculate(rules, new BigDecimal("99999")).rule().getRuleNo());
    }

    @Test
    void percentModeCeilsAndClamps()
    {
        List<QmSamplingRule> rules = List.of(
                rule("P1", "1", null, QmsStatus.SamplingMode.PERCENT, "10", 5, 80, 1, 2));
        assertEquals(11, SamplingCalculator.calculate(rules, new BigDecimal("101")).sampleQty());
        assertEquals(80, SamplingCalculator.calculate(rules, new BigDecimal("900")).sampleQty());
        assertEquals(5, SamplingCalculator.calculate(rules, new BigDecimal("20")).sampleQty());
    }

    @Test
    void fullModeUsesCeilOfLot()
    {
        List<QmSamplingRule> rules = List.of(
                rule("F1", "1", null, QmsStatus.SamplingMode.FULL, null, 1, null, 0, 1));
        assertEquals(38, SamplingCalculator.calculate(rules, new BigDecimal("37.5")).sampleQty());
    }

    @Test
    void sampleNeverExceedsLot()
    {
        List<QmSamplingRule> rules = List.of(
                rule("F1", "1", null, QmsStatus.SamplingMode.FIXED, "50", 1, null, 0, 1));
        assertEquals(3, SamplingCalculator.calculate(rules, new BigDecimal("3")).sampleQty());
    }

    @Test
    void missingRuleFailsLoudly()
    {
        List<QmSamplingRule> rules = List.of(
                rule("R1", "1", "100", QmsStatus.SamplingMode.FIXED, "5", 1, null, 0, 1));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> SamplingCalculator.calculate(rules, new BigDecimal("101")));
        assertTrue(e.getMessage().contains("未找到"));
    }

    @Test
    void emptyRuleSetFails()
    {
        assertThrows(IllegalArgumentException.class, () -> SamplingCalculator.validateRuleSet(List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> SamplingCalculator.calculate(List.of(), BigDecimal.TEN));
    }

    @Test
    void overlappingIntervalsRejected()
    {
        List<QmSamplingRule> rules = Arrays.asList(
                rule("R1", "1", "100", QmsStatus.SamplingMode.FIXED, "5", 1, null, 0, 1),
                rule("R2", "100", "200", QmsStatus.SamplingMode.FIXED, "8", 1, null, 0, 1));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> SamplingCalculator.validateRuleSet(rules));
        assertTrue(e.getMessage().contains("重叠"));
    }

    @Test
    void unboundedRuleMustBeLast()
    {
        List<QmSamplingRule> rules = Arrays.asList(
                rule("R1", "1", null, QmsStatus.SamplingMode.FIXED, "5", 1, null, 0, 1),
                rule("R2", "101", "200", QmsStatus.SamplingMode.FIXED, "8", 1, null, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> SamplingCalculator.validateRuleSet(rules));
    }

    @Test
    void rejectMustExceedAccept()
    {
        List<QmSamplingRule> rules = List.of(
                rule("R1", "1", null, QmsStatus.SamplingMode.FIXED, "5", 1, null, 1, 1));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> SamplingCalculator.validateRuleSet(rules));
        assertTrue(e.getMessage().contains("Re"));
    }

    @Test
    void percentOutOfRangeRejected()
    {
        List<QmSamplingRule> high = List.of(
                rule("R1", "1", null, QmsStatus.SamplingMode.PERCENT, "120", 1, null, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> SamplingCalculator.validateRuleSet(high));
        List<QmSamplingRule> zero = List.of(
                rule("R1", "1", null, QmsStatus.SamplingMode.PERCENT, "0", 1, null, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> SamplingCalculator.validateRuleSet(zero));
    }

    @Test
    void negativeLotRejected()
    {
        List<QmSamplingRule> rules = List.of(
                rule("R1", "0", null, QmsStatus.SamplingMode.FULL, null, 1, null, 0, 1));
        assertThrows(IllegalArgumentException.class,
                () -> SamplingCalculator.calculate(rules, new BigDecimal("-1")));
    }
}
