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
 * 统一业务编码规则片段 sys_number_rule_segment
 * <p>
 * 只在本表没有 update_time/create_by/update_by/del_flag，故不继承 BaseEntity
 * （否则 MP 自动 SQL 会拼上不存在的列）。片段随规则版本一起发布，发布后不再修改。
 *
 * @author bory
 */
@TableName("sys_number_rule_segment")
public class SysNumberRuleSegment implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 id） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 规则版本ID（sys_number_rule.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ruleId;

    /** 片段标识（规则内唯一） */
    private String segmentCode;

    /** 片段名称 */
    private String segmentName;

    /** 片段类型 FIXED/DATE/COMPANY/SITE/DEPARTMENT/FIELD/CATEGORY/MAPPING/SEQUENCE/SEPARATOR */
    private String segmentType;

    /** 固定文本或配置值（FIXED 文本 / SEPARATOR 分隔符） */
    private String segmentValue;

    /** 业务字段标识 */
    private String sourceField;

    /** 格式化表达式（DATE 日期格式） */
    private String formatPattern;

    /** 映射配置 JSON */
    private String mappingConfig;

    /** 排列顺序（从 1 开始） */
    private Integer segmentOrder;

    /** 是否启用 1启用 0停用 */
    private Integer enabled;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date gmtCreate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }

    public String getSegmentCode() { return segmentCode; }
    public void setSegmentCode(String segmentCode) { this.segmentCode = segmentCode; }

    public String getSegmentName() { return segmentName; }
    public void setSegmentName(String segmentName) { this.segmentName = segmentName; }

    public String getSegmentType() { return segmentType; }
    public void setSegmentType(String segmentType) { this.segmentType = segmentType; }

    public String getSegmentValue() { return segmentValue; }
    public void setSegmentValue(String segmentValue) { this.segmentValue = segmentValue; }

    public String getSourceField() { return sourceField; }
    public void setSourceField(String sourceField) { this.sourceField = sourceField; }

    public String getFormatPattern() { return formatPattern; }
    public void setFormatPattern(String formatPattern) { this.formatPattern = formatPattern; }

    public String getMappingConfig() { return mappingConfig; }
    public void setMappingConfig(String mappingConfig) { this.mappingConfig = mappingConfig; }

    public Integer getSegmentOrder() { return segmentOrder; }
    public void setSegmentOrder(Integer segmentOrder) { this.segmentOrder = segmentOrder; }

    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }
}
