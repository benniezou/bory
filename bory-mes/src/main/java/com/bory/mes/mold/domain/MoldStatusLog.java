package com.bory.mes.mold.domain;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 模具状态历史，对应表 mold_status_log（只追加，不建更新/删除入口）
 * <p>
 * 表只有 create_time 没有 update_time/remark，因此不继承 BaseEntity。
 * 任何状态变更都必须由 IMoldStateService 在同事务内写一行。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@TableName("mold_status_log")
public class MoldStatusLog
{
    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 模具ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldId;

    /** 原状态 */
    private String beforeStatus;

    /** 新状态 */
    private String afterStatus;

    /** 来源：USAGE/MAINTENANCE/REPAIR/MANUAL */
    private String sourceType;

    /** 来源单据ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceId;

    /** 变更原因（含旧→新/放行量） */
    private String changeReason;

    /** 操作人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 创建人 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createBy;

    /** 变更时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public String getBeforeStatus() { return beforeStatus; }
    public void setBeforeStatus(String beforeStatus) { this.beforeStatus = beforeStatus; }

    public String getAfterStatus() { return afterStatus; }
    public void setAfterStatus(String afterStatus) { this.afterStatus = afterStatus; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
}
