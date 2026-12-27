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
 * SOP发布记录 sop_release（规格 §3.1.9）：追加式，uk(version_id) 一版一次正式发布兼幂等挡。
 */
@TableName("sop_release")
public class SopRelease extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 发布编号，编码中心 SOP_RELEASE，uk */
    private String releaseCode;

    /** 版本ID，uk(version_id) */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long versionId;

    /** 发布类型：NORMAL/EMERGENCY/ROLLBACK（字典 sop_release_type） */
    private String releaseType;

    /** 发布状态：PREPARING/PUBLISHED/CANCELLED/FAILED（独立于版本生命周期，I3） */
    private String releaseStatus;

    /** 被顶替的旧版本ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long previousVersionId;

    /** 发布快照→sop_content_snapshot（不内联大JSON） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long snapshotId;

    /** 内容双哈希之一 */
    private String contentHash;

    /** 发布时点规则集合哈希（只存哈希） */
    private String ruleSnapshotHash;

    /** 本次发布生效区间起点副本 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date effectiveTime;

    /** 本次发布失效时刻副本（不含） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expireTime;

    /** 幂等键 uk（重试/断网补传） */
    private String requestKey;

    /** 发布人 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long publishedBy;

    /** 发布时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date publishedTime;

    /** 取消操作人 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long cancelBy;

    /** 取消时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date cancelTime;

    /** 取消原因 */
    private String cancelReason;

    /** 失败原因（仅两阶段 PREPARING 后） */
    private String failReason;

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

    public String getReleaseCode()
    {
        return releaseCode;
    }

    public void setReleaseCode(String releaseCode)
    {
        this.releaseCode = releaseCode;
    }
    public Long getVersionId()
    {
        return versionId;
    }

    public void setVersionId(Long versionId)
    {
        this.versionId = versionId;
    }
    public String getReleaseType()
    {
        return releaseType;
    }

    public void setReleaseType(String releaseType)
    {
        this.releaseType = releaseType;
    }
    public String getReleaseStatus()
    {
        return releaseStatus;
    }

    public void setReleaseStatus(String releaseStatus)
    {
        this.releaseStatus = releaseStatus;
    }
    public Long getPreviousVersionId()
    {
        return previousVersionId;
    }

    public void setPreviousVersionId(Long previousVersionId)
    {
        this.previousVersionId = previousVersionId;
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
    public String getRuleSnapshotHash()
    {
        return ruleSnapshotHash;
    }

    public void setRuleSnapshotHash(String ruleSnapshotHash)
    {
        this.ruleSnapshotHash = ruleSnapshotHash;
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
    public String getRequestKey()
    {
        return requestKey;
    }

    public void setRequestKey(String requestKey)
    {
        this.requestKey = requestKey;
    }
    public Long getPublishedBy()
    {
        return publishedBy;
    }

    public void setPublishedBy(Long publishedBy)
    {
        this.publishedBy = publishedBy;
    }
    public Date getPublishedTime()
    {
        return publishedTime;
    }

    public void setPublishedTime(Date publishedTime)
    {
        this.publishedTime = publishedTime;
    }
    public Long getCancelBy()
    {
        return cancelBy;
    }

    public void setCancelBy(Long cancelBy)
    {
        this.cancelBy = cancelBy;
    }
    public Date getCancelTime()
    {
        return cancelTime;
    }

    public void setCancelTime(Date cancelTime)
    {
        this.cancelTime = cancelTime;
    }
    public String getCancelReason()
    {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason)
    {
        this.cancelReason = cancelReason;
    }
    public String getFailReason()
    {
        return failReason;
    }

    public void setFailReason(String failReason)
    {
        this.failReason = failReason;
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
