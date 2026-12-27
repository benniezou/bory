package com.bory.pm.service.impl;

import com.bory.pm.constant.ProjectConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;

/**
 * 阶段门 worst-wins 判定器（pm-spec §5，P0 修复核心）。
 * <p>
 * conditionItems 结构化为带类别条目：
 * {@code [{item, category: GENERAL|MANDATORY|PROFESSIONAL_VETO, waivable, satisfied, dueDate, owner}]}。
 * 判定规则（worst-wins：一否全否）：
 * <ul>
 *   <li>MANDATORY / PROFESSIONAL_VETO 类存在未解除（satisfied≠true）条目 → 一律不放行；
 *       项目负责人/总经理/评审会议不得用普通 CONDITIONAL_PASS 替代专业风险解除（PM-T04/PM-T13）；</li>
 *   <li>GENERAL 非关键遗留事项：未解除时必须 waivable=true 且责任人与期限齐备（owner+dueDate）才放行；</li>
 *   <li>waivable=false 的条目按非可豁免类处理（未解除即阻断）；</li>
 *   <li>category 缺失或未知值 → 保守按非可豁免处理；</li>
 *   <li>解析不出的旧自由文本（非 JSON 数组）按保守策略视为「不可豁免未完成」→ 不放行，
 *       但只记日志不抛错，兼容既有数据（§5 目标行为 3）；</li>
 *   <li>空/无整改项 → 无阻断项（CONDITIONAL_PASS 未附条件视同无条件遗留事项）。</li>
 * </ul>
 *
 * @author bory
 * @date 2026-12-27
 */
final class GateConditionEvaluator
{
    private static final Logger log = LoggerFactory.getLogger(GateConditionEvaluator.class);

    /** 判定用独立 ObjectMapper（不注入 bean，避免 mock 注入干扰解析语义） */
    private static final tools.jackson.databind.ObjectMapper MAPPER =
            new tools.jackson.databind.ObjectMapper();

    private GateConditionEvaluator()
    {
    }

    /**
     * CONDITIONAL_PASS 是否允许放行（进入下一阶段 / 完成阶段）。
     *
     * @param conditionItemsJson pm_project_gate_review.condition_items（JSON 文本，可空）
     */
    static boolean conditionalPassAllows(String conditionItemsJson)
    {
        return blockingReason(conditionItemsJson) == null;
    }

    /**
     * 返回首个阻断原因；无阻断返回 null。
     */
    static String blockingReason(String conditionItemsJson)
    {
        if (!StringUtils.hasText(conditionItemsJson))
        {
            return null;
        }
        JsonNode root;
        try
        {
            root = MAPPER.readTree(conditionItemsJson);
        }
        catch (RuntimeException e)
        {
            // 兼容既有数据：旧自由文本解析不出 → 保守视为不可豁免未完成，不报错
            log.warn("阶段门整改项非结构化 JSON，按保守策略视为不可豁免未完成: {}", e.getMessage());
            return "整改项为无法解析的旧自由文本，按保守策略视为不可豁免未完成条件";
        }
        if (root == null || root.isNull())
        {
            return null;
        }
        if (!root.isArray())
        {
            log.warn("阶段门整改项不是 JSON 数组，按保守策略视为不可豁免未完成条件");
            return "整改项不是结构化条目数组，按保守策略视为不可豁免未完成条件";
        }
        int index = 0;
        for (JsonNode item : root)
        {
            index++;
            String label = item.path("item").asString("");
            String itemDesc = StringUtils.hasText(label) ? label : ("第" + index + "项");
            boolean satisfied = item.path("satisfied").asBoolean(false);
            if (satisfied)
            {
                continue;
            }
            String category = item.path("category").asString("").trim().toUpperCase();
            boolean waivable = item.path("waivable").asBoolean(false);
            if (ProjectConstants.GATE_CONDITION_MANDATORY.equals(category)
                    || ProjectConstants.GATE_CONDITION_PROFESSIONAL_VETO.equals(category)
                    || !ProjectConstants.GATE_CONDITION_GENERAL.equals(category)
                    || !waivable)
            {
                // 强制/专业否决/未知类别/不可豁免一般项：未解除一律不放行（worst-wins）
                return "存在未解除的" + (StringUtils.hasText(category) ? category : "未分类")
                        + "类整改项「" + itemDesc + "」，不放行";
            }
            // GENERAL 且可豁免：非关键遗留事项必须明确责任人和期限
            String owner = item.path("owner").asString("").trim();
            String dueDate = item.path("dueDate").asString("").trim();
            if (!StringUtils.hasText(owner) || !StringUtils.hasText(dueDate))
            {
                return "一般类整改项「" + itemDesc + "」缺少责任人或期限，不放行";
            }
        }
        return null;
    }
}
