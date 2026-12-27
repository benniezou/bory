package com.bory.mes.production.service.esop;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.bory.mes.production.domain.MesEsopApplicability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 逐维结构化判定守卫（ESOP dimensionResults 透出）：12 维全量入册、三值口径、
 * 未知≠通配（§7.2）与软维度缺值说明，结构化 judges 与旧 map 口径一致。
 */
class EsopRuleEvaluatorDimensionGuardTest
{
    private final EsopRuleEvaluator evaluator = new EsopRuleEvaluator();

    private static MesEsopApplicability baseRule()
    {
        MesEsopApplicability r = new MesEsopApplicability();
        r.setId(1L);
        r.setApplicabilityCode("ESOP-RULE-1");
        r.setVersionSeq(1);
        r.setSopId(11L);
        r.setProductId(7L);
        r.setProductMatchMode(EsopConstants.MODE_EXACT);
        r.setOperationSeq(10);
        r.setOperationMatchMode(EsopConstants.MODE_EXACT);
        r.setProductSeriesMatchMode(EsopConstants.MODE_ANY);
        r.setProductCategoryMatchMode(EsopConstants.MODE_ANY);
        r.setBomMatchMode(EsopConstants.MODE_ANY);
        r.setRoutingMatchMode(EsopConstants.MODE_ANY);
        r.setEquipmentTypeMatchMode(EsopConstants.MODE_ANY);
        r.setEquipmentMatchMode(EsopConstants.MODE_ANY);
        r.setMoldTypeMatchMode(EsopConstants.MODE_ANY);
        r.setMoldMatchMode(EsopConstants.MODE_ANY);
        r.setWorkstationMatchMode(EsopConstants.MODE_ANY);
        return r;
    }

    private static EsopMatchContext baseCtx()
    {
        EsopMatchContext ctx = new EsopMatchContext();
        ctx.setProductId(7L);
        ctx.setOperationSeq(10);
        return ctx;
    }

    private static EsopRuleEvaluator.DimensionJudge judgeOf(
            List<EsopRuleEvaluator.DimensionJudge> judges, String dimension)
    {
        return judges.stream().filter(j -> j.getDimension().equals(dimension)).findFirst().orElse(null);
    }

    @Test
    void everyEvaluatedRuleCarriesTwelveStructuredJudges()
    {
        EsopRuleEvaluator.RuleEvaluation ev = evaluator.evaluate(baseRule(), baseCtx());
        List<EsopRuleEvaluator.DimensionJudge> judges = ev.getDimensionJudges();
        assertEquals(12, judges.size());
        EsopRuleEvaluator.DimensionJudge product = judgeOf(judges, "product");
        assertNotNull(product);
        assertEquals("7", product.getInputValue());
        assertEquals("7", product.getRuleValue());
        assertEquals(EsopConstants.MODE_EXACT, product.getMatchMode());
        assertEquals(EsopConstants.DIM_MATCH, product.getMatchState());
        assertNotNull(product.getNote());
        // 结构化 judges 与旧 map 口径完全一致（matchReason 文本回落不受影响）
        Map<String, String> dims = ev.getDimensionResults();
        for (EsopRuleEvaluator.DimensionJudge j : judges)
        {
            assertEquals(j.getMatchState(), dims.get(j.getDimension()));
        }
    }

    @Test
    void softDimensionMissingInputStaysNotRequiredWithExplanation()
    {
        MesEsopApplicability rule = baseRule();
        rule.setEquipmentTypeMatchMode(EsopConstants.MODE_EXACT);
        rule.setEquipmentTypeCode("CNC-A");
        // 上下文缺设备类型：软维度缺值 NOT_REQUIRED 通过（F1-3），但说明必须写明"不得视作通配命中"
        EsopRuleEvaluator.RuleEvaluation ev = evaluator.evaluate(rule, baseCtx());
        assertTrue(ev.isHit());
        EsopRuleEvaluator.DimensionJudge et = judgeOf(ev.getDimensionJudges(), "equipmentType");
        assertEquals(EsopConstants.DIM_NOT_REQUIRED, et.getMatchState());
        assertEquals(EsopConstants.MODE_EXACT, et.getMatchMode());
        assertNull(et.getInputValue());
        assertEquals("CNC-A", et.getRuleValue());
        assertTrue(et.getNote().contains("不得视作通配命中"));
    }

    @Test
    void hardMismatchProducesNoMatchJudgeAndReject()
    {
        EsopMatchContext ctx = baseCtx();
        ctx.setProductId(8L);
        EsopRuleEvaluator.RuleEvaluation ev = evaluator.evaluate(baseRule(), ctx);
        assertFalse(ev.isHit());
        EsopRuleEvaluator.DimensionJudge product = judgeOf(ev.getDimensionJudges(), "product");
        assertEquals(EsopConstants.DIM_NO_MATCH, product.getMatchState());
        assertEquals("8", product.getInputValue());
        assertEquals("7", product.getRuleValue());
        assertTrue(ev.getRejectedDimensions().contains("product"));
    }

    @Test
    void disabledDimensionMisconfiguredExactJudgedAsNoMatch()
    {
        MesEsopApplicability rule = baseRule();
        rule.setProductSeriesMatchMode(EsopConstants.MODE_EXACT);
        rule.setProductSeriesId(3L);
        EsopRuleEvaluator.RuleEvaluation ev = evaluator.evaluate(rule, baseCtx());
        EsopRuleEvaluator.DimensionJudge series = judgeOf(ev.getDimensionJudges(), "productSeries");
        assertEquals(EsopConstants.DIM_NO_MATCH, series.getMatchState());
        assertTrue(series.getNote().contains("未知≠通配"));
    }

    @Test
    void fallbackPseudoEvaluationCarriesNoJudges()
    {
        EsopRuleEvaluator.RuleEvaluation ev = EsopRuleEvaluator.RuleEvaluation.fallbackEvaluation();
        assertTrue(ev.getDimensionJudges().isEmpty());
        assertTrue(ev.getDimensionResults().isEmpty());
    }

    @Test
    void operationAnchorJudgeShowsSeqAndName()
    {
        MesEsopApplicability rule = baseRule();
        rule.setOperationSeq(null);
        rule.setOperationName("  粗铣  ");
        EsopMatchContext ctx = baseCtx();
        ctx.setOperationSeq(null);
        ctx.setOperationName("粗铣");
        EsopRuleEvaluator.RuleEvaluation ev = evaluator.evaluate(rule, ctx);
        EsopRuleEvaluator.DimensionJudge op = judgeOf(ev.getDimensionJudges(), "operation");
        assertEquals(EsopConstants.DIM_MATCH, op.getMatchState());
        assertEquals("粗铣", op.getInputValue());
        assertEquals("粗铣", op.getRuleValue());
    }
}
