package com.bory.qms.capa.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * CAPA效果验证记录，对应数据库表 qm_capa_verification
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_capa_verification")
public class CapaVerification implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** CAPA主表ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long capaId;

    /** 验证记录编号 */
    private String verificationNo;

    /** 验证方法 */
    private String verificationMethod;

    /** 验证通过标准 */
    private String verificationCriteria;

    /** 结果：PASS/FAIL/PENDING */
    private String verificationResult;

    /** 验证说明 */
    private String verificationComment;

    /** 验证人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long verifiedBy;

    /** 验证时间 */
    private Date verifiedAt;

    /** 后续复查日期 */
    private Date nextReviewDate;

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

    public Long getCapaId()
    {
        return capaId;
    }

    public void setCapaId(Long capaId)
    {
        this.capaId = capaId;
    }

    public String getVerificationNo()
    {
        return verificationNo;
    }

    public void setVerificationNo(String verificationNo)
    {
        this.verificationNo = verificationNo;
    }

    public String getVerificationMethod()
    {
        return verificationMethod;
    }

    public void setVerificationMethod(String verificationMethod)
    {
        this.verificationMethod = verificationMethod;
    }

    public String getVerificationCriteria()
    {
        return verificationCriteria;
    }

    public void setVerificationCriteria(String verificationCriteria)
    {
        this.verificationCriteria = verificationCriteria;
    }

    public String getVerificationResult()
    {
        return verificationResult;
    }

    public void setVerificationResult(String verificationResult)
    {
        this.verificationResult = verificationResult;
    }

    public String getVerificationComment()
    {
        return verificationComment;
    }

    public void setVerificationComment(String verificationComment)
    {
        this.verificationComment = verificationComment;
    }

    public Long getVerifiedBy()
    {
        return verifiedBy;
    }

    public void setVerifiedBy(Long verifiedBy)
    {
        this.verifiedBy = verifiedBy;
    }

    public Date getVerifiedAt()
    {
        return verifiedAt;
    }

    public void setVerifiedAt(Date verifiedAt)
    {
        this.verifiedAt = verifiedAt;
    }

    public Date getNextReviewDate()
    {
        return nextReviewDate;
    }

    public void setNextReviewDate(Date nextReviewDate)
    {
        this.nextReviewDate = nextReviewDate;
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
