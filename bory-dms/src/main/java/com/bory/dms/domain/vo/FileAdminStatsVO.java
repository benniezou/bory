package com.bory.dms.domain.vo;

/**
 * 管理后台文件统计。
 */
public class FileAdminStatsVO
{
    private Long totalFiles;

    private Long activeFiles;

    private Long temporaryFiles;

    private Long quarantinedFiles;

    private Long deletingFiles;

    private Long deletedFiles;

    private Long orphanFiles;

    private Long totalBlobs;

    private Long totalStorageBytes;

    public Long getTotalFiles()
    {
        return totalFiles;
    }

    public void setTotalFiles(Long totalFiles)
    {
        this.totalFiles = totalFiles;
    }

    public Long getActiveFiles()
    {
        return activeFiles;
    }

    public void setActiveFiles(Long activeFiles)
    {
        this.activeFiles = activeFiles;
    }

    public Long getTemporaryFiles()
    {
        return temporaryFiles;
    }

    public void setTemporaryFiles(Long temporaryFiles)
    {
        this.temporaryFiles = temporaryFiles;
    }

    public Long getQuarantinedFiles()
    {
        return quarantinedFiles;
    }

    public void setQuarantinedFiles(Long quarantinedFiles)
    {
        this.quarantinedFiles = quarantinedFiles;
    }

    public Long getDeletingFiles()
    {
        return deletingFiles;
    }

    public void setDeletingFiles(Long deletingFiles)
    {
        this.deletingFiles = deletingFiles;
    }

    public Long getDeletedFiles()
    {
        return deletedFiles;
    }

    public void setDeletedFiles(Long deletedFiles)
    {
        this.deletedFiles = deletedFiles;
    }

    public Long getOrphanFiles()
    {
        return orphanFiles;
    }

    public void setOrphanFiles(Long orphanFiles)
    {
        this.orphanFiles = orphanFiles;
    }

    public Long getTotalBlobs()
    {
        return totalBlobs;
    }

    public void setTotalBlobs(Long totalBlobs)
    {
        this.totalBlobs = totalBlobs;
    }

    public Long getTotalStorageBytes()
    {
        return totalStorageBytes;
    }

    public void setTotalStorageBytes(Long totalStorageBytes)
    {
        this.totalStorageBytes = totalStorageBytes;
    }
}
