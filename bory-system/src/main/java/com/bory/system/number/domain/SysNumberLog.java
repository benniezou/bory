package com.bory.system.number.domain;

import java.io.Serializable;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 统一业务编码生成日志 sys_number_log
 * <p>
 * 记录每次成功发号使用的规则版本与会话上下文，是「历史单据为什么是这个号」的唯一依据。
 * 表只有 create_time，无 update_time/del_flag，故不继承 BaseEntity。
 *
 * @author bory
 */
@TableName("sys_number_log")
public class SysNumberLog implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 id） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 使用的规则版本ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ruleId;

    /** 规则标识 */
    private String ruleCode;

    /** 规则版本 */
    private Integer ruleVersion;

    /** 业务类型 */
    private String businessType;

    /** 业务数据雪花ID（取号时业务尚未落库可为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long businessId;

    /** 生成的业务编码 */
    private String businessCode;

    /** 本次分配的流水号 */
    private Long sequenceValue;

    /** 流水范围 */
    private String sequenceKey;

    /** 流水周期 */
    private String periodKey;

    /** 生成时业务上下文快照 JSON */
    private String contextSnapshot;

    /** 生成时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date gmtCreate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }

    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }

    public Integer getRuleVersion() { return ruleVersion; }
    public void setRuleVersion(Integer ruleVersion) { this.ruleVersion = ruleVersion; }

    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }

    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }

    public String getBusinessCode() { return businessCode; }
    public void setBusinessCode(String businessCode) { this.businessCode = businessCode; }

    public Long getSequenceValue() { return sequenceValue; }
    public void setSequenceValue(Long sequenceValue) { this.sequenceValue = sequenceValue; }

    public String getSequenceKey() { return sequenceKey; }
    public void setSequenceKey(String sequenceKey) { this.sequenceKey = sequenceKey; }

    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }

    public String getContextSnapshot() { return contextSnapshot; }
    public void setContextSnapshot(String contextSnapshot) { this.contextSnapshot = contextSnapshot; }

    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }
}
