package com.bory.gad.base.file.dto;

/**
 * 附件绑定项。
 *
 * <p>fileVersion 可选，缺省为 1（同一业务对象可绑定同一文件的不同版本）；
 * isCover 可选，缺省 0（0 否 / 1 是）。
 */
public class FileRelationItem {

    private Long fileId;

    private String fileCategory;

    private String fileName;

    private String fileExtension;

    private String mimeType;

    private Long fileSize;

    private Integer isCover;

    private Integer fileVersion;

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public String getFileCategory() { return fileCategory; }
    public void setFileCategory(String fileCategory) { this.fileCategory = fileCategory; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getFileExtension() { return fileExtension; }
    public void setFileExtension(String fileExtension) { this.fileExtension = fileExtension; }
    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public Integer getIsCover() { return isCover; }
    public void setIsCover(Integer isCover) { this.isCover = isCover; }
    public Integer getFileVersion() { return fileVersion; }
    public void setFileVersion(Integer fileVersion) { this.fileVersion = fileVersion; }
}
