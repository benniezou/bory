package com.bory.sop.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
/**
 * SOP版本 sop_version（规格 §3.1.3）：七态生命周期 + 生效区间 + 快照引用 + 提交/审核/发布/暂停留痕。
 */
@TableName("sop_version")
public class SopVersion extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 主档ID（FK→sop_master） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopId;

    /** 同 sop 内递增序号，uk(sop_id,version_seq) */
    private Integer versionSeq;

    /** 人读编号（V1.0/V2.0），按 version_seq 渲染 */
    private String versionNo;

    /** 版本状态七态：DRAFT/REVIEWING/SCHEDULED/EFFECTIVE/SUSPENDED/SUPERSEDED/RETIRED（字典 sop_version_status） */
    private String versionStatus;

    /** 生效时刻（含）；提交审核前必填 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date effectiveTime;

    /** 失效时刻（不含，左闭右开）；空=无预设结束 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expireTime;

    /** 正常修订的来源版本ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceVersionId;

    /** 回退内容依据的历史版本ID；仅溯源不参与匹配 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long rollbackFromVersionId;

    /** 被哪个新版本顶替 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supersededByVersionId;

    /** 变更原因；发布前必填 */
    private String changeReason;

    /** 提交审核人（进入 REVIEWING 时写） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long submittedBy;

    /** 提交审核时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date submittedTime;

    /** 末轮审核通过时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date approvedTime;

    /** 发布事务提交时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date publishedTime;

    /** 暂停操作人 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long suspendedBy;

    /** 暂停时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date suspendedTime;

    /** 暂停原因（必填；G07 双情形判定输入） */
    private String suspendReason;

    /** 内容寻址快照ID→sop_content_snapshot（引用非内联） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long snapshotId;

    /** canonical 内容哈希（发布时点断言） */
    private String contentHash;

    /** 快照结构版本 */
    private String snapshotSchemaVersion;

    /** 行内轻量快照摘要哈希（四段） */
    private String snapshotHash;

    /** 快照生成时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date snapshotTime;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private Integer isDeleted;

    /** 乐观锁版本号 */
    @Version
    private Integer version;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getSopId()
    {
        return sopId;
    }

    public void setSopId(Long sopId)
    {
        this.sopId = sopId;
    }
    public Integer getVersionSeq()
    {
        return versionSeq;
    }

    public void setVersionSeq(Integer versionSeq)
    {
        this.versionSeq = versionSeq;
    }
    public String getVersionNo()
    {
        return versionNo;
    }

    public void setVersionNo(String versionNo)
    {
        this.versionNo = versionNo;
    }
    public String getVersionStatus()
    {
        return versionStatus;
    }

    public void setVersionStatus(String versionStatus)
    {
        this.versionStatus = versionStatus;
    }
    public Date getEffectiveTime()
    {
        return effectiveTime;
    }

    public void setEffectiveTime(Date effectiveTime)
    {
        this.effectiveTime = effectiveTime;
    }
    public Date getExpireTime()
    {
        return expireTime;
    }

    public void setExpireTime(Date expireTime)
    {
        this.expireTime = expireTime;
    }
    public Long getSourceVersionId()
    {
        return sourceVersionId;
    }

    public void setSourceVersionId(Long sourceVersionId)
    {
        this.sourceVersionId = sourceVersionId;
    }
    public Long getRollbackFromVersionId()
    {
        return rollbackFromVersionId;
    }

    public void setRollbackFromVersionId(Long rollbackFromVersionId)
    {
        this.rollbackFromVersionId = rollbackFromVersionId;
    }
    public Long getSupersededByVersionId()
    {
        return supersededByVersionId;
    }

    public void setSupersededByVersionId(Long supersededByVersionId)
    {
        this.supersededByVersionId = supersededByVersionId;
    }
    public String getChangeReason()
    {
        return changeReason;
    }

    public void setChangeReason(String changeReason)
    {
        this.changeReason = changeReason;
    }
    public Long getSubmittedBy()
    {
        return submittedBy;
    }

    public void setSubmittedBy(Long submittedBy)
    {
        this.submittedBy = submittedBy;
    }
    public Date getSubmittedTime()
    {
        return submittedTime;
    }

    public void setSubmittedTime(Date submittedTime)
    {
        this.submittedTime = submittedTime;
    }
    public Date getApprovedTime()
    {
        return approvedTime;
    }

    public void setApprovedTime(Date approvedTime)
    {
        this.approvedTime = approvedTime;
    }
    public Date getPublishedTime()
    {
        return publishedTime;
    }

    public void setPublishedTime(Date publishedTime)
    {
        this.publishedTime = publishedTime;
    }
    public Long getSuspendedBy()
    {
        return suspendedBy;
    }

    public void setSuspendedBy(Long suspendedBy)
    {
        this.suspendedBy = suspendedBy;
    }
    public Date getSuspendedTime()
    {
        return suspendedTime;
    }

    public void setSuspendedTime(Date suspendedTime)
    {
        this.suspendedTime = suspendedTime;
    }
    public String getSuspendReason()
    {
        return suspendReason;
    }

    public void setSuspendReason(String suspendReason)
    {
        this.suspendReason = suspendReason;
    }
    public Long getSnapshotId()
    {
        return snapshotId;
    }

    public void setSnapshotId(Long snapshotId)
    {
        this.snapshotId = snapshotId;
    }
    public String getContentHash()
    {
        return contentHash;
    }

    public void setContentHash(String contentHash)
    {
        this.contentHash = contentHash;
    }
    public String getSnapshotSchemaVersion()
    {
        return snapshotSchemaVersion;
    }

    public void setSnapshotSchemaVersion(String snapshotSchemaVersion)
    {
        this.snapshotSchemaVersion = snapshotSchemaVersion;
    }
    public String getSnapshotHash()
    {
        return snapshotHash;
    }

    public void setSnapshotHash(String snapshotHash)
    {
        this.snapshotHash = snapshotHash;
    }
    public Date getSnapshotTime()
    {
        return snapshotTime;
    }

    public void setSnapshotTime(Date snapshotTime)
    {
        this.snapshotTime = snapshotTime;
    }
    public Integer getIsDeleted()
    {
        return isDeleted;
    }

    public void setIsDeleted(Integer isDeleted)
    {
        this.isDeleted = isDeleted;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }
}
