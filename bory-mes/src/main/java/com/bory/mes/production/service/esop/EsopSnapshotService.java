package com.bory.mes.production.service.esop;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryTypeReference;
import com.bory.mes.production.domain.MesEsopApplicability;

/**
 * 三快照同构服务（§8.7：context_snapshot / rule_snapshot / version_snapshot 同一惯例——
 * LONGTEXT + snapshot_hash(sha256 hex) + snapshot_schema_version + snapshot_time；
 * 禁 MySQL JSON 列，JSON 内雪花 ID 一律存字符串）。
 * <p>
 * canonical 序列化：显式 LinkedHashMap 固定键序 + BoryJson codec；回放恒等的前提是
 * 快照写入后不再回溯（M12 不回溯 / M11 规则不可变 / 追加式记录不覆盖）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Component
public class EsopSnapshotService
{
    /** §1 哈希惯例：sha256 hex 64 位 */
    public static String sha256Hex(String payload)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : hash)
            {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    public String toJson(Map<String, Object> orderedPayload)
    {
        return BoryJson.codec().toJson(orderedPayload);
    }

    /** 上下文快照（九要素，§8.7 首段） */
    public String contextSnapshot(EsopMatchContext ctx)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schema", EsopConstants.SNAPSHOT_SCHEMA_VERSION);
        payload.put("type", "CONTEXT");
        payload.put("context", ctx.toSnapshotMap());
        return toJson(payload);
    }

    /** 规则快照（四段：条件/模式/优先级/区间，§3.2.4 rule_snapshot 可还原全部条件 M12） */
    public String ruleSnapshot(MesEsopApplicability rule)
    {
        return toJson(rulePayload(rule));
    }

    /**
     * 规则快照 + 逐维判定段（ESOP 匹配结构化透出）：evaluation.dimensions 收录
     * 维度名/输入值/规则值/匹配方式/matchState/说明，落既有 rule_snapshot LONGTEXT 列，
     * 不新建列；回读解释只解析该段、不重算（Z06/M12）。evaluation 为 null 或无逐维判定
     * （首日兜底伪评估）时退化为纯规则条件快照，与旧口径一致。
     */
    public String ruleSnapshot(MesEsopApplicability rule, EsopRuleEvaluator.RuleEvaluation evaluation)
    {
        Map<String, Object> payload = rulePayload(rule);
        if (evaluation != null && !evaluation.getDimensionJudges().isEmpty())
        {
            Map<String, Object> segment = new LinkedHashMap<>();
            segment.put("type", "DIMENSION_VERDICTS");
            segment.put("hit", evaluation.isHit());
            segment.put("exactMatchCount", evaluation.getExactMatchCount());
            List<Map<String, Object>> dims = new ArrayList<>();
            for (EsopRuleEvaluator.DimensionJudge j : evaluation.getDimensionJudges())
            {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("dimension", j.getDimension());
                m.put("inputValue", j.getInputValue());
                m.put("ruleValue", j.getRuleValue());
                m.put("matchMode", j.getMatchMode());
                m.put("matchState", j.getMatchState());
                m.put("note", j.getNote());
                dims.add(m);
            }
            segment.put("dimensions", dims);
            payload.put("evaluation", segment);
        }
        return toJson(payload);
    }

    /** 从落库 rule_snapshot 回读逐维判定段（无段/脏数据→空表，只读不重算） */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> parseEvaluationDimensions(String ruleSnapshotJson)
    {
        if (ruleSnapshotJson == null || ruleSnapshotJson.isBlank())
        {
            return List.of();
        }
        try
        {
            Map<String, Object> root = BoryJson.codec().fromJson(ruleSnapshotJson,
                    new BoryTypeReference<Map<String, Object>>() { });
            Object evaluation = root == null ? null : root.get("evaluation");
            if (!(evaluation instanceof Map))
            {
                return List.of();
            }
            Object dims = ((Map<String, Object>) evaluation).get("dimensions");
            if (!(dims instanceof List))
            {
                return List.of();
            }
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object item : (List<Object>) dims)
            {
                if (item instanceof Map)
                {
                    out.add((Map<String, Object>) item);
                }
            }
            return out;
        }
        catch (RuntimeException e)
        {
            return List.of();
        }
    }

    private Map<String, Object> rulePayload(MesEsopApplicability rule)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schema", EsopConstants.SNAPSHOT_SCHEMA_VERSION);
        payload.put("type", "RULE");
        Map<String, Object> conditions = new LinkedHashMap<>();
        conditions.put("applicabilityId", str(rule.getId()));
        conditions.put("applicabilityCode", rule.getApplicabilityCode());
        conditions.put("versionSeq", rule.getVersionSeq());
        conditions.put("ruleName", rule.getRuleName());
        conditions.put("sopId", str(rule.getSopId()));
        conditions.put("sopVersionId", str(rule.getSopVersionId()));
        payload.put("conditions", conditions);
        Map<String, Object> dimensions = new LinkedHashMap<>();
        dimensions.put("product", pair(rule.getProductMatchMode(), str(rule.getProductId())));
        dimensions.put("productSeries", pair(rule.getProductSeriesMatchMode(), str(rule.getProductSeriesId())));
        dimensions.put("productCategory", pair(rule.getProductCategoryMatchMode(), str(rule.getProductCategoryId())));
        dimensions.put("operation", operationConditions(rule));
        dimensions.put("bom", pair(rule.getBomMatchMode(), rule.getBomVersion()));
        dimensions.put("routing", pair(rule.getRoutingMatchMode(), str(rule.getRoutingId())));
        dimensions.put("routingVersion", pair("ANY", str(rule.getRoutingVersionId())));
        dimensions.put("equipmentType", pair(rule.getEquipmentTypeMatchMode(), rule.getEquipmentTypeCode()));
        dimensions.put("equipment", pair(rule.getEquipmentMatchMode(), rule.getEquipmentCode()));
        dimensions.put("moldType", pair(rule.getMoldTypeMatchMode(), rule.getMoldTypeCode()));
        dimensions.put("mold", pair(rule.getMoldMatchMode(), str(rule.getMoldId())));
        dimensions.put("workstation", pair(rule.getWorkstationMatchMode(), str(rule.getWorkstationSiteId())));
        payload.put("dimensions", dimensions);
        payload.put("priority", rule.getPriority());
        Map<String, Object> interval = new LinkedHashMap<>();
        interval.put("effectiveTime", rule.getEffectiveTime() == null ? null : rule.getEffectiveTime().toString());
        interval.put("expireTime", rule.getExpireTime() == null ? null : rule.getExpireTime().toString());
        interval.put("semantics", "LEFT_CLOSED_RIGHT_OPEN");
        payload.put("interval", interval);
        return payload;
    }

    /** 版本轻量摘要快照（F3-3：有 snapshot_id 时瘦身为关键字段摘要；四段之内容/资料段以引用为主） */
    public String versionSnapshot(ResolvedSopVersion v)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schema", EsopConstants.SNAPSHOT_SCHEMA_VERSION);
        payload.put("type", "VERSION");
        payload.put("sopId", str(v == null ? null : v.getSopId()));
        payload.put("sopCode", v == null ? null : v.getSopCode());
        payload.put("sopName", v == null ? null : v.getSopName());
        payload.put("versionId", str(v == null ? null : v.getVersionId()));
        payload.put("versionNo", v == null ? null : v.getVersionNo());
        payload.put("versionStatus", v == null ? null : v.getVersionStatus());
        payload.put("snapshotId", str(v == null ? null : v.getSnapshotId()));
        payload.put("contentHash", v == null ? null : v.getContentHash());
        return toJson(payload);
    }

    /** 步骤清单冻结哈希（execution/execution_step 防"步骤被换"，FE-05 V09） */
    public String stepSnapshotHash(java.util.List<com.bory.common.esop.port.SopStepView> steps)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schema", EsopConstants.SNAPSHOT_SCHEMA_VERSION);
        payload.put("type", "STEPS");
        payload.put("steps", steps);
        return sha256Hex(toJson(payload));
    }

    /** 快照时间统一截断到毫秒（DATETIME(3) 精度，§1 时间惯例） */
    public LocalDateTime snapshotNow()
    {
        LocalDateTime now = LocalDateTime.now();
        return now.withNano((now.getNano() / 1_000_000) * 1_000_000);
    }

    private static Map<String, Object> operationConditions(MesEsopApplicability rule)
    {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("mode", rule.getOperationMatchMode());
        m.put("seq", rule.getOperationSeq());
        m.put("name", rule.getOperationName());
        m.put("operationId", str(rule.getOperationId()));
        return m;
    }

    private static Map<String, Object> pair(String mode, Object value)
    {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("mode", mode);
        m.put("value", value);
        return m;
    }

    /** 雪花 ID 进 JSON 存字符串（§1 快照惯例） */
    private static String str(Long value)
    {
        return value == null ? null : String.valueOf(value);
    }
}
