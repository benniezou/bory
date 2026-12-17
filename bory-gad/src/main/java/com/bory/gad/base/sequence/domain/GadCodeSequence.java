package com.bory.gad.base.sequence.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 公共编码流水（表 gad_code_sequence，批次 01 公共基础表）。
 *
 * <p>(sequence_key, sequence_scope) 唯一；sequence_scope 取值 GLOBAL/COMPANY，
 * GLOBAL 时 company_id 为空；current_value 只增不减，编码生成后不回收。
 */
@TableName("gad_code_sequence")
public class GadCodeSequence implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 流水类型编码 */
    @TableField("sequence_key")
    private String sequenceKey;

    /** 流水范围：GLOBAL 或 COMPANY */
    @TableField("sequence_scope")
    private String sequenceScope;

    /** 公司ID，集团级流水为空 */
    @TableField("company_id")
    private Long companyId;

    /** 编码前缀 */
    @TableField("code_prefix")
    private String codePrefix;

    /** 当前流水值 */
    @TableField("current_value")
    private Long currentValue;

    /** 递增步长 */
    @TableField("step_value")
    private Integer stepValue;

    /** 乐观锁版本 */
    @TableField("version_no")
    private Integer versionNo;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSequenceKey() { return sequenceKey; }
    public void setSequenceKey(String sequenceKey) { this.sequenceKey = sequenceKey; }
    public String getSequenceScope() { return sequenceScope; }
    public void setSequenceScope(String sequenceScope) { this.sequenceScope = sequenceScope; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getCodePrefix() { return codePrefix; }
    public void setCodePrefix(String codePrefix) { this.codePrefix = codePrefix; }
    public Long getCurrentValue() { return currentValue; }
    public void setCurrentValue(Long currentValue) { this.currentValue = currentValue; }
    public Integer getStepValue() { return stepValue; }
    public void setStepValue(Integer stepValue) { this.stepValue = stepValue; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
