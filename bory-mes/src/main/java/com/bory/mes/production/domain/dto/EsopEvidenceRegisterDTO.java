package com.bory.mes.production.domain.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * ESOP 证据登记载荷（五要素：谁上传/何时采集/哪个文件/关联何步骤/来源；taken_at 必采）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopEvidenceRegisterDTO implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** mes_esop_execution.id（必填，冗余链完整） */
    private Long executionId;
    /** mes_esop_execution_step.id（步骤级证据必填；作业级可空） */
    private Long executionStepId;
    /** DMS 文件引用（file_id，跨域无 FK） */
    private Long fileId;
    private Long fileVersionId;
    private String fileHash;
    /** 采集时刻（五要素之一，必填；区别于上传时刻） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime takenAt;
    /** SITE_PHOTO/CHECK_IMAGE/MEASURE_REPORT/VIDEO */
    private String evidenceSource;
    private String description;

    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getExecutionStepId() { return executionStepId; }
    public void setExecutionStepId(Long executionStepId) { this.executionStepId = executionStepId; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public Long getFileVersionId() { return fileVersionId; }
    public void setFileVersionId(Long fileVersionId) { this.fileVersionId = fileVersionId; }
    public String getFileHash() { return fileHash; }
    public void setFileHash(String fileHash) { this.fileHash = fileHash; }
    public LocalDateTime getTakenAt() { return takenAt; }
    public void setTakenAt(LocalDateTime takenAt) { this.takenAt = takenAt; }
    public String getEvidenceSource() { return evidenceSource; }
    public void setEvidenceSource(String evidenceSource) { this.evidenceSource = evidenceSource; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
