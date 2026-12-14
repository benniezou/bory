package com.bory.hrm.organization.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * HRM 组织变更审计日志，对应 hr_org_change_log（只追加，无 del_flag）。
 * <p>
 * Ruling J：该表没有 create_by/create_time/update_by/update_time/remark 审计列，
 * 因此<b>不继承 BaseEntity</b>，按冻结 DDL 独立建模。operate_time 插入时留 null，
 * 由数据库 DEFAULT CURRENT_TIMESTAMP 填充（BORY 时间口径为北京时间）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_org_change_log")
public class HrOrgChangeLog
{
    /** 日志ID，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 被操作组织ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orgId;

    /** 变更类型：CREATE_ROOT/CREATE/MOVE/UPDATE/STATUS/DELETE */
    private String changeType;

    /** 变更前快照（JSON） */
    private String beforeSnapshot;

    /** 变更后快照（JSON） */
    private String afterSnapshot;

    /** 变更原因 */
    private String reason;

    /** 操作人（sys_user.user_id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 链路追踪ID */
    private String traceId;

    /** 操作时间（DB DEFAULT CURRENT_TIMESTAMP） */
    private LocalDateTime operateTime;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public Long getOrgId()
    {
        return orgId;
    }

    public void setOrgId(Long orgId)
    {
        this.orgId = orgId;
    }

    public String getChangeType()
    {
        return changeType;
    }

    public void setChangeType(String changeType)
    {
        this.changeType = changeType;
    }

    public String getBeforeSnapshot()
    {
        return beforeSnapshot;
    }

    public void setBeforeSnapshot(String beforeSnapshot)
    {
        this.beforeSnapshot = beforeSnapshot;
    }

    public String getAfterSnapshot()
    {
        return afterSnapshot;
    }

    public void setAfterSnapshot(String afterSnapshot)
    {
        this.afterSnapshot = afterSnapshot;
    }

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }

    public Long getOperatorId()
    {
        return operatorId;
    }

    public void setOperatorId(Long operatorId)
    {
        this.operatorId = operatorId;
    }

    public String getTraceId()
    {
        return traceId;
    }

    public void setTraceId(String traceId)
    {
        this.traceId = traceId;
    }

    public LocalDateTime getOperateTime()
    {
        return operateTime;
    }

    public void setOperateTime(LocalDateTime operateTime)
    {
        this.operateTime = operateTime;
    }
}
