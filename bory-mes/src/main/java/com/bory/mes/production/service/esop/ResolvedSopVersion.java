package com.bory.mes.production.service.esop;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 命中规则的 SOP 版本解析结果（服务层经 SopContentQueryPort 解析后传入引擎；
 * 端口缺席/悬空引用 → versionId=null 的 MISSING 输入，不抛不阻断）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class ResolvedSopVersion implements Serializable
{
    private static final long serialVersionUID = 1L;

    private Long sopId;
    private String sopCode;
    private String sopName;
    /** 主档安全类标记（1=安全必需，常驻高亮 FE-04 W03） */
    private Integer safetyFlag;
    /** null=无版本可给（MISSING 语义） */
    private Long versionId;
    private String versionNo;
    /** 7 态版本状态（兜底双保险：匹配时一律 join 版本状态，非 EFFECTIVE 不参与 M08/§7.4） */
    private String versionStatus;
    /** 版本生效区间（左闭右开） */
    private LocalDateTime versionEffectiveTime;
    private LocalDateTime versionExpireTime;
    /** 内容寻址快照引用（F3-6：引用替代内联复制） */
    private Long snapshotId;
    private String contentHash;

    public Long getSopId() { return sopId; }
    public void setSopId(Long sopId) { this.sopId = sopId; }

    public String getSopCode() { return sopCode; }
    public void setSopCode(String sopCode) { this.sopCode = sopCode; }

    public String getSopName() { return sopName; }
    public void setSopName(String sopName) { this.sopName = sopName; }

    public Integer getSafetyFlag() { return safetyFlag; }
    public void setSafetyFlag(Integer safetyFlag) { this.safetyFlag = safetyFlag; }

    public Long getVersionId() { return versionId; }
    public void setVersionId(Long versionId) { this.versionId = versionId; }

    public String getVersionNo() { return versionNo; }
    public void setVersionNo(String versionNo) { this.versionNo = versionNo; }

    public String getVersionStatus() { return versionStatus; }
    public void setVersionStatus(String versionStatus) { this.versionStatus = versionStatus; }

    public LocalDateTime getVersionEffectiveTime() { return versionEffectiveTime; }
    public void setVersionEffectiveTime(LocalDateTime versionEffectiveTime) { this.versionEffectiveTime = versionEffectiveTime; }

    public LocalDateTime getVersionExpireTime() { return versionExpireTime; }
    public void setVersionExpireTime(LocalDateTime versionExpireTime) { this.versionExpireTime = versionExpireTime; }

    public Long getSnapshotId() { return snapshotId; }
    public void setSnapshotId(Long snapshotId) { this.snapshotId = snapshotId; }

    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }
}
