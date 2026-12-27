package com.bory.mes.production.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * ESOP 步骤最终裁决（mes_esop_execution_step，规格 §3.2.6）——一行=一步的最终裁决。
 * <p>
 * 进度轴（PENDING/IN_PROGRESS/SUBMITTED）与结果轴（PASS/PARTIAL/WARN_ACK/FAIL/SKIPPED）
 * 两轴并存不合并（FE-05 V01/C15）；多次提交/重测走 mes_esop_execution_step_detail 追加明细
 * （K01/D24，原始值不得覆盖 H04）。参数判定为闭区间 L≤x≤U 后端终判（D21）。
 * SKIPPED 必带授权与原因，安全关键步骤不得跳（G06/D22）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("mes_esop_execution_step")
public class MesEsopExecutionStep extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long executionId;

    /** 冻结版本的 sop_step.id（引用校验，无 FK） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopStepId;

    private Integer stepNo;

    /** 进度轴：PENDING/IN_PROGRESS/SUBMITTED */
    private String progressStatus;

    /** 结果轴：PASS/PARTIAL/WARN_ACK/FAIL/SKIPPED */
    private String resultStatus;

    private String skipReason;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long warnAckBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime warnAckTime;
    private String warnAckReason;

    private String paramCode;
    /** 最终实测值（原始多次值在追加明细） */
    private String measuredValue;
    private String unit;
    /** PASS/FAIL（后端闭区间终判） */
    private String paramCheckResult;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;

    private String stepSnapshotHash;

    /** 必需步骤标记（完成率分母成员：confirm/evidence/safety_critical 计入，快照冻结） */
    private Integer requiredFlag;

    @Version
    @TableField("version")
    private Integer version;

    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }

    public Long getSopStepId() { return sopStepId; }
    public void setSopStepId(Long sopStepId) { this.sopStepId = sopStepId; }

    public Integer getStepNo() { return stepNo; }
    public void setStepNo(Integer stepNo) { this.stepNo = stepNo; }

    public String getProgressStatus() { return progressStatus; }
    public void setProgressStatus(String progressStatus) { this.progressStatus = progressStatus; }

    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }

    public String getSkipReason() { return skipReason; }
    public void setSkipReason(String skipReason) { this.skipReason = skipReason; }

    public Long getWarnAckBy() { return warnAckBy; }
    public void setWarnAckBy(Long warnAckBy) { this.warnAckBy = warnAckBy; }

    public LocalDateTime getWarnAckTime() { return warnAckTime; }
    public void setWarnAckTime(LocalDateTime warnAckTime) { this.warnAckTime = warnAckTime; }

    public String getWarnAckReason() { return warnAckReason; }
    public void setWarnAckReason(String warnAckReason) { this.warnAckReason = warnAckReason; }

    public String getParamCode() { return paramCode; }
    public void setParamCode(String paramCode) { this.paramCode = paramCode; }

    public String getMeasuredValue() { return measuredValue; }
    public void setMeasuredValue(String measuredValue) { this.measuredValue = measuredValue; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getParamCheckResult() { return paramCheckResult; }
    public void setParamCheckResult(String paramCheckResult) { this.paramCheckResult = paramCheckResult; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

    public LocalDateTime getFinishTime() { return finishTime; }
    public void setFinishTime(LocalDateTime finishTime) { this.finishTime = finishTime; }

    public String getStepSnapshotHash() { return stepSnapshotHash; }
    public void setStepSnapshotHash(String stepSnapshotHash) { this.stepSnapshotHash = stepSnapshotHash; }

    public Integer getRequiredFlag() { return requiredFlag; }
    public void setRequiredFlag(Integer requiredFlag) { this.requiredFlag = requiredFlag; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
