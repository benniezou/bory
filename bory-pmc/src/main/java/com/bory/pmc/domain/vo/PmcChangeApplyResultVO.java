package com.bory.pmc.domain.vo;

import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 计划变更单「生效」执行结果视图。
 * <p>
 * 生效采用逐行留痕策略：单行失败不中断、已成功行不回滚，
 * 本 VO 是给操作者的即时回执（头汇总 + 逐行结果），最终状态以库里
 * pmc_change_order.effect_status / pmc_change_line.applied_flag 为准。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcChangeApplyResultVO
{
    /** 变更单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long changeId;

    /** 变更单号 */
    private String changeNo;

    /** 执行后的头生效状态：APPLIED/FAILED */
    private String effectStatus;

    /** 本次处理的明细行数（已生效行跳过，不计入） */
    private Integer totalLines;

    /** 本次成功行数 */
    private Integer appliedCount;

    /** 本次失败行数 */
    private Integer failedCount;

    /** 头生效结果说明（失败原因汇总） */
    private String effectMessage;

    /** 逐行结果 */
    private List<LineResult> lines = new ArrayList<>();

    public Long getChangeId() { return changeId; }
    public void setChangeId(Long changeId) { this.changeId = changeId; }

    public String getChangeNo() { return changeNo; }
    public void setChangeNo(String changeNo) { this.changeNo = changeNo; }

    public String getEffectStatus() { return effectStatus; }
    public void setEffectStatus(String effectStatus) { this.effectStatus = effectStatus; }

    public Integer getTotalLines() { return totalLines; }
    public void setTotalLines(Integer totalLines) { this.totalLines = totalLines; }

    public Integer getAppliedCount() { return appliedCount; }
    public void setAppliedCount(Integer appliedCount) { this.appliedCount = appliedCount; }

    public Integer getFailedCount() { return failedCount; }
    public void setFailedCount(Integer failedCount) { this.failedCount = failedCount; }

    public String getEffectMessage() { return effectMessage; }
    public void setEffectMessage(String effectMessage) { this.effectMessage = effectMessage; }

    public List<LineResult> getLines() { return lines; }
    public void setLines(List<LineResult> lines) { this.lines = lines; }

    /** 单行生效结果 */
    public static class LineResult
    {
        /** 行号 */
        private Integer lineNo;

        /** 变更字段名 */
        private String fieldName;

        /** 变更字段中文名 */
        private String fieldLabel;

        /** 是否已生效 */
        private Boolean appliedFlag;

        /** 生效结果（成功说明或失败原因） */
        private String applyResult;

        public Integer getLineNo() { return lineNo; }
        public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

        public String getFieldName() { return fieldName; }
        public void setFieldName(String fieldName) { this.fieldName = fieldName; }

        public String getFieldLabel() { return fieldLabel; }
        public void setFieldLabel(String fieldLabel) { this.fieldLabel = fieldLabel; }

        public Boolean getAppliedFlag() { return appliedFlag; }
        public void setAppliedFlag(Boolean appliedFlag) { this.appliedFlag = appliedFlag; }

        public String getApplyResult() { return applyResult; }
        public void setApplyResult(String applyResult) { this.applyResult = applyResult; }
    }
}
