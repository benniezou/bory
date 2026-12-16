package com.bory.qms.Inspection.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 检验任务项目及标准/抽样快照，对应数据库表 qm_inspection_task_item
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_inspection_task_item")
public class InspectionTaskItem implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验任务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskId;

    /** 来源检验方案项目ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planItemId;

    /** 检验项目主数据ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectionItemId;

    /** 项目编码快照 */
    private String itemCodeSnapshot;

    /** 项目名称快照 */
    private String itemNameSnapshot;

    /** 结果数据类型 */
    private String dataType;

    /** 判定方式 */
    private String judgementType;

    /** 检验标准快照 */
    private String standardText;

    /** 目标值快照 */
    private BigDecimal targetValue;

    /** 下限快照 */
    private BigDecimal lowerLimit;

    /** 上限快照 */
    private BigDecimal upperLimit;

    /** 负公差快照 */
    private BigDecimal toleranceMinus;

    /** 正公差快照 */
    private BigDecimal tolerancePlus;

    /** 选项及合格选项快照 */
    private String optionValuesJson;

    /** 单位快照 */
    private String unitCode;

    /** 检验方法快照 */
    private String inspectionMethod;

    /** 抽样方案版本ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long samplingPlanId;

    /** 匹配到的抽样规则ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long samplingRuleId;

    /** 抽样模式快照：FULL/FIXED/PERCENT */
    private String samplingModeSnapshot;

    /** 本任务计算后的样本数 */
    private Integer sampleQty;

    /** 允收数Ac快照 */
    private Integer acceptQty;

    /** 拒收数Re快照 */
    private Integer rejectQty;

    /** 抽样规则完整快照 */
    private String samplingSnapshotJson;

    /** 是否必检 */
    private Integer requiredFlag;

    /** 是否允许NA */
    private Integer allowNa;

    /** 排序号 */
    private Integer sortNo;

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

    public Long getTaskId()
    {
        return taskId;
    }

    public void setTaskId(Long taskId)
    {
        this.taskId = taskId;
    }

    public Long getPlanItemId()
    {
        return planItemId;
    }

    public void setPlanItemId(Long planItemId)
    {
        this.planItemId = planItemId;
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

    public Long getSamplingPlanId()
    {
        return samplingPlanId;
    }

    public void setSamplingPlanId(Long samplingPlanId)
    {
        this.samplingPlanId = samplingPlanId;
    }

    public Long getSamplingRuleId()
    {
        return samplingRuleId;
    }

    public void setSamplingRuleId(Long samplingRuleId)
    {
        this.samplingRuleId = samplingRuleId;
    }

    public String getSamplingModeSnapshot()
    {
        return samplingModeSnapshot;
    }

    public void setSamplingModeSnapshot(String samplingModeSnapshot)
    {
        this.samplingModeSnapshot = samplingModeSnapshot;
    }

    public Integer getSampleQty()
    {
        return sampleQty;
    }

    public void setSampleQty(Integer sampleQty)
    {
        this.sampleQty = sampleQty;
    }

    public Integer getAcceptQty()
    {
        return acceptQty;
    }

    public void setAcceptQty(Integer acceptQty)
    {
        this.acceptQty = acceptQty;
    }

    public Integer getRejectQty()
    {
        return rejectQty;
    }

    public void setRejectQty(Integer rejectQty)
    {
        this.rejectQty = rejectQty;
    }

    public String getSamplingSnapshotJson()
    {
        return samplingSnapshotJson;
    }

    public void setSamplingSnapshotJson(String samplingSnapshotJson)
    {
        this.samplingSnapshotJson = samplingSnapshotJson;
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

    public Date getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt)
    {
        this.createdAt = createdAt;
    }
}
