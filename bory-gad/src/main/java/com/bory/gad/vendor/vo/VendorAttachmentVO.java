package com.bory.gad.vendor.vo;

/**
 * 附件行 VO（详情用）。
 *
 * <p>不含访问 URL：URL 由文件服务按需签发，前端调文件服务换链接。
 * fileId 保留，前端拿它去换授权地址。
 */
public class VendorAttachmentVO {

    private String id;

    private String fileId;

    private String fileName;

    private String fileCategory;

    private String fileDescription;

    private Integer sortOrder;

    /**
     * 当前用户是否可以预览该附件。
     *
     * <p>只回答「能不能看」，不回答「从哪看」：预览/下载地址必须由文件服务
     * 临时授权签发，这里返回任何 URL 都会变成一个长期有效的越权入口。
     *
     * <p>文件模块不可用时为 false（不是 true）：判错方向会让用户点出一个 403。
     */
    private boolean previewAvailable;

    public VendorAttachmentVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getFileId() {
        return fileId;
    }

    public void setFileId(String fileId) {
        this.fileId = fileId;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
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

    public boolean isPreviewAvailable() {
        return previewAvailable;
    }

    public void setPreviewAvailable(boolean previewAvailable) {
        this.previewAvailable = previewAvailable;
    }
}
