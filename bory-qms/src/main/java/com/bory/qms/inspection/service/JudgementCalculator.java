package com.bory.qms.inspection.service;

import java.math.BigDecimal;

import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonException;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.inspection.domain.InspectionTaskItem;
import com.bory.qms.inspection.domain.dto.ResultEntry;
import tools.jackson.databind.JsonNode;

/**
 * 单项自动判定（纯逻辑，无 Spring 依赖，单测覆盖）
 * <p>
 * 数值范围/精确值/选项/布尔自动判定；文本与手判型返回 PENDING，
 * 由调用方要求人工判定。选项配置结构非法、录入值不在清单内必须失败。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public final class JudgementCalculator
{
    private JudgementCalculator()
    {
    }

    public static String autoJudge(InspectionTaskItem item, ResultEntry entry)
    {
        String type = item.getJudgementType();
        if (QualityStatus.JudgementType.RANGE.equals(type))
        {
            if (entry.getResultNumeric() == null)
            {
                return QualityStatus.Judgement.PENDING;
            }
            BigDecimal value = entry.getResultNumeric();
            if (item.getLowerLimit() != null && value.compareTo(item.getLowerLimit()) < 0)
            {
                return QualityStatus.Judgement.FAIL;
            }
            if (item.getUpperLimit() != null && value.compareTo(item.getUpperLimit()) > 0)
            {
                return QualityStatus.Judgement.FAIL;
            }
            return QualityStatus.Judgement.PASS;
        }
        if (QualityStatus.JudgementType.EXACT.equals(type))
        {
            if (entry.getResultNumeric() == null || item.getTargetValue() == null)
            {
                return QualityStatus.Judgement.PENDING;
            }
            return entry.getResultNumeric().compareTo(item.getTargetValue()) == 0
                    ? QualityStatus.Judgement.PASS : QualityStatus.Judgement.FAIL;
        }
        if (QualityStatus.JudgementType.OPTIONS.equals(type))
        {
            if (entry.getResultOption() == null || entry.getResultOption().isBlank())
            {
                return QualityStatus.Judgement.PENDING;
            }
            return judgeOption(item.getOptionValuesJson(), entry.getResultOption());
        }
        if (QualityStatus.JudgementType.BOOLEAN.equals(type))
        {
            if (entry.getResultBoolean() == null)
            {
                return QualityStatus.Judgement.PENDING;
            }
            return entry.getResultBoolean() == 1 ? QualityStatus.Judgement.PASS : QualityStatus.Judgement.FAIL;
        }
        return QualityStatus.Judgement.PENDING;
    }

    /**
     * 选项判定：optionValuesJson 为 [{"value":"OK","label":"合格","pass":true}, ...]
     */
    public static String judgeOption(String optionValuesJson, String option)
    {
        JsonNode options;
        try
        {
            options = BoryJson.wire().readTree(optionValuesJson);
        }
        catch (BoryJsonException e)
        {
            throw new IllegalArgumentException("选项配置不是合法 JSON", e);
        }
        if (options == null)
        {
            throw new IllegalArgumentException("缺少选项配置");
        }
        if (!options.isArray())
        {
            throw new IllegalArgumentException("选项配置不是合法 JSON");
        }
        for (int i = 0; i < options.size(); i++)
        {
            JsonNode obj = options.get(i);
            if (obj == null || obj.isNull())
            {
                continue;
            }
            if (!obj.isObject())
            {
                throw new IllegalArgumentException("选项配置第 " + (i + 1) + " 项不是对象");
            }
            if (option.equals(obj.path("value").asString(null)))
            {
                JsonNode pass = obj.path("pass");
                if (pass.isMissingNode() || pass.isNull())
                {
                    throw new IllegalArgumentException("选项缺少合格标识：" + option);
                }
                if (!pass.isBoolean())
                {
                    throw new IllegalArgumentException("选项配置第 " + (i + 1) + " 项的合格标识不是布尔值：" + option);
                }
                return pass.booleanValue() ? QualityStatus.Judgement.PASS : QualityStatus.Judgement.FAIL;
            }
        }
        throw new IllegalArgumentException("录入的选项不在允许清单内：" + option);
    }
}
