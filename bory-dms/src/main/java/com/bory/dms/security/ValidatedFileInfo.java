package com.bory.dms.security;

/**
 * 上传校验通过后的文件元信息。
 */
public class ValidatedFileInfo
{
    private final String originalName;

    private final String fileExt;

    private final String contentType;

    private final String fileCategory;

    private final long fileSize;

    private final String fileHash;

    private final Integer imageWidth;

    private final Integer imageHeight;

    public ValidatedFileInfo(String originalName, String fileExt, String contentType, String fileCategory,
            long fileSize, String fileHash, Integer imageWidth, Integer imageHeight)
    {
        this.originalName = originalName;
        this.fileExt = fileExt;
        this.contentType = contentType;
        this.fileCategory = fileCategory;
        this.fileSize = fileSize;
        this.fileHash = fileHash;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
    }

    public String getOriginalName()
    {
        return originalName;
    }

    public String getFileExt()
    {
        return fileExt;
    }

    public String getContentType()
    {
        return contentType;
    }

    public String getFileCategory()
    {
        return fileCategory;
    }

    public long getFileSize()
    {
        return fileSize;
    }

    public String getFileHash()
    {
        return fileHash;
    }

    public Integer getImageWidth()
    {
        return imageWidth;
    }

    public Integer getImageHeight()
    {
        return imageHeight;
    }
}
