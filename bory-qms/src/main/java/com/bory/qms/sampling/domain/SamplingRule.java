package com.bory.qms.sampling.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 自定义抽样规则明细（批量区间及Ac/Re），对应数据库表 qm_sampling_rule
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_sampling_rule")
public class SamplingRule implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 抽样方案版本ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long samplingPlanId;

    /** 规则序号 */
    private String ruleNo;

    /** 批量下限，含本值 */
    @NotNull(message = "规则的批量下限不能为空")
    @DecimalMin(value = "0", message = "规则的批量下限不能为负数")
    private BigDecimal lotQtyMin;

    /** 批量上限，含本值；NULL表示无上限 */
    private BigDecimal lotQtyMax;

    /** 样本量模式：FULL/FIXED/PERCENT */
    @NotBlank(message = "样本量模式非法")
    @Pattern(regexp = "FULL|FIXED|PERCENT", message = "样本量模式非法")
    private String sampleSizeMode;

    /** FIXED为固定样本数；PERCENT为百分比；FULL时为空 */
    private BigDecimal sampleSizeValue;

    /** 最小样本数（百分比计算后取值下限） */
    @NotNull(message = "规则的最小样本数必须大于等于 1")
    @Min(value = 1, message = "规则的最小样本数必须大于等于 1")
    private Integer minSampleQty;

    /** 最大样本数，NULL表示不限制；不得超过批量 */
    private Integer maxSampleQty;

    /** 允收缺陷数Ac */
    @NotNull(message = "规则的允收数 Ac 不能为负数")
    @Min(value = 0, message = "规则的允收数 Ac 不能为负数")
    private Integer acceptQty;

    /** 拒收缺陷数Re */
    @NotNull(message = "规则的拒收数 Re 必须大于允收数 Ac")
    private Integer rejectQty;

    /** 可选AQL标识，仅作方案说明/统计，不代替自定义Ac/Re */
    private String aqlLevel;

    /** 规则说明 */
    private String ruleRemark;

    /** 排序号 */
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

    public Long getSamplingPlanId()
    {
        return samplingPlanId;
    }

    public void setSamplingPlanId(Long samplingPlanId)
    {
        this.samplingPlanId = samplingPlanId;
    }

    public String getRuleNo()
    {
        return ruleNo;
    }

    public void setRuleNo(String ruleNo)
    {
        this.ruleNo = ruleNo;
    }

    public BigDecimal getLotQtyMin()
    {
        return lotQtyMin;
    }

    public void setLotQtyMin(BigDecimal lotQtyMin)
    {
        this.lotQtyMin = lotQtyMin;
    }

    public BigDecimal getLotQtyMax()
    {
        return lotQtyMax;
    }

    public void setLotQtyMax(BigDecimal lotQtyMax)
    {
        this.lotQtyMax = lotQtyMax;
    }

    public String getSampleSizeMode()
    {
        return sampleSizeMode;
    }

    public void setSampleSizeMode(String sampleSizeMode)
    {
        this.sampleSizeMode = sampleSizeMode;
    }

    public BigDecimal getSampleSizeValue()
    {
        return sampleSizeValue;
    }

    public void setSampleSizeValue(BigDecimal sampleSizeValue)
    {
        this.sampleSizeValue = sampleSizeValue;
    }

    public Integer getMinSampleQty()
    {
        return minSampleQty;
    }

    public void setMinSampleQty(Integer minSampleQty)
    {
        this.minSampleQty = minSampleQty;
    }

    public Integer getMaxSampleQty()
    {
        return maxSampleQty;
    }

    public void setMaxSampleQty(Integer maxSampleQty)
    {
        this.maxSampleQty = maxSampleQty;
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

    public String getAqlLevel()
    {
        return aqlLevel;
    }

    public void setAqlLevel(String aqlLevel)
    {
        this.aqlLevel = aqlLevel;
    }

    public String getRuleRemark()
    {
        return ruleRemark;
    }

    public void setRuleRemark(String ruleRemark)
    {
        this.ruleRemark = ruleRemark;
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
