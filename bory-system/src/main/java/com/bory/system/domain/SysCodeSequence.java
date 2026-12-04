package com.bory.system.domain;

import java.io.Serializable;
import java.util.Date;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 业务编码流水表 sys_code_sequence（文档 §6.3）
 * <p>
 * 一行代表「某规则 + 某周期」的当前流水，唯一键是 (rule_code, period_key)，
 * 发号时按这个组合锁行（文档 §6.4 第 3 步），锁粒度就到这一行。
 * 本表由编码中心内部读写，不暴露给业务模块，也没有创建人/备注这类审计列，
 * 所以同样不继承 BaseEntity（列清单要和 sql/review/01_code_center_ddl.sql 对上）。
 *
 * @author bory
 */
@TableName("sys_code_sequence")
public class SysCodeSequence implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 流水主键（雪花 id，由应用侧生成：本表没有 auto_increment） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 规则标识，对应 sys_code_rule.rule_code */
    private String ruleCode;

    /** 周期键（202611、20261126 或 ALL），由 reset_type 推导 */
    private String periodKey;

    /** 当前流水（已发到的号，不是下一个号） */
    private Long currentValue;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("update_time")
    private Date gmtModified;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getRuleCode()
    {
        return ruleCode;
    }

    public void setRuleCode(String ruleCode)
    {
        this.ruleCode = ruleCode;
    }

    public String getPeriodKey()
    {
        return periodKey;
    }

    public void setPeriodKey(String periodKey)
    {
        this.periodKey = periodKey;
    }

    public Long getCurrentValue()
    {
        return currentValue;
    }

    public void setCurrentValue(Long currentValue)
    {
        this.currentValue = currentValue;
    }

    public Date getGmtModified()
    {
        return gmtModified;
    }

    public void setGmtModified(Date gmtModified)
    {
        this.gmtModified = gmtModified;
    }

    @Override
    public String toString() {
        return new ToStringBuilder(this,ToStringStyle.MULTI_LINE_STYLE)
            .append("id", getId())
            .append("ruleCode", getRuleCode())
            .append("periodKey", getPeriodKey())
            .append("currentValue", getCurrentValue())
            .append("gmtModified", getGmtModified())
            .toString();
    }
}
