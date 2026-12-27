package com.bory.pm.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

/**
 * 项目交付物版本行（pm_deliverable_version，pm-spec §1.3）
 * <p>
 * 六态状态机 DRAFT/SUBMITTED/UNDER_REVIEW/ACCEPTED/REJECTED/WITHDRAWN；
 * SUPERSEDED（已被替代）为派生展示，不落库、不回写旧版本行状态（A03 PM-G53）。
 * NATIVE 必填 file_id+content_hash（file_version_id 依赖 DMS sys_file_version 同批补齐）；
 * REFERENCE 必填 authority_object_id+authority_version 且禁存文件三件套（AUDIT-002 §十校验②③）。
 * ACCEPTED 后 content_hash 禁改（校验④）；主档 HANDOVER 后 frozen_flag=1，禁再提交新版（不变量二）。
 *
 * @author bory
 * @date 2026-12-27
 */
@TableName("pm_deliverable_version")
public class DeliverableVersion extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 交付物主档ID */
    @TableField("deliverable_id")
    private Long deliverableId;
    /** 双轨编号：人读版次（V0.1/V1.0…） */
    @TableField("version_no")
    private String versionNo;
    /** 成果权威归属（冗余自主档，仅作一致性校验不改变主档语义） */
    @TableField("source_type")
    private String sourceType;
    /** DMS 文件ID（NATIVE 必填；REFERENCE 禁存） */
    @TableField("file_id")
    private Long fileId;
    /** DMS 文件版本ID（NATIVE 必填；sys_file_version 属 DMS 侧同批补齐项） */
    @TableField("file_version_id")
    private Long fileVersionId;
    /** 文件内容哈希（NATIVE 必填；ACCEPTED 后禁改） */
    @TableField("content_hash")
    private String contentHash;
    /** 权威对象主键（REFERENCE 必填） */
    @TableField("authority_object_id")
    private String authorityObjectId;
    /** 引用的权威版本号快照（REFERENCE 必填） */
    @TableField("authority_version")
    private String authorityVersion;
    /** 版本状态：DRAFT/SUBMITTED/UNDER_REVIEW/ACCEPTED/REJECTED/WITHDRAWN */
    @TableField("submit_status")
    private String submitStatus;
    /** 提交人账号（服务端提交动作写入，入参只读） */
    @TableField("submitted_by")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String submittedBy;
    /** 提交时间 */
    @TableField("submitted_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submittedAt;
    /** 评审结论：ACCEPT/REJECT */
    @TableField("review_result")
    private String reviewResult;
    /** 评审意见 */
    @TableField("review_opinion")
    private String reviewOpinion;
    /** 评审人用户ID */
    @TableField("reviewer_user_id")
    private Long reviewerUserId;
    /** 评审时间 */
    @TableField("reviewed_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewedAt;
    /** 冻结标志（HANDOVER 后置 1，禁再提交新版） */
    @TableField("frozen_flag")
    private Integer frozenFlag;
    /** 冻结时间 */
    @TableField("frozen_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime frozenAt;
    /** 更新者姓名 */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;
    /** 乐观锁版本号 */
    @Version
    @TableField("version")
    private Integer version;
    /** 删除标志(0存在 2删除) */
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDeliverableId() { return deliverableId; }
    public void setDeliverableId(Long deliverableId) { this.deliverableId = deliverableId; }
    public String getVersionNo() { return versionNo; }
    public void setVersionNo(String versionNo) { this.versionNo = versionNo; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public Long getFileVersionId() { return fileVersionId; }
    public void setFileVersionId(Long fileVersionId) { this.fileVersionId = fileVersionId; }
    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }
    public String getAuthorityObjectId() { return authorityObjectId; }
    public void setAuthorityObjectId(String authorityObjectId) { this.authorityObjectId = authorityObjectId; }
    public String getAuthorityVersion() { return authorityVersion; }
    public void setAuthorityVersion(String authorityVersion) { this.authorityVersion = authorityVersion; }
    public String getSubmitStatus() { return submitStatus; }
    public void setSubmitStatus(String submitStatus) { this.submitStatus = submitStatus; }
    public String getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(String submittedBy) { this.submittedBy = submittedBy; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewOpinion() { return reviewOpinion; }
    public void setReviewOpinion(String reviewOpinion) { this.reviewOpinion = reviewOpinion; }
    public Long getReviewerUserId() { return reviewerUserId; }
    public void setReviewerUserId(Long reviewerUserId) { this.reviewerUserId = reviewerUserId; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public Integer getFrozenFlag() { return frozenFlag; }
    public void setFrozenFlag(Integer frozenFlag) { this.frozenFlag = frozenFlag; }
    public LocalDateTime getFrozenAt() { return frozenAt; }
    public void setFrozenAt(LocalDateTime frozenAt) { this.frozenAt = frozenAt; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
