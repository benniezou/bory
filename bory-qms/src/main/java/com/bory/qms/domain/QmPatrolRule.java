package com.bory.qms.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 生产定时巡检规则，对应数据库表 md_equipment_patrol_rule
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("md_equipment_patrol_rule")
public class QmPatrolRule implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 巡检规则编码 */
    private String ruleCode;

    /** 巡检规则名称 */
    @NotBlank(message = "巡检规则名称必填")
    private String ruleName;

    /** 关联IPQC/OPQC检验方案版本ID */
    @NotNull(message = "巡检规则必须绑定检验方案")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectionPlanId;

    /** 巡检间隔分钟数，必须大于0 */
    @NotNull(message = "巡检间隔分钟数必须大于 0")
    @Min(value = 1, message = "巡检间隔分钟数必须大于 0")
    private Integer intervalMinutes;

    /** 排程锚点：PRODUCTION_START/SHIFT_START/MANUAL_START */
    @Pattern(regexp = "PRODUCTION_START|SHIFT_START|MANUAL_START", message = "排程锚点类型非法")
    private String anchorType;

    /** 首次巡检相对锚点偏移分钟数 */
    @Min(value = 0, message = "首次巡检偏移不能为负数")
    private Integer firstDueOffsetMin;

    /** 允许延迟分钟数 */
    @Min(value = 0, message = "允许延迟分钟数不能为负数")
    private Integer graceMinutes;

    /** 生产线ID，逻辑关联生产模块 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionLineId;

    /** 工作中心ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workCenterId;

    /** 工序ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long processId;

    /** 设备ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId;

    /** 产品物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productId;

    /** 是否启用：1是0否 */
    private Integer enabled;

    /** 规则生效时间 */
    private Date effectiveFrom;

    /** 规则失效时间 */
    private Date effectiveTo;

    /** 创建人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createdBy;

    /** 创建时间 */
    private Date createdAt;

    /** 更新人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updatedBy;

    /** 更新时间 */
    private Date updatedAt;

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

    public Long getInspectionPlanId()
    {
        return inspectionPlanId;
    }

    public void setInspectionPlanId(Long inspectionPlanId)
    {
        this.inspectionPlanId = inspectionPlanId;
    }

    public Integer getIntervalMinutes()
    {
        return intervalMinutes;
    }

    public void setIntervalMinutes(Integer intervalMinutes)
    {
        this.intervalMinutes = intervalMinutes;
    }

    public String getAnchorType()
    {
        return anchorType;
    }

    public void setAnchorType(String anchorType)
    {
        this.anchorType = anchorType;
    }

    public Integer getFirstDueOffsetMin()
    {
        return firstDueOffsetMin;
    }

    public void setFirstDueOffsetMin(Integer firstDueOffsetMin)
    {
        this.firstDueOffsetMin = firstDueOffsetMin;
    }

    public Integer getGraceMinutes()
    {
        return graceMinutes;
    }

    public void setGraceMinutes(Integer graceMinutes)
    {
        this.graceMinutes = graceMinutes;
    }

    public Long getProductionLineId()
    {
        return productionLineId;
    }

    public void setProductionLineId(Long productionLineId)
    {
        this.productionLineId = productionLineId;
    }

    public Long getWorkCenterId()
    {
        return workCenterId;
    }

    public void setWorkCenterId(Long workCenterId)
    {
        this.workCenterId = workCenterId;
    }

    public Long getProcessId()
    {
        return processId;
    }

    public void setProcessId(Long processId)
    {
        this.processId = processId;
    }

    public Long getEquipmentId()
    {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId)
    {
        this.equipmentId = equipmentId;
    }

    public Long getProductId()
    {
        return productId;
    }

    public void setProductId(Long productId)
    {
        this.productId = productId;
    }

    public Integer getEnabled()
    {
        return enabled;
    }

    public void setEnabled(Integer enabled)
    {
        this.enabled = enabled;
    }

    public Date getEffectiveFrom()
    {
        return effectiveFrom;
    }

    public void setEffectiveFrom(Date effectiveFrom)
    {
        this.effectiveFrom = effectiveFrom;
    }

    public Date getEffectiveTo()
    {
        return effectiveTo;
    }

    public void setEffectiveTo(Date effectiveTo)
    {
        this.effectiveTo = effectiveTo;
    }

    public Long getCreatedBy()
    {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy)
    {
        this.createdBy = createdBy;
    }

    public Date getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt)
    {
        this.createdAt = createdAt;
    }

    public Long getUpdatedBy()
    {
        return updatedBy;
    }

    public void setUpdatedBy(Long updatedBy)
    {
        this.updatedBy = updatedBy;
    }

    public Date getUpdatedAt()
    {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt)
    {
        this.updatedAt = updatedAt;
    }
}
