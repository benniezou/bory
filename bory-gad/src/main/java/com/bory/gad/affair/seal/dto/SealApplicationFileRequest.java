package com.bory.gad.affair.seal.dto;

/** 用印申请级附件绑定/移除请求（DRAFT 阶段可删除未提交附件）。 */
public class SealApplicationFileRequest {

    private Long fileId;

    private String fileCategory;

    private Long relationId;

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public String getFileCategory() { return fileCategory; }
    public void setFileCategory(String fileCategory) { this.fileCategory = fileCategory; }
    public Long getRelationId() { return relationId; }
    public void setRelationId(Long relationId) { this.relationId = relationId; }
}
