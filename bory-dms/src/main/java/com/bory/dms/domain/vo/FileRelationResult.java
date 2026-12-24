package com.bory.dms.domain.vo;

/**
 * 单个文件绑定结果。
 */
public class FileRelationResult
{
    private String relationId;

    private String fileId;

    private boolean idempotent;

    public FileRelationResult()
    {
    }

    public FileRelationResult(String relationId, String fileId, boolean idempotent)
    {
        this.relationId = relationId;
        this.fileId = fileId;
        this.idempotent = idempotent;
    }

    public String getRelationId()
    {
        return relationId;
    }

    public void setRelationId(String relationId)
    {
        this.relationId = relationId;
    }

    public String getFileId()
    {
        return fileId;
    }

    public void setFileId(String fileId)
    {
        this.fileId = fileId;
    }

    public boolean isIdempotent()
    {
        return idempotent;
    }

    public void setIdempotent(boolean idempotent)
    {
        this.idempotent = idempotent;
    }
}
