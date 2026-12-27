package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 交付物版本行创建请求（pm-spec §8.2：NATIVE 提交 file_id+content_hash，
 * REFERENCE 提交 authority 三项，服务端跑 §1.3 校验②③）
 *
 * @author bory
 * @date 2026-12-27
 */
public class DeliverableVersionSaveDTO
{
    /** 人读版次（V0.1/V1.0…），必填；同成果同版本号唯一 */
    @NotBlank(message = "版本号不能为空")
    private String versionNo;
    /** 权威归属（缺省取主档 source_type；传入时必须与主档一致——冗余仅作一致性校验） */
    private String sourceType;
    /** NATIVE 必填 */
    private Long fileId;
    /** NATIVE 必填（依赖 DMS sys_file_version 同批补齐，可暂缓传空） */
    private Long fileVersionId;
    /** NATIVE 必填；ACCEPTED 后禁改 */
    private String contentHash;
    /** REFERENCE 必填 */
    private String authorityObjectId;
    /** REFERENCE 必填 */
    private String authorityVersion;
    private String remark;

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
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
