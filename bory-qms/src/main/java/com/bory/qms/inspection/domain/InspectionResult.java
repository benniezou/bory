package com.bory.qms.inspection.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 检验测量结果明细，对应数据库表 qm_inspection_result
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_inspection_result")
public class InspectionResult implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验执行单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectionOrderId;

    /** 检验任务项目快照ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskItemId;

    /** 样本序号 */
    private Integer sampleNo;

    /** 数值型测量结果 */
    private BigDecimal resultNumeric;

    /** 文本型测量结果 */
    private String resultText;

    /** 选择型结果代码/值 */
    private String resultOption;

    /** 布尔型结果：1是0否 */
    private Integer resultBoolean;

    /** 单项判定：PASS/FAIL/NA/PENDING */
    private String judgement;

    /** 测量/检验人员ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long measuredBy;

    /** 测量时间 */
    private Date measuredAt;

    /** 检验设备/量具ID，逻辑关联设备模块 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId;

    /** 校准记录ID，逻辑关联设备模块 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long calibrationRecordId;

    /** 结果备注 */
    private String remark;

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

    public Long getInspectionOrderId()
    {
        return inspectionOrderId;
    }

    public void setInspectionOrderId(Long inspectionOrderId)
    {
        this.inspectionOrderId = inspectionOrderId;
    }

    public Long getTaskItemId()
    {
        return taskItemId;
    }

    public void setTaskItemId(Long taskItemId)
    {
        this.taskItemId = taskItemId;
    }

    public Integer getSampleNo()
    {
        return sampleNo;
    }

    public void setSampleNo(Integer sampleNo)
    {
        this.sampleNo = sampleNo;
    }

    public BigDecimal getResultNumeric()
    {
        return resultNumeric;
    }

    public void setResultNumeric(BigDecimal resultNumeric)
    {
        this.resultNumeric = resultNumeric;
    }

    public String getResultText()
    {
        return resultText;
    }

    public void setResultText(String resultText)
    {
        this.resultText = resultText;
    }

    public String getResultOption()
    {
        return resultOption;
    }

    public void setResultOption(String resultOption)
    {
        this.resultOption = resultOption;
    }

    public Integer getResultBoolean()
    {
        return resultBoolean;
    }

    public void setResultBoolean(Integer resultBoolean)
    {
        this.resultBoolean = resultBoolean;
    }

    public String getJudgement()
    {
        return judgement;
    }

    public void setJudgement(String judgement)
    {
        this.judgement = judgement;
    }

    public Long getMeasuredBy()
    {
        return measuredBy;
    }

    public void setMeasuredBy(Long measuredBy)
    {
        this.measuredBy = measuredBy;
    }

    public Date getMeasuredAt()
    {
        return measuredAt;
    }

    public void setMeasuredAt(Date measuredAt)
    {
        this.measuredAt = measuredAt;
    }

    public Long getEquipmentId()
    {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId)
    {
        this.equipmentId = equipmentId;
    }

    public Long getCalibrationRecordId()
    {
        return calibrationRecordId;
    }

    public void setCalibrationRecordId(Long calibrationRecordId)
    {
        this.calibrationRecordId = calibrationRecordId;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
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
