package com.bory.mes.production.domain.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * ESOP 匹配返回结构（§10.3 返回结构固化：matchId/matchStatus/requestKey/matchRuleVersion/
 * 三快照引用/候选四态+标记/三计数/errorCode——回放视图恒等于当时快照，不重算）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopMatchResultVO implements Serializable
{
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long matchId;
    private String matchStatus;
    private String requestKey;
    private String matchMode;
    private String matchRuleVersion;
    private String contextSource;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime contextTime;
    /** 上下文快照原文 + 三件套（回放/举证消费，Z06） */
    private String inputSnapshot;
    private String snapshotHash;
    private String snapshotSchemaVersion;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime snapshotTime;

    private List<CandidateVO> candidates = new ArrayList<>();
    /** 选中集（candidate_status=SELECTED） */
    private List<CandidateVO> selectedSops = new ArrayList<>();
    /** 冲突集（VERSION_CONFLICT，首期 OBSERVE 只提示） */
    private List<CandidateVO> conflicts = new ArrayList<>();
    private List<String> explanations = new ArrayList<>();
    private Integer candidateCount;
    private Integer selectedCount;
    private Integer conflictCount;
    private String errorCode;
    private String errorMessage;

    /** 候选行 VO（四态 + 正交标记 + 结果侧快照） */
    public static class CandidateVO implements Serializable
    {
        private static final long serialVersionUID = 1L;

        @JsonSerialize(using = ToStringSerializer.class)
        private Long matchItemId;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long sopId;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long sopVersionId;
        private String sopCode;
        private String sopName;
        private String versionNo;
        private String candidateStatus;
        private Boolean fallbackFlag;
        private Boolean duplicateMergedFlag;
        private Boolean safetyMandatoryFlag;
        private Integer matchedRuleCount;
        private String matchReason;
        private BigDecimal specificityScore;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long primaryApplicabilityId;
        private String primaryApplicabilityCode;
        private List<RuleRefVO> hitRules = new ArrayList<>();
        /** 逐维度结构化判定（候选级=主命中规则口径；来源 rule_snapshot evaluation 段，回放恒等） */
        private List<DimensionResultVO> dimensionResults = new ArrayList<>();

        public Long getMatchItemId() { return matchItemId; }
        public void setMatchItemId(Long matchItemId) { this.matchItemId = matchItemId; }
        public Long getSopId() { return sopId; }
        public void setSopId(Long sopId) { this.sopId = sopId; }
        public Long getSopVersionId() { return sopVersionId; }
        public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }
        public String getSopCode() { return sopCode; }
        public void setSopCode(String sopCode) { this.sopCode = sopCode; }
        public String getSopName() { return sopName; }
        public void setSopName(String sopName) { this.sopName = sopName; }
        public String getVersionNo() { return versionNo; }
        public void setVersionNo(String versionNo) { this.versionNo = versionNo; }
        public String getCandidateStatus() { return candidateStatus; }
        public void setCandidateStatus(String candidateStatus) { this.candidateStatus = candidateStatus; }
        public Boolean getFallbackFlag() { return fallbackFlag; }
        public void setFallbackFlag(Boolean fallbackFlag) { this.fallbackFlag = fallbackFlag; }
        public Boolean getDuplicateMergedFlag() { return duplicateMergedFlag; }
        public void setDuplicateMergedFlag(Boolean duplicateMergedFlag) { this.duplicateMergedFlag = duplicateMergedFlag; }
        public Boolean getSafetyMandatoryFlag() { return safetyMandatoryFlag; }
        public void setSafetyMandatoryFlag(Boolean safetyMandatoryFlag) { this.safetyMandatoryFlag = safetyMandatoryFlag; }
        public Integer getMatchedRuleCount() { return matchedRuleCount; }
        public void setMatchedRuleCount(Integer matchedRuleCount) { this.matchedRuleCount = matchedRuleCount; }
        public String getMatchReason() { return matchReason; }
        public void setMatchReason(String matchReason) { this.matchReason = matchReason; }
        public BigDecimal getSpecificityScore() { return specificityScore; }
        public void setSpecificityScore(BigDecimal specificityScore) { this.specificityScore = specificityScore; }
        public Long getPrimaryApplicabilityId() { return primaryApplicabilityId; }
        public void setPrimaryApplicabilityId(Long primaryApplicabilityId) { this.primaryApplicabilityId = primaryApplicabilityId; }
        public String getPrimaryApplicabilityCode() { return primaryApplicabilityCode; }
        public void setPrimaryApplicabilityCode(String primaryApplicabilityCode) { this.primaryApplicabilityCode = primaryApplicabilityCode; }
        public List<RuleRefVO> getHitRules() { return hitRules; }
        public void setHitRules(List<RuleRefVO> hitRules) { this.hitRules = hitRules; }
        public List<DimensionResultVO> getDimensionResults() { return dimensionResults; }
        public void setDimensionResults(List<DimensionResultVO> dimensionResults) { this.dimensionResults = dimensionResults; }
    }

    /** 单维度结构化判定（§8.5 分维三值；随快照持久化透出，不重算） */
    public static class DimensionResultVO implements Serializable
    {
        private static final long serialVersionUID = 1L;

        /** 维度名（product/operation/bom/equipmentType/equipment/moldType/mold/workstation…） */
        private String dimension;
        /** 上下文输入值（快照口径，缺省 null=缺失；雪花 ID 字符串化） */
        private String inputValue;
        /** 规则声明值（同口径字符串） */
        private String ruleValue;
        /** 匹配方式 EXACT/ANY（mes_esop_match_mode） */
        private String matchMode;
        /** 判定三值 MATCH/NO_MATCH/NOT_REQUIRED（§8.5） */
        private String matchState;
        /** 判定说明（缺失≠通配、灰显维度防御出局等） */
        private String description;

        public String getDimension() { return dimension; }
        public void setDimension(String dimension) { this.dimension = dimension; }
        public String getInputValue() { return inputValue; }
        public void setInputValue(String inputValue) { this.inputValue = inputValue; }
        public String getRuleValue() { return ruleValue; }
        public void setRuleValue(String ruleValue) { this.ruleValue = ruleValue; }
        public String getMatchMode() { return matchMode; }
        public void setMatchMode(String matchMode) { this.matchMode = matchMode; }
        public String getMatchState() { return matchState; }
        public void setMatchState(String matchState) { this.matchState = matchState; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }

    /** 命中规则引用（历史解释不重查当前规则，M12） */
    public static class RuleRefVO implements Serializable
    {
        private static final long serialVersionUID = 1L;

        @JsonSerialize(using = ToStringSerializer.class)
        private Long applicabilityId;
        private String applicabilityCode;
        private Boolean primary;
        private Integer rulePriority;
        /** 该规则行的逐维度结构化判定（自 rule_snapshot evaluation 段回读，历史解释不重查当前规则 M12） */
        private List<DimensionResultVO> dimensionResults = new ArrayList<>();

        public Long getApplicabilityId() { return applicabilityId; }
        public void setApplicabilityId(Long applicabilityId) { this.applicabilityId = applicabilityId; }
        public String getApplicabilityCode() { return applicabilityCode; }
        public void setApplicabilityCode(String applicabilityCode) { this.applicabilityCode = applicabilityCode; }
        public Boolean getPrimary() { return primary; }
        public void setPrimary(Boolean primary) { this.primary = primary; }
        public Integer getRulePriority() { return rulePriority; }
        public void setRulePriority(Integer rulePriority) { this.rulePriority = rulePriority; }
        public List<DimensionResultVO> getDimensionResults() { return dimensionResults; }
        public void setDimensionResults(List<DimensionResultVO> dimensionResults) { this.dimensionResults = dimensionResults; }
    }

    public Long getMatchId() { return matchId; }
    public void setMatchId(Long matchId) { this.matchId = matchId; }
    public String getMatchStatus() { return matchStatus; }
    public void setMatchStatus(String matchStatus) { this.matchStatus = matchStatus; }
    public String getRequestKey() { return requestKey; }
    public void setRequestKey(String requestKey) { this.requestKey = requestKey; }
    public String getMatchMode() { return matchMode; }
    public void setMatchMode(String matchMode) { this.matchMode = matchMode; }
    public String getMatchRuleVersion() { return matchRuleVersion; }
    public void setMatchRuleVersion(String matchRuleVersion) { this.matchRuleVersion = matchRuleVersion; }
    public String getContextSource() { return contextSource; }
    public void setContextSource(String contextSource) { this.contextSource = contextSource; }
    public LocalDateTime getContextTime() { return contextTime; }
    public void setContextTime(LocalDateTime contextTime) { this.contextTime = contextTime; }
    public String getInputSnapshot() { return inputSnapshot; }
    public void setInputSnapshot(String inputSnapshot) { this.inputSnapshot = inputSnapshot; }
    public String getSnapshotHash() { return snapshotHash; }
    public void setSnapshotHash(String snapshotHash) { this.snapshotHash = snapshotHash; }
    public String getSnapshotSchemaVersion() { return snapshotSchemaVersion; }
    public void setSnapshotSchemaVersion(String snapshotSchemaVersion) { this.snapshotSchemaVersion = snapshotSchemaVersion; }
    public LocalDateTime getSnapshotTime() { return snapshotTime; }
    public void setSnapshotTime(LocalDateTime snapshotTime) { this.snapshotTime = snapshotTime; }
    public List<CandidateVO> getCandidates() { return candidates; }
    public void setCandidates(List<CandidateVO> candidates) { this.candidates = candidates; }
    public List<CandidateVO> getSelectedSops() { return selectedSops; }
    public void setSelectedSops(List<CandidateVO> selectedSops) { this.selectedSops = selectedSops; }
    public List<CandidateVO> getConflicts() { return conflicts; }
    public void setConflicts(List<CandidateVO> conflicts) { this.conflicts = conflicts; }
    public List<String> getExplanations() { return explanations; }
    public void setExplanations(List<String> explanations) { this.explanations = explanations; }
    public Integer getCandidateCount() { return candidateCount; }
    public void setCandidateCount(Integer candidateCount) { this.candidateCount = candidateCount; }
    public Integer getSelectedCount() { return selectedCount; }
    public void setSelectedCount(Integer selectedCount) { this.selectedCount = selectedCount; }
    public Integer getConflictCount() { return conflictCount; }
    public void setConflictCount(Integer conflictCount) { this.conflictCount = conflictCount; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
