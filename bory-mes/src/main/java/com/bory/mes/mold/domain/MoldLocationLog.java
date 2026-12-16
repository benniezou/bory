package com.bory.mes.mold.domain;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 模具位置变更记录，对应表 mold_location_log（只追加）
 *
 * @author bory
 * @date 2026-12-05
 */
@TableName("mold_location_log")
public class MoldLocationLog
{
    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 模具ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldId;

    /** 原地点ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long beforeSiteId;

    /** 原地点全路径快照 */
    private String beforeSiteName;

    /** 新地点ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long afterSiteId;

    /** 新地点全路径快照 */
    private String afterSiteName;

    /** 变更原因 */
    private String changeReason;

    /** 来源业务类型 */
    private String sourceType;

    /** 来源单据ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceId;

    /** 操作人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 创建人 */
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createBy;

    /** 变更时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public Long getBeforeSiteId() { return beforeSiteId; }
    public void setBeforeSiteId(Long beforeSiteId) { this.beforeSiteId = beforeSiteId; }

    public String getBeforeSiteName() { return beforeSiteName; }
    public void setBeforeSiteName(String beforeSiteName) { this.beforeSiteName = beforeSiteName; }

    public Long getAfterSiteId() { return afterSiteId; }
    public void setAfterSiteId(Long afterSiteId) { this.afterSiteId = afterSiteId; }

    public String getAfterSiteName() { return afterSiteName; }
    public void setAfterSiteName(String afterSiteName) { this.afterSiteName = afterSiteName; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
}
