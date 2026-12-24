package com.bory.gad.vendor.gateway;

/**
 * 文件服务快照。
 *
 * <p>只取「文件名 + 可用性」，不取访问 URL：
 * DDL 没有 URL 列，访问地址必须每次向文件服务申请（带时效），落库就成了永久外链。
 */
public class VendorFileSnapshot {

    private Long fileId;

    private String fileName;

    private boolean available;

    public VendorFileSnapshot() {
    }

    public Long getFileId() {
        return fileId;
    }

    public void setFileId(Long fileId) {
        this.fileId = fileId;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }
}
