package com.bory.pmc.domain;

import java.time.LocalDateTime;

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
 * PMC 计划变更明细（变更前/后值快照），对应表 pmc_change_line
 * <p>
 * 审计记录，不做逻辑删除，也没有 update_* 列（写入后不再改，只回写 applied_flag/apply_*），
 * 因此与 pmc_mps_demand_rel 一样不继承 BaseEntity。
 * fieldName 存实体属性名（如 planQty / planStartDate），生效时按字段名分派写回，
 * 避免把字段名拼进 SQL。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_change_line")
public class PmcChangeLine
{
    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 变更单ID（pmc_change_order.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long changeId;

    /** 行号（10步进） */
    private Integer lineNo;

    /** 被变更对象类型：MPS_LINE/SCHEDULE_TASK */
    private String bizType;

    /** 被变更对象ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 被变更对象单号快照 */
    private String bizNo;

    /** 变更字段名（实体属性名，如 planQty / planStartDate） */
    private String fieldName;

    /** 变更字段中文名 */
    private String fieldLabel;

    /** 变更前值（文本快照） */
    private String oldValue;

    /** 变更后值（文本快照） */
    private String newValue;

    /** 是否已生效：0否 1是 */
    private Boolean appliedFlag;

    /** 生效时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime applyTime;

    /** 生效结果 */
    private String applyResult;

    /** 创建者 */
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private LocalDateTime createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getChangeId() { return changeId; }
    public void setChangeId(Long changeId) { this.changeId = changeId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }

    public Long getBizId() { return bizId; }
    public void setBizId(Long bizId) { this.bizId = bizId; }

    public String getBizNo() { return bizNo; }
    public void setBizNo(String bizNo) { this.bizNo = bizNo; }

    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }

    public String getFieldLabel() { return fieldLabel; }
    public void setFieldLabel(String fieldLabel) { this.fieldLabel = fieldLabel; }

    public String getOldValue() { return oldValue; }
    public void setOldValue(String oldValue) { this.oldValue = oldValue; }

    public String getNewValue() { return newValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }

    public Boolean getAppliedFlag() { return appliedFlag; }
    public void setAppliedFlag(Boolean appliedFlag) { this.appliedFlag = appliedFlag; }

    public LocalDateTime getApplyTime() { return applyTime; }
    public void setApplyTime(LocalDateTime applyTime) { this.applyTime = applyTime; }

    public String getApplyResult() { return applyResult; }
    public void setApplyResult(String applyResult) { this.applyResult = applyResult; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
