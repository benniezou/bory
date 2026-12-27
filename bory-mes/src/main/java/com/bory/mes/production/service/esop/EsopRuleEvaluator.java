package com.bory.mes.production.service.esop;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.bory.mes.production.domain.MesEsopApplicability;

/**
 * 统一维度判定引擎（§8.1 步骤5 SopMatchEngine 的维度层 + §8.5 分维判定）。
 * <p>
 * 每个启用维度独立输出 MATCH / NO_MATCH / NOT_REQUIRED 三值；任一维度 NO_MATCH 整条规则出局。
 * 未知≠通配（§7.2）：上下文缺值时规则该维度为 EXACT 不得按命中处理；
 * 但「缺失上下文不判不完整」的软维度（BOM M03、设备/模具 F1-3、工位 M05）缺值按 NOT_REQUIRED 通过。
 * 工序一期走 seq + 归一化名称文本锚点（PM-68F §三）；设备按 equipment_code、模具按 mold_type_code
 * 判定（Q9 采用值），具体模具 ID 二期。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Component
public class EsopRuleEvaluator
{
    /** 单维度结构化判定（透出为 DimensionResultVO，并随 evaluation 段进 rule_snapshot 持久化） */
    public static final class DimensionJudge
    {
        private final String dimension;
        private final String inputValue;
        private final String ruleValue;
        private final String matchMode;
        private final String matchState;
        private final String note;

        public DimensionJudge(String dimension, String inputValue, String ruleValue,
                String matchMode, String matchState, String note)
        {
            this.dimension = dimension;
            this.inputValue = inputValue;
            this.ruleValue = ruleValue;
            this.matchMode = matchMode;
            this.matchState = matchState;
            this.note = note;
        }

        public String getDimension() { return dimension; }
        public String getInputValue() { return inputValue; }
        public String getRuleValue() { return ruleValue; }
        public String getMatchMode() { return matchMode; }
        public String getMatchState() { return matchState; }
        public String getNote() { return note; }
    }

    /** 单条规则对上下文的判定结果 */
    public static final class RuleEvaluation
    {
        private final boolean hit;
        private final int exactMatchCount;
        private final Map<String, String> dimensionResults;
        private final List<String> rejectedDimensions;
        private final List<DimensionJudge> dimensionJudges;

        RuleEvaluation(boolean hit, int exactMatchCount, Map<String, String> dimensionResults,
                List<String> rejectedDimensions)
        {
            this(hit, exactMatchCount, dimensionResults, rejectedDimensions, List.of());
        }

        RuleEvaluation(boolean hit, int exactMatchCount, Map<String, String> dimensionResults,
                List<String> rejectedDimensions, List<DimensionJudge> dimensionJudges)
        {
            this.hit = hit;
            this.exactMatchCount = exactMatchCount;
            this.dimensionResults = dimensionResults;
            this.rejectedDimensions = rejectedDimensions;
            this.dimensionJudges = dimensionJudges;
        }

        /** 首日兜底伪评估（G02②）：不产生精确命中分，仅标记命中供 resolver 消费 */
        public static RuleEvaluation fallbackEvaluation()
        {
            return new RuleEvaluation(true, 0, java.util.Collections.emptyMap(), java.util.Collections.emptyList());
        }

        public boolean isHit() { return hit; }
        public int getExactMatchCount() { return exactMatchCount; }
        /** 维度名 → MATCH/NO_MATCH/NOT_REQUIRED（§8.5 逐维解释，进 matchReason） */
        public Map<String, String> getDimensionResults() { return dimensionResults; }
        public List<String> getRejectedDimensions() { return rejectedDimensions; }
        /** 逐维结构化判定（含输入值/规则值/匹配方式/说明；兜底伪评估为空） */
        public List<DimensionJudge> getDimensionJudges() { return dimensionJudges; }

        /** 解释指标：精确命中维度数×10，仅作展示不作跨 SOP 竞争分（M09） */
        public BigDecimal getSpecificityScore()
        {
            return BigDecimal.valueOf(exactMatchCount * 10L).setScale(2, java.math.RoundingMode.HALF_UP);
        }
    }

    /**
     * 硬条件 C={s | P∧O∧R∧T}（§7.1）：产品∧工序∧路线(一期恒真)∧时间，
     * 外加设备类型/指定设备/模具类型/工位/BOM 五个软维度的分判定。
     */
    public RuleEvaluation evaluate(MesEsopApplicability rule, EsopMatchContext ctx)
    {
        Map<String, String> dims = new LinkedHashMap<>();
        List<DimensionJudge> judges = new ArrayList<>();
        List<String> rejects = new ArrayList<>();
        int exactHits = 0;

        // 维度1 产品（必需）
        String productVerdict = judgeRequiredEquals(rule.getProductMatchMode(),
                ctx.getProductId() == null ? null : String.valueOf(ctx.getProductId()),
                rule.getProductId() == null ? null : String.valueOf(rule.getProductId()));
        exactHits += accumulate(productVerdict, rule.getProductMatchMode(), rejects, "product");
        record(judges, dims, "product",
                ctx.getProductId() == null ? null : String.valueOf(ctx.getProductId()),
                rule.getProductId() == null ? null : String.valueOf(rule.getProductId()),
                rule.getProductMatchMode(), productVerdict);

        // 维度2/3 系列/类别：一期不启用（列预留灰显）。ANY 恒过；误配 EXACT 防御性出局。
        String seriesVerdict = judgeDisabledDimension(rule.getProductSeriesMatchMode());
        exactHits += accumulate(seriesVerdict, rule.getProductSeriesMatchMode(), rejects, "productSeries");
        record(judges, dims, "productSeries", null,
                rule.getProductSeriesId() == null ? null : String.valueOf(rule.getProductSeriesId()),
                rule.getProductSeriesMatchMode(), seriesVerdict);
        String categoryVerdict = judgeDisabledDimension(rule.getProductCategoryMatchMode());
        exactHits += accumulate(categoryVerdict, rule.getProductCategoryMatchMode(), rejects, "productCategory");
        record(judges, dims, "productCategory", null,
                rule.getProductCategoryId() == null ? null : String.valueOf(rule.getProductCategoryId()),
                rule.getProductCategoryMatchMode(), categoryVerdict);

        // 维度4 工序：一期文本锚点 seq+name（归一化后任一相等即 EXACT 命中）
        String opVerdict = judgeOperation(rule, ctx);
        exactHits += accumulate(opVerdict, rule.getOperationMatchMode(), rejects, "operation");
        record(judges, dims, "operation", operationAnchor(ctx.getOperationSeq(), ctx.getOperationName()),
                operationAnchor(rule.getOperationSeq(), rule.getOperationName()),
                rule.getOperationMatchMode(), opVerdict);

        // 维度5 BOM：上下文缺失按 ANY 处理不判不完整（M03）
        String bomVerdict;
        if (!EsopConstants.MODE_EXACT.equals(rule.getBomMatchMode()))
        {
            bomVerdict = EsopConstants.DIM_NOT_REQUIRED;
        }
        else if (isBlank(ctx.getBomVersion()))
        {
            bomVerdict = EsopConstants.DIM_NOT_REQUIRED;
        }
        else
        {
            bomVerdict = Objects.equals(ctx.getBomVersion(), rule.getBomVersion())
                    ? EsopConstants.DIM_MATCH : EsopConstants.DIM_NO_MATCH;
        }
        exactHits += accumulate(bomVerdict, rule.getBomMatchMode(), rejects, "bom");
        record(judges, dims, "bom", ctx.getBomVersion(), rule.getBomVersion(),
                rule.getBomMatchMode(), bomVerdict);

        // 维度6/7 路线：一期恒 ANY（Y04 置灰、恒空列，CHECK 兜底），R(s) 恒真
        record(judges, dims, "routing", null, null, EsopConstants.MODE_ANY, EsopConstants.DIM_NOT_REQUIRED);
        record(judges, dims, "routingVersion", null, null, EsopConstants.MODE_ANY, EsopConstants.DIM_NOT_REQUIRED);

        // 维度8 设备类型 / 维度9 指定设备：声明 EXACT 才参与；上下文缺值→NOT_REQUIRED（F1-3，不得把未知当通配）
        String etVerdict = judgeCodeDimension(rule.getEquipmentTypeMatchMode(), ctx.getEquipmentTypeCode(),
                rule.getEquipmentTypeCode());
        exactHits += accumulate(etVerdict, rule.getEquipmentTypeMatchMode(), rejects, "equipmentType");
        record(judges, dims, "equipmentType", ctx.getEquipmentTypeCode(), rule.getEquipmentTypeCode(),
                rule.getEquipmentTypeMatchMode(), etVerdict);
        String eqVerdict = judgeCodeDimension(rule.getEquipmentMatchMode(), ctx.getEquipmentCode(),
                rule.getEquipmentCode());
        exactHits += accumulate(eqVerdict, rule.getEquipmentMatchMode(), rejects, "equipment");
        record(judges, dims, "equipment", ctx.getEquipmentCode(), rule.getEquipmentCode(),
                rule.getEquipmentMatchMode(), eqVerdict);

        // 维度10 模具类型（Q9 一期按类型判定）
        String mtVerdict = judgeCodeDimension(rule.getMoldTypeMatchMode(), ctx.getMoldTypeCode(),
                rule.getMoldTypeCode());
        exactHits += accumulate(mtVerdict, rule.getMoldTypeMatchMode(), rejects, "moldType");
        record(judges, dims, "moldType", ctx.getMoldTypeCode(), rule.getMoldTypeCode(),
                rule.getMoldTypeMatchMode(), mtVerdict);

        // 维度11 指定模具：一期置灰（Q9 采用值），误配 EXACT 防御性出局
        String moldVerdict = judgeDisabledDimension(rule.getMoldMatchMode());
        exactHits += accumulate(moldVerdict, rule.getMoldMatchMode(), rejects, "mold");
        record(judges, dims, "mold", ctx.getMoldId() == null ? null : String.valueOf(ctx.getMoldId()),
                rule.getMoldId() == null ? null : String.valueOf(rule.getMoldId()),
                rule.getMoldMatchMode(), moldVerdict);

        // 维度12 工位：缺失按 ANY 处理不判不完整（M05）
        String wsVerdict;
        if (!EsopConstants.MODE_EXACT.equals(rule.getWorkstationMatchMode()))
        {
            wsVerdict = EsopConstants.DIM_NOT_REQUIRED;
        }
        else if (ctx.getWorkstationSiteId() == null)
        {
            wsVerdict = EsopConstants.DIM_NOT_REQUIRED;
        }
        else
        {
            wsVerdict = Objects.equals(ctx.getWorkstationSiteId(), rule.getWorkstationSiteId())
                    ? EsopConstants.DIM_MATCH : EsopConstants.DIM_NO_MATCH;
        }
        exactHits += accumulate(wsVerdict, rule.getWorkstationMatchMode(), rejects, "workstation");
        record(judges, dims, "workstation",
                ctx.getWorkstationSiteId() == null ? null : String.valueOf(ctx.getWorkstationSiteId()),
                rule.getWorkstationSiteId() == null ? null : String.valueOf(rule.getWorkstationSiteId()),
                rule.getWorkstationMatchMode(), wsVerdict);

        return new RuleEvaluation(rejects.isEmpty(), exactHits, dims, rejects, judges);
    }

    /** 单维判定入册：维度名/输入值/规则值/匹配方式/三值判定/说明，同时回填旧口径 map */
    private static void record(List<DimensionJudge> judges, Map<String, String> dims,
            String dimension, String inputValue, String ruleValue, String matchMode, String matchState)
    {
        dims.put(dimension, matchState);
        judges.add(new DimensionJudge(dimension, inputValue, ruleValue, matchMode, matchState,
                noteOf(matchMode, inputValue, ruleValue, matchState)));
    }

    /** 逐维说明文案（进 DimensionResultVO.description / rule_snapshot evaluation 段） */
    private static String noteOf(String matchMode, String inputValue, String ruleValue, String matchState)
    {
        if (EsopConstants.DIM_MATCH.equals(matchState))
        {
            return "输入值与规则值一致，EXACT 精确命中";
        }
        if (EsopConstants.DIM_NO_MATCH.equals(matchState))
        {
            return isBlank(inputValue) || isBlank(ruleValue)
                    ? "未知≠通配（§7.2）：规则值或上下文值缺失，无法确认一致，整条出局"
                    : "输入值与规则值不一致，整条出局";
        }
        if (!EsopConstants.MODE_EXACT.equals(matchMode))
        {
            return "规则未声明参与判定（ANY 或一期灰显）";
        }
        if (isBlank(inputValue))
        {
            return "上下文缺该维度值：不判不完整、按 ANY 通过，不得视作通配命中（§8.5 软维度）";
        }
        if (isBlank(ruleValue))
        {
            return "规则未声明该维度值，不参与判定";
        }
        return "声明 EXACT 但判定输入不足，按未要求通过";
    }

    /** 工序锚点展示值（一期 seq+归一化名称文本，PM-68F §三） */
    private static String operationAnchor(Integer seq, String name)
    {
        StringBuilder sb = new StringBuilder();
        if (seq != null)
        {
            sb.append('#').append(seq);
        }
        if (!isBlank(name))
        {
            if (sb.length() > 0)
            {
                sb.append(' ');
            }
            sb.append(name.trim());
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /** 工序文本锚点判定：EXACT 时 seq 相等或归一化名称相等即命中 */
    private String judgeOperation(MesEsopApplicability rule, EsopMatchContext ctx)
    {
        if (!EsopConstants.MODE_EXACT.equals(rule.getOperationMatchMode()))
        {
            return EsopConstants.DIM_NOT_REQUIRED;
        }
        boolean seqHit = rule.getOperationSeq() != null && rule.getOperationSeq().equals(ctx.getOperationSeq());
        boolean nameHit = !isBlank(rule.getOperationName()) && !isBlank(ctx.getOperationName())
                && normalizeOperationName(rule.getOperationName())
                        .equals(normalizeOperationName(ctx.getOperationName()));
        return (seqHit || nameHit) ? EsopConstants.DIM_MATCH : EsopConstants.DIM_NO_MATCH;
    }

    /** 工序名归一化（对 mes_operation_master.normalized_name 口径：去空白+小写） */
    public static String normalizeOperationName(String raw)
    {
        return raw == null ? "" : raw.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private static String judgeRequiredEquals(String mode, String ctxValue, String ruleValue)
    {
        if (!EsopConstants.MODE_EXACT.equals(mode))
        {
            return EsopConstants.DIM_NOT_REQUIRED;
        }
        if (ctxValue == null || ruleValue == null)
        {
            return EsopConstants.DIM_NO_MATCH;
        }
        return Objects.equals(ctxValue, ruleValue) ? EsopConstants.DIM_MATCH : EsopConstants.DIM_NO_MATCH;
    }

    private static String judgeCodeDimension(String mode, String ctxValue, String ruleValue)
    {
        if (!EsopConstants.MODE_EXACT.equals(mode) || isBlank(ruleValue))
        {
            return EsopConstants.DIM_NOT_REQUIRED;
        }
        if (isBlank(ctxValue))
        {
            // §8.5：上下文缺该维度值 → NOT_REQUIRED，按 ANY 通过；不得把未知当通配命中 EXACT 的另一侧
            return EsopConstants.DIM_NOT_REQUIRED;
        }
        return Objects.equals(ctxValue.trim(), ruleValue.trim()) ? EsopConstants.DIM_MATCH
                : EsopConstants.DIM_NO_MATCH;
    }

    private static String judgeDisabledDimension(String mode)
    {
        if (!EsopConstants.MODE_EXACT.equals(mode))
        {
            return EsopConstants.DIM_NOT_REQUIRED;
        }
        // 一期未启用维度被误配 EXACT：视为 NO_MATCH 出局并留解释（灰显列不该有值）
        return EsopConstants.DIM_NO_MATCH;
    }

    private static int accumulate(String verdict, String mode, List<String> rejects, String dim)
    {
        if (EsopConstants.DIM_NO_MATCH.equals(verdict))
        {
            rejects.add(dim);
            return 0;
        }
        return EsopConstants.DIM_MATCH.equals(verdict) && EsopConstants.MODE_EXACT.equals(mode) ? 1 : 0;
    }

    private static boolean isBlank(String value)
    {
        return value == null || value.trim().isEmpty();
    }
}
