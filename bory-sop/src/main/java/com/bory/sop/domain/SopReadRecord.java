package com.bory.sop.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDate;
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
 * SOP查看事实 sop_read_record（规格 §3.1.11）：员工×版本×日聚合，防写放大。
 */
@TableName("sop_read_record")
public class SopReadRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工ID（服务端解析身份，W04 落点；必填） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /** SOP主档ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopId;

    /** 查看的具体版本ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopVersionId;

    /** 聚合日 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate readDate;

    /** 当日首次 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date firstViewAt;

    /** 当日末次 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date lastViewAt;

    /** 当日次数（UPSERT 累加） */
    private Integer viewCount;

    /** 渠道：WORKSTATION/APP/PC（字典 sop_read_channel） */
    private String channel;

    /** 工位/设备维度 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workstationSiteId;

    /** 触发匹配的工单ID（可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moId;

    /** 触发匹配的工序序号（可空） */
    private Integer operationSeq;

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
    public LocalDate getReadDate()
    {
        return readDate;
    }

    public void setReadDate(LocalDate readDate)
    {
        this.readDate = readDate;
    }
    public Date getFirstViewAt()
    {
        return firstViewAt;
    }

    public void setFirstViewAt(Date firstViewAt)
    {
        this.firstViewAt = firstViewAt;
    }
    public Date getLastViewAt()
    {
        return lastViewAt;
    }

    public void setLastViewAt(Date lastViewAt)
    {
        this.lastViewAt = lastViewAt;
    }
    public Integer getViewCount()
    {
        return viewCount;
    }

    public void setViewCount(Integer viewCount)
    {
        this.viewCount = viewCount;
    }
    public String getChannel()
    {
        return channel;
    }

    public void setChannel(String channel)
    {
        this.channel = channel;
    }
    public Long getWorkstationSiteId()
    {
        return workstationSiteId;
    }

    public void setWorkstationSiteId(Long workstationSiteId)
    {
        this.workstationSiteId = workstationSiteId;
    }
    public Long getMoId()
    {
        return moId;
    }

    public void setMoId(Long moId)
    {
        this.moId = moId;
    }
    public Integer getOperationSeq()
    {
        return operationSeq;
    }

    public void setOperationSeq(Integer operationSeq)
    {
        this.operationSeq = operationSeq;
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
