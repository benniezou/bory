package com.bory.dms.domain.vo;

/**
 * 文件元数据信息（不包含任何物理存储路径）。
 */
public class FileInfoVO
{
    private String fileId;

    private String originalName;

    private String fileExt;

    private String contentType;

    private Long fileSize;

    private String fileCategory;

    private String fileStatus;

    private String uploadTime;

    private Integer imageWidth;

    private Integer imageHeight;

    private String directoryId;

    public String getFileId()
    {
        return fileId;
    }

    public void setFileId(String fileId)
    {
        this.fileId = fileId;
    }

    public String getOriginalName()
    {
        return originalName;
    }

    public void setOriginalName(String originalName)
    {
        this.originalName = originalName;
    }

    public String getFileExt()
    {
        return fileExt;
    }

    public void setFileExt(String fileExt)
    {
        this.fileExt = fileExt;
    }

    public String getContentType()
    {
        return contentType;
    }

    public void setContentType(String contentType)
    {
        this.contentType = contentType;
    }

    public Long getFileSize()
    {
        return fileSize;
    }

    public void setFileSize(Long fileSize)
    {
        this.fileSize = fileSize;
    }

    public String getFileCategory()
    {
        return fileCategory;
    }

    public void setFileCategory(String fileCategory)
    {
        this.fileCategory = fileCategory;
    }

    public String getFileStatus()
    {
        return fileStatus;
    }

    public void setFileStatus(String fileStatus)
    {
        this.fileStatus = fileStatus;
    }

    public String getUploadTime()
    {
        return uploadTime;
    }

    public void setUploadTime(String uploadTime)
    {
        this.uploadTime = uploadTime;
    }

    public Integer getImageWidth()
    {
        return imageWidth;
    }

    public void setImageWidth(Integer imageWidth)
    {
        this.imageWidth = imageWidth;
    }

    public Integer getImageHeight()
    {
        return imageHeight;
    }

    public void setImageHeight(Integer imageHeight)
    {
        this.imageHeight = imageHeight;
    }

    public String getDirectoryId()
    {
        return directoryId;
    }

    public void setDirectoryId(String directoryId)
    {
        this.directoryId = directoryId;
    }
}
