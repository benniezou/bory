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
 * 统一业务编码流水号状态 sys_number_sequence
 * <p>
 * 唯一键 (rule_id, sequence_key, period_key) 是并发安全的根：分配走
 * INSERT ... ON DUPLICATE KEY UPDATE 原子递增，同键请求在行锁上串行。
 *
 * @author bory
 */
@TableName("sys_number_sequence")
public class SysNumberSequence implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 id） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 规则版本ID（sys_number_rule.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ruleId;

    /** 流水范围唯一标识（GLOBAL 或 FIELD=value|... 规范化串） */
    private String sequenceKey;

    /** 周期标识 ALL/yyyy/yyyyMM/yyyyMMdd */
    private String periodKey;

    /** 当前已分配的流水值 */
    private Long currentValue;

    /** 版本号（每次递增 +1） */
    private Long version;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date gmtCreate;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("update_time")
    private Date gmtModified;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }

    public String getSequenceKey() { return sequenceKey; }
    public void setSequenceKey(String sequenceKey) { this.sequenceKey = sequenceKey; }

    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }

    public Long getCurrentValue() { return currentValue; }
    public void setCurrentValue(Long currentValue) { this.currentValue = currentValue; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }

    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }

    public Date getGmtModified() { return gmtModified; }
    public void setGmtModified(Date gmtModified) { this.gmtModified = gmtModified; }
}
