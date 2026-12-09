package com.bory.pm.domain.vo;

import java.nio.file.Path;

/**
 * 文件下载落点（Controller 只负责把 Path 流式写回响应）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmFileDownloadVO
{
    private Long fileId;
    private Long versionId;
    private String fileName;
    private String mimeType;
    private Path path;

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public Long getVersionId() { return versionId; }
    public void setVersionId(Long versionId) { this.versionId = versionId; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }
    public Path getPath() { return path; }
    public void setPath(Path path) { this.path = path; }
}
