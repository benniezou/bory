package com.bory.mes.production.service.esop;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.bory.mes.production.domain.MesEsopApplicability;

/**
 * 归并与裁决（§8.1 步骤6-8：分组 → 同版本归并 → 跨版本冲突检查，SopMatchResolver 落位）。
 * <p>
 * 同 SOP 同版本多规则命中 → 合成一条候选（M07：duplicate_merged_flag=1、保留全部规则、
 * 一条主命中规则，选择顺序：精确维度数最多 → priority 最高 → 生效时间较晚 → id 稳定排序，§7.3）；
 * 同 SOP 不同版本同时命中 → 两版本候选都保留、都不进选中（Y02/M08，candidate_status=VERSION_CONFLICT，
 * 首期 OBSERVE 只提示追踪不阻断生产，M13/D13）；版本非 EFFECTIVE 或区间不覆盖 → REJECTED；
 * 声明应命中但无版本可给（端口缺席/悬空/无有效版）→ MISSING，不抛不阻断。
 * 不同 SOP 同时命中不是冲突（Q2 集合匹配）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Component
public class EsopMatchResolver
{
    /** 引擎输入：一条命中规则 + 其版本解析结果（fallback=true 表示首日兜底取材） */
    public static final class Hit
    {
        private final MesEsopApplicability rule;
        private final EsopRuleEvaluator.RuleEvaluation evaluation;
        private final ResolvedSopVersion version;
        private final boolean fallback;

        public Hit(MesEsopApplicability rule, EsopRuleEvaluator.RuleEvaluation evaluation,
                ResolvedSopVersion version, boolean fallback)
        {
            this.rule = rule;
            this.evaluation = evaluation;
            this.version = version;
            this.fallback = fallback;
        }

        public MesEsopApplicability getRule() { return rule; }
        public EsopRuleEvaluator.RuleEvaluation getEvaluation() { return evaluation; }
        public ResolvedSopVersion getVersion() { return version; }
        public boolean isFallback() { return fallback; }
    }

    /** 裁决输出：一条候选行（match_item 落库成员） */
    public static final class Candidate implements Serializable
    {
        private static final long serialVersionUID = 1L;

        private Long sopId;
        private String sopCode;
        private String sopName;
        private Long sopVersionId;
        private String versionNo;
        private String candidateStatus;
        private boolean fallbackFlag;
        private boolean duplicateMergedFlag;
        private boolean safetyMandatoryFlag;
        private int matchedRuleCount;
        private MesEsopApplicability primaryRule;
        private final List<Hit> hits = new ArrayList<>();
        private String matchReason;
        private BigDecimal specificityScore;
        private Long snapshotId;
        private String contentHash;

        public Long getSopId() { return sopId; }
        public String getSopCode() { return sopCode; }
        public String getSopName() { return sopName; }
        public Long getSopVersionId() { return sopVersionId; }
        public String getVersionNo() { return versionNo; }
        public String getCandidateStatus() { return candidateStatus; }
        public boolean isFallbackFlag() { return fallbackFlag; }
        public boolean isDuplicateMergedFlag() { return duplicateMergedFlag; }
        public boolean isSafetyMandatoryFlag() { return safetyMandatoryFlag; }
        public int getMatchedRuleCount() { return matchedRuleCount; }
        public MesEsopApplicability getPrimaryRule() { return primaryRule; }
        public List<Hit> getHits() { return hits; }
        public String getMatchReason() { return matchReason; }
        public BigDecimal getSpecificityScore() { return specificityScore; }
        public Long getSnapshotId() { return snapshotId; }
        public String getContentHash() { return contentHash; }

        void setCandidateStatus(String candidateStatus) { this.candidateStatus = candidateStatus; }
    }

    /** 裁决汇总 */
    public static final class Resolution
    {
        private final List<Candidate> candidates;
        private final int selectedCount;
        private final int conflictCount;

        Resolution(List<Candidate> candidates, int selectedCount, int conflictCount)
        {
            this.candidates = candidates;
            this.selectedCount = selectedCount;
            this.conflictCount = conflictCount;
        }

        public List<Candidate> getCandidates() { return candidates; }
        public int getSelectedCount() { return selectedCount; }
        public int getConflictCount() { return conflictCount; }
        public boolean isHasConflict() { return conflictCount > 0; }
        public boolean isHasSelected() { return selectedCount > 0; }
    }

    /**
     * 对命中集合执行分组→归并→有效性→跨版本冲突检查，产出候选四态 + 正交标记。
     */
    public Resolution resolve(List<Hit> hits, LocalDateTime contextTime)
    {
        // 步骤6 分组：key = sopId|versionId（MISSING 行 versionId 为空按 sopId 归组）
        Map<String, Candidate> groups = new LinkedHashMap<>();
        for (Hit hit : hits)
        {
            ResolvedSopVersion v = hit.getVersion();
            Long versionId = v == null ? null : v.getVersionId();
            String key = hit.getRule().getSopId() + "|" + (versionId == null ? "MISSING" : versionId);
            Candidate c = groups.get(key);
            if (c == null)
            {
                c = new Candidate();
                c.sopId = hit.getRule().getSopId();
                c.sopCode = v == null ? null : v.getSopCode();
                c.sopName = v == null ? null : v.getSopName();
                c.sopVersionId = versionId;
                c.versionNo = v == null ? null : v.getVersionNo();
                c.snapshotId = v == null ? null : v.getSnapshotId();
                c.contentHash = v == null ? null : v.getContentHash();
                c.safetyMandatoryFlag = v != null && Objects.equals(v.getSafetyFlag(), 1);
                groups.put(key, c);
            }
            c.hits.add(hit);
            if (hit.isFallback())
            {
                c.fallbackFlag = true;
            }
        }

        // 步骤7 同版本归并 + 有效性校验
        for (Candidate c : groups.values())
        {
            c.matchedRuleCount = c.hits.size();
            c.duplicateMergedFlag = c.hits.size() > 1;
            c.primaryRule = pickPrimaryRule(c.hits);
            c.specificityScore = c.primaryRule == null ? null
                    : maxSpecificity(c.hits);
            if (c.sopVersionId == null)
            {
                c.candidateStatus = EsopConstants.CANDIDATE_MISSING;
                c.matchReason = "规则声明应命中但无版本可给（SOP 内容端口缺席或无有效版本），悬空不阻断";
                continue;
            }
            ResolvedSopVersion v = c.hits.get(0).getVersion();
            if (!"EFFECTIVE".equals(v.getVersionStatus()) || !covers(v, contextTime))
            {
                c.candidateStatus = EsopConstants.CANDIDATE_REJECTED;
                c.matchReason = "命中但版本有效性校验被拒：状态=" + v.getVersionStatus()
                        + "（兜底双保险：匹配时一律 join 版本状态，防事件丢失 §7.4）";
                continue;
            }
            c.candidateStatus = EsopConstants.CANDIDATE_SELECTED;
            c.matchReason = buildReason(c);
        }

        // 步骤8 跨版本冲突检查：同 sopId 下多个「本应选中」的候选（不同版本）→ 全部降为
        // VERSION_CONFLICT（两版本都保留、都不进选中结果，其他 SOP 正常返回，M08/M13/D13 OBSERVE）
        int conflict = 0;
        Map<Long, List<Candidate>> bySop = new LinkedHashMap<>();
        for (Candidate c : groups.values())
        {
            if (EsopConstants.CANDIDATE_SELECTED.equals(c.candidateStatus))
            {
                bySop.computeIfAbsent(c.sopId, k -> new ArrayList<>()).add(c);
            }
        }
        for (List<Candidate> sameSop : bySop.values())
        {
            if (sameSop.size() > 1)
            {
                for (Candidate c : sameSop)
                {
                    c.candidateStatus = EsopConstants.CANDIDATE_VERSION_CONFLICT;
                    c.matchReason = (c.matchReason == null ? "" : c.matchReason + "；")
                            + "同 SOP 不同版本同时命中（Y02），首期 OBSERVE：两版都保留不选，只提示追踪不阻断";
                }
                conflict += sameSop.size();
            }
        }

        List<Candidate> all = new ArrayList<>(groups.values());
        int selected = (int) all.stream()
                .filter(x -> EsopConstants.CANDIDATE_SELECTED.equals(x.candidateStatus)).count();
        return new Resolution(all, selected, conflict);
    }

    /** §7.3 主命中规则选择顺序：精确维度数最多 → priority 最高 → 生效时间较晚 → id 稳定排序 */
    static MesEsopApplicability pickPrimaryRule(List<Hit> hits)
    {
        return hits.stream().map(Hit::getRule)
                .max(Comparator
                        .comparingInt((MesEsopApplicability r) -> exactCount(hits, r))
                        .thenComparingInt(r -> r.getPriority() == null ? 0 : r.getPriority())
                        .thenComparing(r -> r.getEffectiveTime() == null ? LocalDateTime.MIN
                                : r.getEffectiveTime())
                        .thenComparing(Comparator.comparingLong((MesEsopApplicability r) ->
                                r.getId() == null ? 0L : r.getId()).reversed()))
                .orElse(null);
    }

    private static int exactCount(List<Hit> hits, MesEsopApplicability rule)
    {
        for (Hit h : hits)
        {
            if (Objects.equals(h.getRule().getId(), rule.getId()))
            {
                return h.getEvaluation() == null ? 0 : h.getEvaluation().getExactMatchCount();
            }
        }
        return 0;
    }

    private static BigDecimal maxSpecificity(List<Hit> hits)
    {
        return hits.stream().map(Hit::getEvaluation).filter(Objects::nonNull)
                .map(EsopRuleEvaluator.RuleEvaluation::getSpecificityScore)
                .max(Comparator.naturalOrder()).orElse(null);
    }

    /** 版本生效区间覆盖（左闭右开，与规则区间同一套语义 Y11/M10） */
    private static boolean covers(ResolvedSopVersion v, LocalDateTime t)
    {
        if (t == null)
        {
            return false;
        }
        if (v.getVersionEffectiveTime() != null && t.isBefore(v.getVersionEffectiveTime()))
        {
            return false;
        }
        return v.getVersionExpireTime() == null || t.isBefore(v.getVersionExpireTime());
    }

    private static String buildReason(Candidate c)
    {
        StringBuilder sb = new StringBuilder();
        sb.append("命中 ").append(c.matchedRuleCount).append(" 条规则");
        if (c.duplicateMergedFlag)
        {
            sb.append("（同 SOP 同版本归并为一条展示，M07）");
        }
        if (c.primaryRule != null)
        {
            sb.append("；主命中规则 ").append(c.primaryRule.getApplicabilityCode())
                    .append("#v").append(c.primaryRule.getVersionSeq());
        }
        Hit first = c.hits.get(0);
        if (first.getEvaluation() != null && !first.getEvaluation().getDimensionResults().isEmpty())
        {
            sb.append("；维度：");
            first.getEvaluation().getDimensionResults().forEach((k, val) ->
                    sb.append(k).append('=').append(val).append(' '));
        }
        if (c.fallbackFlag)
        {
            sb.append("；兜底命中，未走规则（G02）");
        }
        return sb.toString();
    }
}
