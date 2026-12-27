package com.bory.mes.production.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * ESOP 匹配候选行（mes_esop_match_item，规格 §3.2.3）——四态裁决 + 正交标记。
 * <p>
 * candidate_status 四态：SELECTED/VERSION_CONFLICT/MISSING/REJECTED（Q10 最终集合，不合成六值互斥）；
 * fallback_flag/duplicate_merged_flag/safety_mandatory_flag 为正交标记，可与任何状态并存。
 * sop_code/sop_name/version_no 为结果侧快照，回放不依赖现行主档；
 * snapshot_id 内容寻址引用 sop 快照（引用替代内联复制整份内容，F3-6/C5）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("mes_esop_match_item")
public class MesEsopMatchItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long matchId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopId;

    /** MISSING 行为空（声明应命中但无版本可给） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopVersionId;

    private String sopCode;
    private String sopName;
    private String versionNo;

    /** SELECTED/VERSION_CONFLICT/MISSING/REJECTED */
    private String candidateStatus;

    /** 兜底命中标记（G02 首日兜底，正交） */
    private Integer fallbackFlag;

    /** 同 SOP 同版本多规则归并标记（正交） */
    private Integer duplicateMergedFlag;

    /** 安全必需标记（正交；常驻高亮） */
    private Integer safetyMandatoryFlag;

    private Integer matchedRuleCount;

    /** 主命中规则行 id（与 match_item_rule.is_primary 事务内一致） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long primaryApplicabilityId;

    private String matchReason;

    /** 仅作解释指标，不是跨 SOP 竞争分（M09） */
    private BigDecimal specificityScore;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long snapshotId;
    private String contentHash;
    private String versionSnapshot;
    private String applicabilitySnapshot;
    private String snapshotHash;
    private String snapshotSchemaVersion;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime snapshotTime;

    @Version
    @TableField("version")
    private Integer version;

    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMatchId() { return matchId; }
    public void setMatchId(Long matchId) { this.matchId = matchId; }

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

    public Integer getFallbackFlag() { return fallbackFlag; }
    public void setFallbackFlag(Integer fallbackFlag) { this.fallbackFlag = fallbackFlag; }

    public Integer getDuplicateMergedFlag() { return duplicateMergedFlag; }
    public void setDuplicateMergedFlag(Integer duplicateMergedFlag) { this.duplicateMergedFlag = duplicateMergedFlag; }

    public Integer getSafetyMandatoryFlag() { return safetyMandatoryFlag; }
    public void setSafetyMandatoryFlag(Integer safetyMandatoryFlag) { this.safetyMandatoryFlag = safetyMandatoryFlag; }

    public Integer getMatchedRuleCount() { return matchedRuleCount; }
    public void setMatchedRuleCount(Integer matchedRuleCount) { this.matchedRuleCount = matchedRuleCount; }

    public Long getPrimaryApplicabilityId() { return primaryApplicabilityId; }
    public void setPrimaryApplicabilityId(Long primaryApplicabilityId) { this.primaryApplicabilityId = primaryApplicabilityId; }

    public String getMatchReason() { return matchReason; }
    public void setMatchReason(String matchReason) { this.matchReason = matchReason; }

    public BigDecimal getSpecificityScore() { return specificityScore; }
    public void setSpecificityScore(BigDecimal specificityScore) { this.specificityScore = specificityScore; }

    public Long getSnapshotId() { return snapshotId; }
    public void setSnapshotId(Long snapshotId) { this.snapshotId = snapshotId; }

    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }

    public String getVersionSnapshot() { return versionSnapshot; }
    public void setVersionSnapshot(String versionSnapshot) { this.versionSnapshot = versionSnapshot; }

    public String getApplicabilitySnapshot() { return applicabilitySnapshot; }
    public void setApplicabilitySnapshot(String applicabilitySnapshot) { this.applicabilitySnapshot = applicabilitySnapshot; }

    public String getSnapshotHash() { return snapshotHash; }
    public void setSnapshotHash(String snapshotHash) { this.snapshotHash = snapshotHash; }

    public String getSnapshotSchemaVersion() { return snapshotSchemaVersion; }
    public void setSnapshotSchemaVersion(String snapshotSchemaVersion) { this.snapshotSchemaVersion = snapshotSchemaVersion; }

    public LocalDateTime getSnapshotTime() { return snapshotTime; }
    public void setSnapshotTime(LocalDateTime snapshotTime) { this.snapshotTime = snapshotTime; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
