package com.bory.gad.affair.mail.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 邮件快递交接记录（表 gad_mail_handover，只追加）。
 *
 * <p>handover_type：RECEIVE/TRANSFER/DELIVER/RETURN。
 */
@TableName("gad_mail_handover")
public class MailHandover implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("mail_id")
    private Long mailId;

    @TableField("handover_type")
    private String handoverType;

    @TableField("from_person_id")
    private Long fromPersonId;

    @TableField("from_person_name")
    private String fromPersonName;

    @TableField("to_person_id")
    private Long toPersonId;

    @TableField("to_person_name")
    private String toPersonName;

    @TableField("handover_at")
    private LocalDateTime handoverAt;

    @TableField("handover_location_id")
    private Long handoverLocationId;

    @TableField("signature_file_relation_id")
    private Long signatureFileRelationId;

    @TableField("handover_remark")
    private String handoverRemark;

    @TableField("recorded_by")
    private Long recordedBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMailId() { return mailId; }
    public void setMailId(Long mailId) { this.mailId = mailId; }
    public String getHandoverType() { return handoverType; }
    public void setHandoverType(String handoverType) { this.handoverType = handoverType; }
    public Long getFromPersonId() { return fromPersonId; }
    public void setFromPersonId(Long fromPersonId) { this.fromPersonId = fromPersonId; }
    public String getFromPersonName() { return fromPersonName; }
    public void setFromPersonName(String fromPersonName) { this.fromPersonName = fromPersonName; }
    public Long getToPersonId() { return toPersonId; }
    public void setToPersonId(Long toPersonId) { this.toPersonId = toPersonId; }
    public String getToPersonName() { return toPersonName; }
    public void setToPersonName(String toPersonName) { this.toPersonName = toPersonName; }
    public LocalDateTime getHandoverAt() { return handoverAt; }
    public void setHandoverAt(LocalDateTime handoverAt) { this.handoverAt = handoverAt; }
    public Long getHandoverLocationId() { return handoverLocationId; }
    public void setHandoverLocationId(Long handoverLocationId) { this.handoverLocationId = handoverLocationId; }
    public Long getSignatureFileRelationId() { return signatureFileRelationId; }
    public void setSignatureFileRelationId(Long signatureFileRelationId) { this.signatureFileRelationId = signatureFileRelationId; }
    public String getHandoverRemark() { return handoverRemark; }
    public void setHandoverRemark(String handoverRemark) { this.handoverRemark = handoverRemark; }
    public Long getRecordedBy() { return recordedBy; }
    public void setRecordedBy(Long recordedBy) { this.recordedBy = recordedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
