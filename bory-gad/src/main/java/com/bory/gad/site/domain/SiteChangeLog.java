package com.bory.gad.site.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 地点变更审计日志实体，对应数据库表 gad_site_change_log
 * <p>
 * 只追加、不可修改、不可删除：Service 层只调用 insert/select，
 * 库层另有 BEFORE UPDATE / BEFORE DELETE 触发器兜底（见 gad_site_change_log DDL）。
 * 因此本实体不继承 BaseEntity，也不声明 @TableLogic。
 * 变更前后快照存 JSON 字符串，前端按原文格式化展示。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("gad_site_change_log")
public class SiteChangeLog implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 日志主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 地点ID */
    private Long siteId;

    /** 地点编码快照 */
    private String siteCode;

    /** 操作类型：CREATE/UPDATE/MOVE/ENABLE/DISABLE/DELETE/USAGE_CHANGE */
    private String operationType;

    /** 变更前快照（JSON） */
    private String beforeSnapshot;

    /** 变更后快照（JSON） */
    private String afterSnapshot;

    /** 变更原因 */
    private String changeReason;

    /** 操作人 */
    private String operator;

    /** 操作时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date operateTime;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getSiteId()
    {
        return siteId;
    }

    public void setSiteId(Long siteId)
    {
        this.siteId = siteId;
    }

    public String getSiteCode()
    {
        return siteCode;
    }

    public void setSiteCode(String siteCode)
    {
        this.siteCode = siteCode;
    }

    public String getOperationType()
    {
        return operationType;
    }

    public void setOperationType(String operationType)
    {
        this.operationType = operationType;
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

    public String getChangeReason()
    {
        return changeReason;
    }

    public void setChangeReason(String changeReason)
    {
        this.changeReason = changeReason;
    }

    public String getOperator()
    {
        return operator;
    }

    public void setOperator(String operator)
    {
        this.operator = operator;
    }

    public Date getOperateTime()
    {
        return operateTime;
    }

    public void setOperateTime(Date operateTime)
    {
        this.operateTime = operateTime;
    }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("siteId", getSiteId())
                .append("siteCode", getSiteCode())
                .append("operationType", getOperationType())
                .append("changeReason", getChangeReason())
                .append("operator", getOperator())
                .append("operateTime", getOperateTime())
                .toString();
    }
}
