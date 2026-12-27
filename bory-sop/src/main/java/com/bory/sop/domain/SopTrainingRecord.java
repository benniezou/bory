package com.bory.sop.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.util.Date;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
/**
 * SOP培训事实 sop_training_record（规格 §3.1.13）：资格权威在 prod_employee_skill，本表不判资格。
 */
@TableName("sop_training_record")
public class SopTrainingRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 培训记录编号，编码中心 SOP_TRAINING，uk */
    private String trainingRecordCode;

    /** 受训员工ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /** 培训版本ID（单列FK→sop_version） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopVersionId;

    /** 培训轮次，uk(employee_id,sop_version_id,train_round) */
    private Integer trainRound;

    /** 来源：INTERNAL/EXTERNAL（字典 sop_train_source） */
    private String trainSource;

    /** 讲师ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long trainerId;

    /** 培训类型（字典 sop_training_type，DB只限长度） */
    private String trainingType;

    /** 来源单据类型（字典放宽） */
    private String sourceBusinessType;

    /** 来源单据ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceBusinessId;

    /** 培训时间（补录不得早于培训） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date trainingTime;

    /** 有效期；到点由定时任务更新资格 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date validUntil;

    /** 考核成绩（百分制 0-100） */
    private BigDecimal assessmentScore;

    /** 培训结果：PASS/FAIL（与签收互不写） */
    private String trainingResult;

    /** 考核结论 */
    private String conclusion;

    /** 证据类型（三列同空同非空） */
    private String evidenceType;

    /** 证据引用（本体走DMS） */
    private String evidenceRef;

    /** 证据哈希 */
    private String evidenceHash;

    /** 登记人（业务语义列：代录≠create_by） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recordedBy;

    /** 登记时间（业务语义列） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date recordedTime;

    /** 训练时点内容断言（CHAR(64)） */
    private String sopContentHash;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private Integer isDeleted;

    /** 乐观锁版本号 */
    @Version
    private Integer version;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getTrainingRecordCode()
    {
        return trainingRecordCode;
    }

    public void setTrainingRecordCode(String trainingRecordCode)
    {
        this.trainingRecordCode = trainingRecordCode;
    }
    public Long getEmployeeId()
    {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId)
    {
        this.employeeId = employeeId;
    }
    public Long getSopVersionId()
    {
        return sopVersionId;
    }

    public void setSopVersionId(Long sopVersionId)
    {
        this.sopVersionId = sopVersionId;
    }
    public Integer getTrainRound()
    {
        return trainRound;
    }

    public void setTrainRound(Integer trainRound)
    {
        this.trainRound = trainRound;
    }
    public String getTrainSource()
    {
        return trainSource;
    }

    public void setTrainSource(String trainSource)
    {
        this.trainSource = trainSource;
    }
    public Long getTrainerId()
    {
        return trainerId;
    }

    public void setTrainerId(Long trainerId)
    {
        this.trainerId = trainerId;
    }
    public String getTrainingType()
    {
        return trainingType;
    }

    public void setTrainingType(String trainingType)
    {
        this.trainingType = trainingType;
    }
    public String getSourceBusinessType()
    {
        return sourceBusinessType;
    }

    public void setSourceBusinessType(String sourceBusinessType)
    {
        this.sourceBusinessType = sourceBusinessType;
    }
    public Long getSourceBusinessId()
    {
        return sourceBusinessId;
    }

    public void setSourceBusinessId(Long sourceBusinessId)
    {
        this.sourceBusinessId = sourceBusinessId;
    }
    public Date getTrainingTime()
    {
        return trainingTime;
    }

    public void setTrainingTime(Date trainingTime)
    {
        this.trainingTime = trainingTime;
    }
    public Date getValidUntil()
    {
        return validUntil;
    }

    public void setValidUntil(Date validUntil)
    {
        this.validUntil = validUntil;
    }
    public BigDecimal getAssessmentScore()
    {
        return assessmentScore;
    }

    public void setAssessmentScore(BigDecimal assessmentScore)
    {
        this.assessmentScore = assessmentScore;
    }
    public String getTrainingResult()
    {
        return trainingResult;
    }

    public void setTrainingResult(String trainingResult)
    {
        this.trainingResult = trainingResult;
    }
    public String getConclusion()
    {
        return conclusion;
    }

    public void setConclusion(String conclusion)
    {
        this.conclusion = conclusion;
    }
    public String getEvidenceType()
    {
        return evidenceType;
    }

    public void setEvidenceType(String evidenceType)
    {
        this.evidenceType = evidenceType;
    }
    public String getEvidenceRef()
    {
        return evidenceRef;
    }

    public void setEvidenceRef(String evidenceRef)
    {
        this.evidenceRef = evidenceRef;
    }
    public String getEvidenceHash()
    {
        return evidenceHash;
    }

    public void setEvidenceHash(String evidenceHash)
    {
        this.evidenceHash = evidenceHash;
    }
    public Long getRecordedBy()
    {
        return recordedBy;
    }

    public void setRecordedBy(Long recordedBy)
    {
        this.recordedBy = recordedBy;
    }
    public Date getRecordedTime()
    {
        return recordedTime;
    }

    public void setRecordedTime(Date recordedTime)
    {
        this.recordedTime = recordedTime;
    }
    public String getSopContentHash()
    {
        return sopContentHash;
    }

    public void setSopContentHash(String sopContentHash)
    {
        this.sopContentHash = sopContentHash;
    }
    public Integer getIsDeleted()
    {
        return isDeleted;
    }

    public void setIsDeleted(Integer isDeleted)
    {
        this.isDeleted = isDeleted;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }
}
