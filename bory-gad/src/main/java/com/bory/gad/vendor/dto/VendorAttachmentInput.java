package com.bory.gad.vendor.dto;

/**
 * 附件写入项：文件 + 分类。
 *
 * <p><b>为什么不是裸的 fileId 列表</b>：DDL 的
 * {@code gad_service_provider_attachment.file_category} 是 NOT NULL，
 * 只给 fileId 一定插不进去。此前 {@code attachmentFileIds} 字段从设计上就不可能成功，
 * 本阶段改成结构体，前端需要同步改造成
 * {@code attachments: [{fileId, fileCategory, fileDescription?, sortOrder?}]}。
 *
 * <p>文件名快照不在这里传：由文件服务按 fileId 返回，
 * 客户端传了也不采信，否则等于允许伪造文件名。
 */
public class VendorAttachmentInput {

    private Long fileId;

    /** 附件分类编码，取字典 gad_provider_attachment_category。 */
    private String fileCategory;

    private String fileDescription;

    private Integer sortOrder;

    public VendorAttachmentInput() {
    }

    public Long getFileId() {
        return fileId;
    }

    public void setFileId(Long fileId) {
        this.fileId = fileId;
    }

    public String getFileCategory() {
        return fileCategory;
    }

    public void setFileCategory(String fileCategory) {
        this.fileCategory = fileCategory;
    }

    public String getFileDescription() {
        return fileDescription;
    }

    public void setFileDescription(String fileDescription) {
        this.fileDescription = fileDescription;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}
