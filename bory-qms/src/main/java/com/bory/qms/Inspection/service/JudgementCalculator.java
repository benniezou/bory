package com.bory.qms.Inspection.service;

import java.math.BigDecimal;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.Inspection.domain.InspectionTaskItem;
import com.bory.qms.domain.dto.QmsDtos.ResultEntry;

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
        if (QmsStatus.JudgementType.RANGE.equals(type))
        {
            if (entry.getResultNumeric() == null)
            {
                return QmsStatus.Judgement.PENDING;
            }
            BigDecimal value = entry.getResultNumeric();
            if (item.getLowerLimit() != null && value.compareTo(item.getLowerLimit()) < 0)
            {
                return QmsStatus.Judgement.FAIL;
            }
            if (item.getUpperLimit() != null && value.compareTo(item.getUpperLimit()) > 0)
            {
                return QmsStatus.Judgement.FAIL;
            }
            return QmsStatus.Judgement.PASS;
        }
        if (QmsStatus.JudgementType.EXACT.equals(type))
        {
            if (entry.getResultNumeric() == null || item.getTargetValue() == null)
            {
                return QmsStatus.Judgement.PENDING;
            }
            return entry.getResultNumeric().compareTo(item.getTargetValue()) == 0
                    ? QmsStatus.Judgement.PASS : QmsStatus.Judgement.FAIL;
        }
        if (QmsStatus.JudgementType.OPTIONS.equals(type))
        {
            if (entry.getResultOption() == null || entry.getResultOption().isBlank())
            {
                return QmsStatus.Judgement.PENDING;
            }
            return judgeOption(item.getOptionValuesJson(), entry.getResultOption());
        }
        if (QmsStatus.JudgementType.BOOLEAN.equals(type))
        {
            if (entry.getResultBoolean() == null)
            {
                return QmsStatus.Judgement.PENDING;
            }
            return entry.getResultBoolean() == 1 ? QmsStatus.Judgement.PASS : QmsStatus.Judgement.FAIL;
        }
        return QmsStatus.Judgement.PENDING;
    }

    /**
     * 选项判定：optionValuesJson 为 [{"value":"OK","label":"合格","pass":true}, ...]
     */
    public static String judgeOption(String optionValuesJson, String option)
    {
        JSONArray options;
        try
        {
            options = JSON.parseArray(optionValuesJson);
        }
        catch (Exception e)
        {
            throw new IllegalArgumentException("选项配置不是合法 JSON");
        }
        if (options == null)
        {
            throw new IllegalArgumentException("缺少选项配置");
        }
        for (int i = 0; i < options.size(); i++)
        {
            JSONObject obj = options.getJSONObject(i);
            if (obj != null && option.equals(obj.getString("value")))
            {
                Boolean pass = obj.getBoolean("pass");
                if (pass == null)
                {
                    throw new IllegalArgumentException("选项缺少合格标识：" + option);
                }
                return pass ? QmsStatus.Judgement.PASS : QmsStatus.Judgement.FAIL;
            }
        }
        throw new IllegalArgumentException("录入的选项不在允许清单内：" + option);
    }
}
