package com.bory.qms.Inspection.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 检验方案项目及标准，对应数据库表 qm_inspection_plan_item
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_inspection_plan_item")
public class InspectionPlanItem implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验方案版本ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 检验项目主数据ID */
    @NotNull(message = "检验方案项目缺少检验项目ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectionItemId;

    /** 检验项目编码快照 */
    private String itemCodeSnapshot;

    /** 检验项目名称快照 */
    private String itemNameSnapshot;

    /** 结果数据类型：NUMERIC/TEXT/OPTION/BOOLEAN */
    private String dataType;

    /** 判定方式：RANGE/EXACT/OPTIONS/TEXT/BOOLEAN/MANUAL */
    @NotBlank(message = "方案项目缺少判定方式")
    private String judgementType;

    /** 检验标准/文字要求快照 */
    private String standardText;

    /** 目标值 */
    private BigDecimal targetValue;

    /** 下限 */
    private BigDecimal lowerLimit;

    /** 上限 */
    private BigDecimal upperLimit;

    /** 负公差 */
    private BigDecimal toleranceMinus;

    /** 正公差 */
    private BigDecimal tolerancePlus;

    /** 选项值及合格选项配置 */
    private String optionValuesJson;

    /** 计量单位 */
    private String unitCode;

    /** 检验方法 */
    private String inspectionMethod;

    /** 是否要求检验设备/量具 */
    private Integer instrumentRequired;

    /** 该项目使用的抽样方案版本ID；为空时使用任务默认全检策略 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long samplingPlanId;

    /** 是否必检：1是0否 */
    private Integer requiredFlag;

    /** 是否允许不适用NA */
    private Integer allowNa;

    /** 检验项目顺序 */
    private Integer sortNo;

    /** 创建人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createdBy;

    /** 创建时间 */
    private Date createdAt;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getPlanId()
    {
        return planId;
    }

    public void setPlanId(Long planId)
    {
        this.planId = planId;
    }

    public Long getInspectionItemId()
    {
        return inspectionItemId;
    }

    public void setInspectionItemId(Long inspectionItemId)
    {
        this.inspectionItemId = inspectionItemId;
    }

    public String getItemCodeSnapshot()
    {
        return itemCodeSnapshot;
    }

    public void setItemCodeSnapshot(String itemCodeSnapshot)
    {
        this.itemCodeSnapshot = itemCodeSnapshot;
    }

    public String getItemNameSnapshot()
    {
        return itemNameSnapshot;
    }

    public void setItemNameSnapshot(String itemNameSnapshot)
    {
        this.itemNameSnapshot = itemNameSnapshot;
    }

    public String getDataType()
    {
        return dataType;
    }

    public void setDataType(String dataType)
    {
        this.dataType = dataType;
    }

    public String getJudgementType()
    {
        return judgementType;
    }

    public void setJudgementType(String judgementType)
    {
        this.judgementType = judgementType;
    }

    public String getStandardText()
    {
        return standardText;
    }

    public void setStandardText(String standardText)
    {
        this.standardText = standardText;
    }

    public BigDecimal getTargetValue()
    {
        return targetValue;
    }

    public void setTargetValue(BigDecimal targetValue)
    {
        this.targetValue = targetValue;
    }

    public BigDecimal getLowerLimit()
    {
        return lowerLimit;
    }

    public void setLowerLimit(BigDecimal lowerLimit)
    {
        this.lowerLimit = lowerLimit;
    }

    public BigDecimal getUpperLimit()
    {
        return upperLimit;
    }

    public void setUpperLimit(BigDecimal upperLimit)
    {
        this.upperLimit = upperLimit;
    }

    public BigDecimal getToleranceMinus()
    {
        return toleranceMinus;
    }

    public void setToleranceMinus(BigDecimal toleranceMinus)
    {
        this.toleranceMinus = toleranceMinus;
    }

    public BigDecimal getTolerancePlus()
    {
        return tolerancePlus;
    }

    public void setTolerancePlus(BigDecimal tolerancePlus)
    {
        this.tolerancePlus = tolerancePlus;
    }

    public String getOptionValuesJson()
    {
        return optionValuesJson;
    }

    public void setOptionValuesJson(String optionValuesJson)
    {
        this.optionValuesJson = optionValuesJson;
    }

    public String getUnitCode()
    {
        return unitCode;
    }

    public void setUnitCode(String unitCode)
    {
        this.unitCode = unitCode;
    }

    public String getInspectionMethod()
    {
        return inspectionMethod;
    }

    public void setInspectionMethod(String inspectionMethod)
    {
        this.inspectionMethod = inspectionMethod;
    }

    public Integer getInstrumentRequired()
    {
        return instrumentRequired;
    }

    public void setInstrumentRequired(Integer instrumentRequired)
    {
        this.instrumentRequired = instrumentRequired;
    }

    public Long getSamplingPlanId()
    {
        return samplingPlanId;
    }

    public void setSamplingPlanId(Long samplingPlanId)
    {
        this.samplingPlanId = samplingPlanId;
    }

    public Integer getRequiredFlag()
    {
        return requiredFlag;
    }

    public void setRequiredFlag(Integer requiredFlag)
    {
        this.requiredFlag = requiredFlag;
    }

    public Integer getAllowNa()
    {
        return allowNa;
    }

    public void setAllowNa(Integer allowNa)
    {
        this.allowNa = allowNa;
    }

    public Integer getSortNo()
    {
        return sortNo;
    }

    public void setSortNo(Integer sortNo)
    {
        this.sortNo = sortNo;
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
}
