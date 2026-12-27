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
 * ESOP 步骤追加式提交/测量明细（mes_esop_execution_step_detail，规格 §3.2.6 尾注 + D24/C17）。
 * <p>
 * FE-07 K01 反向硬约束：一步一行装不下「首次失败+重提成功」与「重测不覆盖原值」，
 * 每次提交追加一行（submission_no 链内递增），与主表最终裁决行并存；追加式，不 UPDATE 历史行。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("mes_esop_execution_step_detail")
public class MesEsopExecutionStepDetail extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long executionStepId;

    /** 提交序号（链内递增，排序用序号不用时间） */
    private Integer submissionNo;

    /** 本次实测值（原始值永不覆盖，H04） */
    private String measuredValue;
    private String unit;
    private String paramCheckResult;
    private String resultStatus;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submittedAt;

    /** 本次提交挂的证据引用（无 FK 强制） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long evidenceId;

    @Version
    @TableField("version")
    private Integer version;

    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getExecutionStepId() { return executionStepId; }
    public void setExecutionStepId(Long executionStepId) { this.executionStepId = executionStepId; }

    public Integer getSubmissionNo() { return submissionNo; }
    public void setSubmissionNo(Integer submissionNo) { this.submissionNo = submissionNo; }

    public String getMeasuredValue() { return measuredValue; }
    public void setMeasuredValue(String measuredValue) { this.measuredValue = measuredValue; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getParamCheckResult() { return paramCheckResult; }
    public void setParamCheckResult(String paramCheckResult) { this.paramCheckResult = paramCheckResult; }

    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public Long getEvidenceId() { return evidenceId; }
    public void setEvidenceId(Long evidenceId) { this.evidenceId = evidenceId; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
