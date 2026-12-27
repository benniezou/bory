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
 * ESOP 命中规则来源（mes_esop_match_item_rule，规格 §3.2.4）——规则快照自洽。
 * <p>
 * 记录候选行的全部命中规则来源（行链具体行 id，非 code）；rule_snapshot 可还原当时规则
 * 全部条件，历史查询不重查当前规则（M12）；is_primary 每明细最多一条=1，一期事务内校验。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("mes_esop_match_item_rule")
public class MesEsopMatchItemRule extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long matchItemId;

    /** 命中的行链具体行 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long applicabilityId;

    /** 规则编号快照（追全链） */
    private String applicabilityCode;

    private Integer isPrimary;

    /** 命中时点优先级快照 */
    private Integer rulePriority;

    /** 精确度快照（解释用） */
    private BigDecimal specificityScore;

    /** 当时规则全条件 JSON 串（四段：条件/模式/优先级/区间） */
    private String ruleSnapshot;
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

    public Long getMatchItemId() { return matchItemId; }
    public void setMatchItemId(Long matchItemId) { this.matchItemId = matchItemId; }

    public Long getApplicabilityId() { return applicabilityId; }
    public void setApplicabilityId(Long applicabilityId) { this.applicabilityId = applicabilityId; }

    public String getApplicabilityCode() { return applicabilityCode; }
    public void setApplicabilityCode(String applicabilityCode) { this.applicabilityCode = applicabilityCode; }

    public Integer getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }

    public Integer getRulePriority() { return rulePriority; }
    public void setRulePriority(Integer rulePriority) { this.rulePriority = rulePriority; }

    public BigDecimal getSpecificityScore() { return specificityScore; }
    public void setSpecificityScore(BigDecimal specificityScore) { this.specificityScore = specificityScore; }

    public String getRuleSnapshot() { return ruleSnapshot; }
    public void setRuleSnapshot(String ruleSnapshot) { this.ruleSnapshot = ruleSnapshot; }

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
