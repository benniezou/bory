package com.bory.pmc.domain.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 计划变更明细视图：old/new 值快照 + 逐行生效痕迹。
 * <p>
 * oldValue/newValue 都是规范化后的文本（数字 scale6、日期 yyyy-MM-dd），
 * 页面直接展示即可，生效结果（appliedFlag/applyTime/applyResult）是排障主证据。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcChangeLineVO
{
    /** 行ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 变更单ID */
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

    /** 变更字段名（实体属性名） */
    private String fieldName;

    /** 变更字段中文名 */
    private String fieldLabel;

    /** 变更前值（服务端读目标对象当前值生成） */
    private String oldValue;

    /** 变更后值（规范化文本） */
    private String newValue;

    /** 是否已生效：0否 1是 */
    private Boolean appliedFlag;

    /** 生效时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime applyTime;

    /** 生效结果（成功说明或失败原因） */
    private String applyResult;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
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
