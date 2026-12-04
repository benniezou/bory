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
 * 业务编码规则表 sys_code_rule（文档 §6.2）
 * <p>
 * 雪花主键只做库内关联，给人看的那一段编码由编码中心按 prefix + 日期段 + 流水拼出。
 * 列清单与 sql/review/01_code_center_ddl.sql 逐列对齐：本表没有 create_by/update_by/remark/del_flag，
 * 所以这里不继承 BaseEntity——继承了 MP 的自动 SQL 就会把那几列拼进 INSERT/UPDATE 清单，
 * 运行期报 Unknown column（编译期无感）。
 * 规则行由人工维护 + 种子脚本初始化，业务侧只读。
 *
 * @author bory
 */
@TableName("sys_code_rule")
public class SysCodeRule implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 规则主键（雪花 id，必须按字符串下发：19 位 Long 超出 JS Number.MAX_SAFE_INTEGER） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 规则标识（MATERIAL/BOM/CUSTOMER……业务侧按它取号） */
    private String ruleCode;

    /** 规则名称 */
    private String ruleName;

    /** 编码前缀 */
    private String prefix;

    /** 日期段格式（yyyyMM、yyyyMMdd……配置化，不写死在 Java 里） */
    private String dateFormat;

    /** 流水位数 */
    private Integer sequenceLength;

    /** 重置周期（NEVER/YEAR/MONTH/DAY） */
    private String resetType;

    /** 状态（0启用 1停用） */
    private String status;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date gmtCreate;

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

    public String getRuleName()
    {
        return ruleName;
    }

    public void setRuleName(String ruleName)
    {
        this.ruleName = ruleName;
    }

    public String getPrefix()
    {
        return prefix;
    }

    public void setPrefix(String prefix)
    {
        this.prefix = prefix;
    }

    public String getDateFormat()
    {
        return dateFormat;
    }

    public void setDateFormat(String dateFormat)
    {
        this.dateFormat = dateFormat;
    }

    public Integer getSequenceLength()
    {
        return sequenceLength;
    }

    public void setSequenceLength(Integer sequenceLength)
    {
        this.sequenceLength = sequenceLength;
    }

    public String getResetType()
    {
        return resetType;
    }

    public void setResetType(String resetType)
    {
        this.resetType = resetType;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Date getGmtCreate()
    {
        return gmtCreate;
    }

    public void setGmtCreate(Date gmtCreate)
    {
        this.gmtCreate = gmtCreate;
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
            .append("ruleName", getRuleName())
            .append("prefix", getPrefix())
            .append("dateFormat", getDateFormat())
            .append("sequenceLength", getSequenceLength())
            .append("resetType", getResetType())
            .append("status", getStatus())
            .append("gmtCreate", getGmtCreate())
            .append("gmtModified", getGmtModified())
            .toString();
    }
}
