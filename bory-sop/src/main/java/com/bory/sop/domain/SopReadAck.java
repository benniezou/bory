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
 * SOP版本签收 sop_read_ack（规格 §3.1.12）：永不删除只置过期（G08 异步分批）。
 */
@TableName("sop_read_ack")
public class SopReadAck extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工ID（认人） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /** 主档ID（冗余便利列） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopId;

    /** 签收绑定版本ID；新版发布→旧版签收需重做 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopVersionId;

    /** 签收状态：PENDING/ACKED/EXPIRED（字典 sop_ack_status） */
    private String ackStatus;

    /** 签收时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date ackedTime;

    /** 过期时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expiredAt;

    /** 过期原因：SUPERSEDED/SUSPENDED/RETIRED/MANUAL */
    private String expireReason;

    /** 签收渠道 */
    private String channel;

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

    public Long getEmployeeId()
    {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId)
    {
        this.employeeId = employeeId;
    }
    public Long getSopId()
    {
        return sopId;
    }

    public void setSopId(Long sopId)
    {
        this.sopId = sopId;
    }
    public Long getSopVersionId()
    {
        return sopVersionId;
    }

    public void setSopVersionId(Long sopVersionId)
    {
        this.sopVersionId = sopVersionId;
    }
    public String getAckStatus()
    {
        return ackStatus;
    }

    public void setAckStatus(String ackStatus)
    {
        this.ackStatus = ackStatus;
    }
    public Date getAckedTime()
    {
        return ackedTime;
    }

    public void setAckedTime(Date ackedTime)
    {
        this.ackedTime = ackedTime;
    }
    public Date getExpiredAt()
    {
        return expiredAt;
    }

    public void setExpiredAt(Date expiredAt)
    {
        this.expiredAt = expiredAt;
    }
    public String getExpireReason()
    {
        return expireReason;
    }

    public void setExpireReason(String expireReason)
    {
        this.expireReason = expireReason;
    }
    public String getChannel()
    {
        return channel;
    }

    public void setChannel(String channel)
    {
        this.channel = channel;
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
