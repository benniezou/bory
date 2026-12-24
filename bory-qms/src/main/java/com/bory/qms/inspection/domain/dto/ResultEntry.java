package com.bory.qms.inspection.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** 单条样本结果 */
public class ResultEntry
{
    @NotNull(message = "结果条目引用了不属于该任务的项目")
    private Long taskItemId;

    @NotNull(message = "样本序号必须为正整数")
    @Positive(message = "样本序号必须为正整数")
    private Integer sampleNo;
    private BigDecimal resultNumeric;
    private String resultText;
    private String resultOption;
    private Integer resultBoolean;
    private String judgement;
    private String remark;
    private Long equipmentId;
    private Long calibrationRecordId;

    public Long getTaskItemId() { return taskItemId; }
    public void setTaskItemId(Long v) { this.taskItemId = v; }
    public Integer getSampleNo() { return sampleNo; }
    public void setSampleNo(Integer v) { this.sampleNo = v; }
    public BigDecimal getResultNumeric() { return resultNumeric; }
    public void setResultNumeric(BigDecimal v) { this.resultNumeric = v; }
    public String getResultText() { return resultText; }
    public void setResultText(String v) { this.resultText = v; }
    public String getResultOption() { return resultOption; }
    public void setResultOption(String v) { this.resultOption = v; }
    public Integer getResultBoolean() { return resultBoolean; }
    public void setResultBoolean(Integer v) { this.resultBoolean = v; }
    public String getJudgement() { return judgement; }
    public void setJudgement(String v) { this.judgement = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public Long getEquipmentId() { return equipmentId; }
    public void setEquipmentId(Long v) { this.equipmentId = v; }
    public Long getCalibrationRecordId() { return calibrationRecordId; }
    public void setCalibrationRecordId(Long v) { this.calibrationRecordId = v; }
}
