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
 * ESOP 现场证据（mes_esop_evidence，规格 §3.2.7）——必填五要素 + DMS file_id 引用。
 * <p>
 * 五要素：employee_id / mo_id / operation_seq / sop_version_id / taken_at（拍摄采集时间，
 * 不能用上传时间代替，断网补传相差数小时 V06）。文件本体只在 DMS，本表只引用 file_id +
 * file_hash 断言（K07：文件灭失后仍可举证当时内容），不绕 DMS 直写文件表。
 * 上传与绑定同一事务语义闭环：绑定失败 bind_status=FAILED 提示重采，绝不留 TEMPORARY 孤儿（FE-G45）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("mes_esop_evidence")
public class MesEsopEvidence extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long executionId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long executionStepId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long matchItemId;

    /** 五要素① 执行人 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;
    /** 五要素② 工单 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moId;
    /** 五要素③ 工序序号 */
    private Integer operationSeq;
    /** 五要素④ 版本 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopVersionId;
    /** 五要素⑤ 拍摄/采集时间（≠uploaded_at） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime takenAt;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long uploadedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime uploadedAt;

    /** DMS 唯一文件本体引用 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileVersionId;
    /** 绑定时点断言 */
    private String fileHash;

    /** SITE_PHOTO/CHECK_IMAGE/MEASURE_REPORT/VIDEO */
    private String evidenceSource;
    /** PENDING/CONFIRMED/REJECTED */
    private String reviewStatus;
    /** BOUND/FAILED */
    private String bindStatus;

    private Integer voidedFlag;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long voidedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime voidedTime;
    private String voidReason;

    private String description;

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

    public Long getExecutionStepId() { return executionStepId; }
    public void setExecutionStepId(Long executionStepId) { this.executionStepId = executionStepId; }

    public Long getMatchItemId() { return matchItemId; }
    public void setMatchItemId(Long matchItemId) { this.matchItemId = matchItemId; }

    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }

    public Long getMoId() { return moId; }
    public void setMoId(Long moId) { this.moId = moId; }

    public Integer getOperationSeq() { return operationSeq; }
    public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }

    public Long getSopVersionId() { return sopVersionId; }
    public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }

    public LocalDateTime getTakenAt() { return takenAt; }
    public void setTakenAt(LocalDateTime takenAt) { this.takenAt = takenAt; }

    public Long getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(Long uploadedBy) { this.uploadedBy = uploadedBy; }

    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(LocalDateTime uploadedAt) { this.uploadedAt = uploadedAt; }

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }

    public Long getFileVersionId() { return fileVersionId; }
    public void setFileVersionId(Long fileVersionId) { this.fileVersionId = fileVersionId; }

    public String getFileHash() { return fileHash; }
    public void setFileHash(String fileHash) { this.fileHash = fileHash; }

    public String getEvidenceSource() { return evidenceSource; }
    public void setEvidenceSource(String evidenceSource) { this.evidenceSource = evidenceSource; }

    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }

    public String getBindStatus() { return bindStatus; }
    public void setBindStatus(String bindStatus) { this.bindStatus = bindStatus; }

    public Integer getVoidedFlag() { return voidedFlag; }
    public void setVoidedFlag(Integer voidedFlag) { this.voidedFlag = voidedFlag; }

    public Long getVoidedBy() { return voidedBy; }
    public void setVoidedBy(Long voidedBy) { this.voidedBy = voidedBy; }

    public LocalDateTime getVoidedTime() { return voidedTime; }
    public void setVoidedTime(LocalDateTime voidedTime) { this.voidedTime = voidedTime; }

    public String getVoidReason() { return voidReason; }
    public void setVoidReason(String voidReason) { this.voidReason = voidReason; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
