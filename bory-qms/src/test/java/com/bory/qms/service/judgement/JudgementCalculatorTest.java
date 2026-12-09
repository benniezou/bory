package com.bory.qms.service.judgement;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmInspectionTaskItem;
import com.bory.qms.domain.dto.QmsDtos.ResultEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 单项自动判定纯逻辑单测
 *
 * @author bory
 * @date 2026-12-09
 */
class JudgementCalculatorTest
{
    private static QmInspectionTaskItem item(String judgementType)
    {
        QmInspectionTaskItem item = new QmInspectionTaskItem();
        item.setItemCodeSnapshot("ITEM-1");
        item.setJudgementType(judgementType);
        return item;
    }

    private static ResultEntry entry(BigDecimal numeric, String option, Integer bool)
    {
        ResultEntry entry = new ResultEntry();
        entry.setResultNumeric(numeric);
        entry.setResultOption(option);
        entry.setResultBoolean(bool);
        return entry;
    }

    @Test
    void rangeInclusiveBounds()
    {
        QmInspectionTaskItem item = item(QmsStatus.JudgementType.RANGE);
        item.setLowerLimit(new BigDecimal("10"));
        item.setUpperLimit(new BigDecimal("20"));
        assertEquals(QmsStatus.Judgement.PASS,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("10"), null, null)));
        assertEquals(QmsStatus.Judgement.PASS,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("20"), null, null)));
        assertEquals(QmsStatus.Judgement.FAIL,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("20.01"), null, null)));
        assertEquals(QmsStatus.Judgement.FAIL,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("9.99"), null, null)));
        assertEquals(QmsStatus.Judgement.PENDING,
                JudgementCalculator.autoJudge(item, entry(null, null, null)));
    }

    @Test
    void exactValue()
    {
        QmInspectionTaskItem item = item(QmsStatus.JudgementType.EXACT);
        item.setTargetValue(new BigDecimal("5.00"));
        assertEquals(QmsStatus.Judgement.PASS,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("5"), null, null)));
        assertEquals(QmsStatus.Judgement.FAIL,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("5.1"), null, null)));
    }

    @Test
    void optionsWithQualifiedFlag()
    {
        QmInspectionTaskItem item = item(QmsStatus.JudgementType.OPTIONS);
        item.setOptionValuesJson("[{\"value\":\"OK\",\"label\":\"合格\",\"pass\":true},"
                + "{\"value\":\"NG\",\"label\":\"不合格\",\"pass\":false}]");
        assertEquals(QmsStatus.Judgement.PASS,
                JudgementCalculator.autoJudge(item, entry(null, "OK", null)));
        assertEquals(QmsStatus.Judgement.FAIL,
                JudgementCalculator.autoJudge(item, entry(null, "NG", null)));
        assertEquals(QmsStatus.Judgement.PENDING,
                JudgementCalculator.autoJudge(item, entry(null, null, null)));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JudgementCalculator.autoJudge(item, entry(null, "UNKNOWN", null)));
        assertTrue(e.getMessage().contains("不在允许清单"));
    }

    @Test
    void optionWithoutPassFlagFails()
    {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JudgementCalculator.judgeOption("[{\"value\":\"OK\"}]", "OK"));
        assertTrue(e.getMessage().contains("合格标识"));
    }

    @Test
    void invalidOptionJsonFails()
    {
        assertThrows(IllegalArgumentException.class,
                () -> JudgementCalculator.judgeOption("not-json", "OK"));
    }

    @Test
    void booleanJudgement()
    {
        QmInspectionTaskItem item = item(QmsStatus.JudgementType.BOOLEAN);
        assertEquals(QmsStatus.Judgement.PASS,
                JudgementCalculator.autoJudge(item, entry(null, null, 1)));
        assertEquals(QmsStatus.Judgement.FAIL,
                JudgementCalculator.autoJudge(item, entry(null, null, 0)));
        assertEquals(QmsStatus.Judgement.PENDING,
                JudgementCalculator.autoJudge(item, entry(null, null, null)));
    }

    @Test
    void textAndManualArePending()
    {
        assertEquals(QmsStatus.Judgement.PENDING,
                JudgementCalculator.autoJudge(item(QmsStatus.JudgementType.TEXT), entry(null, null, null)));
        assertEquals(QmsStatus.Judgement.PENDING,
                JudgementCalculator.autoJudge(item(QmsStatus.JudgementType.MANUAL), entry(null, null, null)));
    }
}
