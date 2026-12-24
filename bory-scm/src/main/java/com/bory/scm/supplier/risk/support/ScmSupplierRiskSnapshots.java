package com.bory.scm.supplier.risk.support;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport.Snapshot;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * G09 风险评估快照序列化、摘要及受控硬触发条件解析工具。
 */
public final class ScmSupplierRiskSnapshots
{
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private ScmSupplierRiskSnapshots()
    {
    }

    public record RuleThresholdSnapshot(BigDecimal lowMaxScore, BigDecimal mediumMaxScore,
            BigDecimal highMaxScore, BigDecimal criticalMinScore)
    {
    }

    public record HardTriggerSnapshot(Long ruleId, String triggerCode, String triggerName,
            String triggeredLevel, String actionCode, boolean emergency)
    {
    }

    public record AssessmentSnapshotItem(String dimensionCode, String metricCode, String metricName,
            BigDecimal actualValue, BigDecimal targetValue, BigDecimal metricScore, BigDecimal weight,
            BigDecimal weightedScore, String dataStatus, String sourceSystem, String sourceReferenceId,
            String sourceVersion, String scoringMethod, Map<String, Object> metricSnapshot)
    {
    }

    public record AssessmentSnapshot(String targetType, Long targetId, Long supplierId, String ruleCode,
            Integer ruleVersionNo, String assessmentType, RuleThresholdSnapshot thresholds,
            BigDecimal assessmentScore, String riskLevel, boolean hardTrigger, int hardTriggerCount,
            BigDecimal dataCompleteness, List<String> missingMetricCodes,
            List<HardTriggerSnapshot> hardTriggers, List<AssessmentSnapshotItem> items, String note)
    {
    }

    public static Snapshot buildAssessment(AssessmentSnapshot snapshot)
    {
        if (snapshot == null)
        {
            throw new ServiceException("风险评估快照不能为空");
        }
        return ScmSnapshotSupport.build(snapshot);
    }

    public static AssessmentSnapshot parseAssessment(String json)
    {
        if (json == null || json.isBlank())
        {
            throw new ServiceException("风险评估快照不能为空");
        }
        try
        {
            return MAPPER.readValue(json, AssessmentSnapshot.class);
        }
        catch (JacksonException e)
        {
            throw new ServiceException("风险评估快照格式不合法：" + e.getOriginalMessage());
        }
    }

    public static void validateJsonObject(String json, String label)
    {
        if (json == null || json.isBlank())
        {
            throw new ServiceException(label + "不能为空");
        }
        try
        {
            JsonNode node = MAPPER.readTree(json);
            if (node == null || !node.isObject())
            {
                throw new ServiceException(label + "必须是合法JSON对象");
            }
        }
        catch (JacksonException e)
        {
            throw new ServiceException(label + "必须是合法JSON对象");
        }
    }

    public static Map<String, Object> parseMapOrNull(String json, String label)
    {
        if (json == null || json.isBlank())
        {
            return null;
        }
        try
        {
            JsonNode node = MAPPER.readTree(json);
            if (node == null || !node.isObject())
            {
                throw new ServiceException(label + "必须是合法JSON对象");
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> map = MAPPER.convertValue(node, Map.class);
            return map;
        }
        catch (JacksonException e)
        {
            throw new ServiceException(label + "必须是合法JSON对象");
        }
    }

    public static boolean matchesTriggerCondition(String conditionJson, String eventLevel, String eventType,
            String eventTargetType)
    {
        if (conditionJson == null || conditionJson.isBlank())
        {
            return true;
        }
        try
        {
            JsonNode node = MAPPER.readTree(conditionJson);
            if (node == null || !node.isObject())
            {
                return false;
            }
            JsonNode levels = node.get("eventLevels");
            if (levels != null && levels.isArray())
            {
                boolean matched = false;
                for (JsonNode level : levels)
                {
                    if (level.asText().equalsIgnoreCase(eventLevel))
                    {
                        matched = true;
                        break;
                    }
                }
                if (!matched)
                {
                    return false;
                }
            }
            JsonNode minLevel = node.get("minEventLevel");
            if (minLevel != null && !minLevel.asText().isBlank())
            {
                if (com.bory.scm.supplier.risk.constants.ScmSupplierRiskConstants.levelRank(eventLevel)
                        < com.bory.scm.supplier.risk.constants.ScmSupplierRiskConstants.levelRank(
                                minLevel.asText().toUpperCase()))
                {
                    return false;
                }
            }
            JsonNode types = node.get("eventTypes");
            if (types != null && types.isArray())
            {
                boolean matched = false;
                for (JsonNode type : types)
                {
                    if (type.asText().equalsIgnoreCase(eventType))
                    {
                        matched = true;
                        break;
                    }
                }
                if (!matched)
                {
                    return false;
                }
            }
            JsonNode targetTypes = node.get("targetTypes");
            if (targetTypes != null && targetTypes.isArray())
            {
                boolean matched = false;
                for (JsonNode target : targetTypes)
                {
                    if (target.asText().equalsIgnoreCase(eventTargetType))
                    {
                        matched = true;
                        break;
                    }
                }
                if (!matched)
                {
                    return false;
                }
            }
            return true;
        }
        catch (JacksonException e)
        {
            return false;
        }
    }
}
