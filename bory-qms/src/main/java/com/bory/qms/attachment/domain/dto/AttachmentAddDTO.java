package com.bory.qms.attachment.domain.dto;

/** 附件登记 */
public class AttachmentAddDTO
{
    private String ownerType;
    private Long ownerId;
    private Long fileId;
    private String fileNameSnapshot;
    private String fileExtension;
    private Long fileSize;
    private String attachmentCategory;

    public String getOwnerType() { return ownerType; }
    public void setOwnerType(String v) { this.ownerType = v; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long v) { this.ownerId = v; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long v) { this.fileId = v; }
    public String getFileNameSnapshot() { return fileNameSnapshot; }
    public void setFileNameSnapshot(String v) { this.fileNameSnapshot = v; }
    public String getFileExtension() { return fileExtension; }
    public void setFileExtension(String v) { this.fileExtension = v; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long v) { this.fileSize = v; }
    public String getAttachmentCategory() { return attachmentCategory; }
    public void setAttachmentCategory(String v) { this.attachmentCategory = v; }
}
