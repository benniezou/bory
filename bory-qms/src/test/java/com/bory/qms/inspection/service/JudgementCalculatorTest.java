package com.bory.qms.inspection.service;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.bory.qms.constant.QualityStatus;
import com.bory.qms.inspection.domain.InspectionTaskItem;
import com.bory.qms.inspection.domain.dto.ResultEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
    private static InspectionTaskItem item(String judgementType)
    {
        InspectionTaskItem item = new InspectionTaskItem();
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
        InspectionTaskItem item = item(QualityStatus.JudgementType.RANGE);
        item.setLowerLimit(new BigDecimal("10"));
        item.setUpperLimit(new BigDecimal("20"));
        assertEquals(QualityStatus.Judgement.PASS,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("10"), null, null)));
        assertEquals(QualityStatus.Judgement.PASS,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("20"), null, null)));
        assertEquals(QualityStatus.Judgement.FAIL,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("20.01"), null, null)));
        assertEquals(QualityStatus.Judgement.FAIL,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("9.99"), null, null)));
        assertEquals(QualityStatus.Judgement.PENDING,
                JudgementCalculator.autoJudge(item, entry(null, null, null)));
    }

    @Test
    void exactValue()
    {
        InspectionTaskItem item = item(QualityStatus.JudgementType.EXACT);
        item.setTargetValue(new BigDecimal("5.00"));
        assertEquals(QualityStatus.Judgement.PASS,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("5"), null, null)));
        assertEquals(QualityStatus.Judgement.FAIL,
                JudgementCalculator.autoJudge(item, entry(new BigDecimal("5.1"), null, null)));
    }

    @Test
    void optionsWithQualifiedFlag()
    {
        InspectionTaskItem item = item(QualityStatus.JudgementType.OPTIONS);
        item.setOptionValuesJson("[{\"value\":\"OK\",\"label\":\"合格\",\"pass\":true},"
                + "{\"value\":\"NG\",\"label\":\"不合格\",\"pass\":false}]");
        assertEquals(QualityStatus.Judgement.PASS,
                JudgementCalculator.autoJudge(item, entry(null, "OK", null)));
        assertEquals(QualityStatus.Judgement.FAIL,
                JudgementCalculator.autoJudge(item, entry(null, "NG", null)));
        assertEquals(QualityStatus.Judgement.PENDING,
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

    /** N-212：根因必须带出来，否则线上只剩一句「选项配置不是合法 JSON」，无法区分语法错与类型不匹配 */
    @Test
    void invalidOptionJsonKeepsRootCause()
    {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JudgementCalculator.judgeOption("not-json", "OK"));
        assertNotNull(e.getCause(), "包装异常要保留原 JSONException");
    }

    /** N-212：配置项写成非对象（[1,2]）时报错要指到具体第几项，不能是 fastjson 的转换异常裸逃 */
    @Test
    void nonObjectOptionElementPointsAtTheOffendingItem()
    {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JudgementCalculator.judgeOption("[1,2]", "OK"));
        assertTrue(e.getMessage().contains("第 1 项"), e.getMessage());
    }

    /** 配置为空的文案是「缺少」而不是「非法」，两者在排查时指向不同的修法（补配置 vs 改格式） */
    @Test
    void blankOptionConfigIsReportedAsMissingNotInvalid()
    {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JudgementCalculator.judgeOption("", "OK"));
        assertTrue(e.getMessage().contains("缺少选项配置"), e.getMessage());
    }

    @Test
    void booleanJudgement()
    {
        InspectionTaskItem item = item(QualityStatus.JudgementType.BOOLEAN);
        assertEquals(QualityStatus.Judgement.PASS,
                JudgementCalculator.autoJudge(item, entry(null, null, 1)));
        assertEquals(QualityStatus.Judgement.FAIL,
                JudgementCalculator.autoJudge(item, entry(null, null, 0)));
        assertEquals(QualityStatus.Judgement.PENDING,
                JudgementCalculator.autoJudge(item, entry(null, null, null)));
    }

    /** N-212：pass 写成非布尔（"是"/"1"）时 fastjson2 会静默转成 false，判定结果错但不报错 */
    @Test
    void nonBooleanPassFlagIsRejectedInsteadOfSilentlyFailed()
    {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JudgementCalculator.judgeOption("[{\"value\":\"OK\",\"pass\":\"是\"}]", "OK"));
        assertTrue(e.getMessage().contains("合格标识"), e.getMessage());
    }

    @Test
    void textAndManualArePending()
    {
        assertEquals(QualityStatus.Judgement.PENDING,
                JudgementCalculator.autoJudge(item(QualityStatus.JudgementType.TEXT), entry(null, null, null)));
        assertEquals(QualityStatus.Judgement.PENDING,
                JudgementCalculator.autoJudge(item(QualityStatus.JudgementType.MANUAL), entry(null, null, null)));
    }
}
