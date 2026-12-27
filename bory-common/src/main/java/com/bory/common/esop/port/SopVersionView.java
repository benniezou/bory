package com.bory.common.esop.port;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * SOP 版本快照视图（ESOP 匹配/执行冻结所需的最小只读投影，字段口径对齐 sop_version + sop_step）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class SopVersionView implements Serializable
{
    private static final long serialVersionUID = 1L;

    private Long versionId;
    private Long sopId;
    private Integer versionSeq;
    private String versionNo;
    /** 7 态：DRAFT/REVIEWING/SCHEDULED/EFFECTIVE/SUSPENDED/SUPERSEDED/RETIRED */
    private String versionStatus;
    /** 生效区间起点（含） */
    private LocalDateTime effectiveTime;
    /** 生效区间终点（不含，左闭右开）；null=无预设结束 */
    private LocalDateTime expireTime;
    /** 内容寻址快照 id（ESOP match_item.snapshot_id 引用它，不内联复制整份内容） */
    private Long snapshotId;
    /** canonical 内容哈希（ESOP 断言版本内容） */
    private String contentHash;
    /** 步骤清单（按 stepNo 升序） */
    private List<SopStepView> steps;

    public Long getVersionId() { return versionId; }
    public void setVersionId(Long versionId) { this.versionId = versionId; }

    public Long getSopId() { return sopId; }
    public void setSopId(Long sopId) { this.sopId = sopId; }

    public Integer getVersionSeq() { return versionSeq; }
    public void setVersionSeq(Integer versionSeq) { this.versionSeq = versionSeq; }

    public String getVersionNo() { return versionNo; }
    public void setVersionNo(String versionNo) { this.versionNo = versionNo; }

    public String getVersionStatus() { return versionStatus; }
    public void setVersionStatus(String versionStatus) { this.versionStatus = versionStatus; }

    public LocalDateTime getEffectiveTime() { return effectiveTime; }
    public void setEffectiveTime(LocalDateTime effectiveTime) { this.effectiveTime = effectiveTime; }

    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }

    public Long getSnapshotId() { return snapshotId; }
    public void setSnapshotId(Long snapshotId) { this.snapshotId = snapshotId; }

    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }

    public List<SopStepView> getSteps() { return steps; }
    public void setSteps(List<SopStepView> steps) { this.steps = steps; }
}
