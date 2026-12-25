package com.bory.hrm.position.domain;

import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * HRM 岗位上下级关系，对应 hr_position_relation。
 * <p>
 * 关系按生效期间 {@code [effectiveStartDate, effectiveEndDate)} 描述岗位结构（end 为 NULL 表示长期）：
 * parent_position_id / child_position_id 为逻辑引用 hr_position（不建外键），创建后不可变更；
 * effective_end_date / remark 可空列声明 ALWAYS 以支持编辑清空（BORY 全表单 PUT 惯例）。
 * </p>
 *
 * @author bory
 * @date 2026-12-25
 */
@TableName("hr_position_relation")
public class PositionRelation extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID) @JsonSerialize(using = ToStringSerializer.class) private Long id;
    @JsonSerialize(using = ToStringSerializer.class) private Long companyId;
    @JsonSerialize(using = ToStringSerializer.class) private Long parentPositionId;
    @JsonSerialize(using = ToStringSerializer.class) private Long childPositionId;
    private String relationType;
    private LocalDate effectiveStartDate;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private LocalDate effectiveEndDate;
    private String status;
    @TableField(value = "remark", updateStrategy = FieldStrategy.ALWAYS) private String remark;
    @TableLogic(value = "0", delval = "2") private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getParentPositionId() { return parentPositionId; }
    public void setParentPositionId(Long parentPositionId) { this.parentPositionId = parentPositionId; }
    public Long getChildPositionId() { return childPositionId; }
    public void setChildPositionId(Long childPositionId) { this.childPositionId = childPositionId; }
    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
    public LocalDate getEffectiveStartDate() { return effectiveStartDate; }
    public void setEffectiveStartDate(LocalDate effectiveStartDate) { this.effectiveStartDate = effectiveStartDate; }
    public LocalDate getEffectiveEndDate() { return effectiveEndDate; }
    public void setEffectiveEndDate(LocalDate effectiveEndDate) { this.effectiveEndDate = effectiveEndDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    @Override public String getRemark() { return remark; }
    @Override public void setRemark(String remark) { this.remark = remark; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
