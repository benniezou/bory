package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 访客证件记录（表 gad_visitor_identity，高敏专用表）。
 */
@TableName("gad_visitor_identity")
public class VisitorIdentity implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String VERIFY_VERIFIED = "VERIFIED";

    public static final String VERIFY_UNVERIFIED = "UNVERIFIED";

    public static final String VERIFY_FAILED = "FAILED";

    public static final String VERIFY_EXPIRED = "EXPIRED";

    public static final String VERIFY_CLEARED = "CLEARED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("visitor_id")
    private Long visitorId;

    @TableField("doc_type")
    private String docType;

    @TableField("doc_no_enc")
    private String docNoEnc;

    @TableField("doc_no_hash")
    private String docNoHash;

    @TableField("salt_ver")
    private Integer saltVer;

    @TableField("verify_status")
    private String verifyStatus;

    @TableField("verify_at")
    private LocalDateTime verifyAt;

    @TableField("verify_channel")
    private String verifyChannel;

    @TableField("verified_by")
    private Long verifiedBy;

    @TableField("clear_due_at")
    private LocalDateTime clearDueAt;

    @TableField("cleared_at")
    private LocalDateTime clearedAt;

    @TableField("file_ref")
    private String fileRef;

    @TableField("is_primary")
    private Integer isPrimary;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }
    public String getDocNoEnc() { return docNoEnc; }
    public void setDocNoEnc(String docNoEnc) { this.docNoEnc = docNoEnc; }
    public String getDocNoHash() { return docNoHash; }
    public void setDocNoHash(String docNoHash) { this.docNoHash = docNoHash; }
    public Integer getSaltVer() { return saltVer; }
    public void setSaltVer(Integer saltVer) { this.saltVer = saltVer; }
    public String getVerifyStatus() { return verifyStatus; }
    public void setVerifyStatus(String verifyStatus) { this.verifyStatus = verifyStatus; }
    public LocalDateTime getVerifyAt() { return verifyAt; }
    public void setVerifyAt(LocalDateTime verifyAt) { this.verifyAt = verifyAt; }
    public String getVerifyChannel() { return verifyChannel; }
    public void setVerifyChannel(String verifyChannel) { this.verifyChannel = verifyChannel; }
    public Long getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(Long verifiedBy) { this.verifiedBy = verifiedBy; }
    public LocalDateTime getClearDueAt() { return clearDueAt; }
    public void setClearDueAt(LocalDateTime clearDueAt) { this.clearDueAt = clearDueAt; }
    public LocalDateTime getClearedAt() { return clearedAt; }
    public void setClearedAt(LocalDateTime clearedAt) { this.clearedAt = clearedAt; }
    public String getFileRef() { return fileRef; }
    public void setFileRef(String fileRef) { this.fileRef = fileRef; }
    public Integer getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
