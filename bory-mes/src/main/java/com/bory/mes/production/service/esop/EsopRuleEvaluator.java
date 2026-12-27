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
    /** 单条规则对上下文的判定结果 */
    public static final class RuleEvaluation
    {
        private final boolean hit;
        private final int exactMatchCount;
        private final Map<String, String> dimensionResults;
        private final List<String> rejectedDimensions;

        RuleEvaluation(boolean hit, int exactMatchCount, Map<String, String> dimensionResults,
                List<String> rejectedDimensions)
        {
            this.hit = hit;
            this.exactMatchCount = exactMatchCount;
            this.dimensionResults = dimensionResults;
            this.rejectedDimensions = rejectedDimensions;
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
        List<String> rejects = new ArrayList<>();
        int exactHits = 0;

        // 维度1 产品（必需）
        String productVerdict = judgeRequiredEquals(rule.getProductMatchMode(),
                ctx.getProductId() == null ? null : String.valueOf(ctx.getProductId()),
                rule.getProductId() == null ? null : String.valueOf(rule.getProductId()));
        dims.put("product", productVerdict);
        exactHits += accumulate(productVerdict, rule.getProductMatchMode(), rejects, "product");

        // 维度2/3 系列/类别：一期不启用（列预留灰显）。ANY 恒过；误配 EXACT 防御性出局。
        exactHits += accumulate(judgeDisabledDimension(rule.getProductSeriesMatchMode()),
                rule.getProductSeriesMatchMode(), rejects, "productSeries");
        dims.put("productSeries", judgeDisabledDimension(rule.getProductSeriesMatchMode()));
        exactHits += accumulate(judgeDisabledDimension(rule.getProductCategoryMatchMode()),
                rule.getProductCategoryMatchMode(), rejects, "productCategory");
        dims.put("productCategory", judgeDisabledDimension(rule.getProductCategoryMatchMode()));

        // 维度4 工序：一期文本锚点 seq+name（归一化后任一相等即 EXACT 命中）
        String opVerdict = judgeOperation(rule, ctx);
        dims.put("operation", opVerdict);
        exactHits += accumulate(opVerdict, rule.getOperationMatchMode(), rejects, "operation");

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
        dims.put("bom", bomVerdict);
        exactHits += accumulate(bomVerdict, rule.getBomMatchMode(), rejects, "bom");

        // 维度6/7 路线：一期恒 ANY（Y04 置灰、恒空列，CHECK 兜底），R(s) 恒真
        dims.put("routing", EsopConstants.DIM_NOT_REQUIRED);
        dims.put("routingVersion", EsopConstants.DIM_NOT_REQUIRED);

        // 维度8 设备类型 / 维度9 指定设备：声明 EXACT 才参与；上下文缺值→NOT_REQUIRED（F1-3，不得把未知当通配）
        exactHits += accumulate(judgeCodeDimension(rule.getEquipmentTypeMatchMode(), ctx.getEquipmentTypeCode(),
                rule.getEquipmentTypeCode()), rule.getEquipmentTypeMatchMode(), rejects, "equipmentType");
        dims.put("equipmentType", judgeCodeDimension(rule.getEquipmentTypeMatchMode(), ctx.getEquipmentTypeCode(),
                rule.getEquipmentTypeCode()));
        exactHits += accumulate(judgeCodeDimension(rule.getEquipmentMatchMode(), ctx.getEquipmentCode(),
                rule.getEquipmentCode()), rule.getEquipmentMatchMode(), rejects, "equipment");
        dims.put("equipment", judgeCodeDimension(rule.getEquipmentMatchMode(), ctx.getEquipmentCode(),
                rule.getEquipmentCode()));

        // 维度10 模具类型（Q9 一期按类型判定）
        exactHits += accumulate(judgeCodeDimension(rule.getMoldTypeMatchMode(), ctx.getMoldTypeCode(),
                rule.getMoldTypeCode()), rule.getMoldTypeMatchMode(), rejects, "moldType");
        dims.put("moldType", judgeCodeDimension(rule.getMoldTypeMatchMode(), ctx.getMoldTypeCode(),
                rule.getMoldTypeCode()));

        // 维度11 指定模具：一期置灰（Q9 采用值），误配 EXACT 防御性出局
        dims.put("mold", judgeDisabledDimension(rule.getMoldMatchMode()));
        exactHits += accumulate(judgeDisabledDimension(rule.getMoldMatchMode()),
                rule.getMoldMatchMode(), rejects, "mold");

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
        dims.put("workstation", wsVerdict);
        exactHits += accumulate(wsVerdict, rule.getWorkstationMatchMode(), rejects, "workstation");

        return new RuleEvaluation(rejects.isEmpty(), exactHits, dims, rejects);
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
