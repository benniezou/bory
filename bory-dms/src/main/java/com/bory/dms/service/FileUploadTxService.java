package com.bory.dms.service;

import java.util.Date;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.enums.BlobStatus;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.security.ValidatedFileInfo;
import com.bory.dms.support.FileDateUtils;

/**
 * 上传落库事务：blob 去重复用、复活已删除 blob、创建 TEMPORARY 文件元数据。
 */
@Service
public class FileUploadTxService
{
    private final SysFileBlobMapper blobMapper;

    private final SysFileMapper fileMapper;

    private final FileProperties properties;

    public FileUploadTxService(SysFileBlobMapper blobMapper, SysFileMapper fileMapper, FileProperties properties)
    {
        this.blobMapper = blobMapper;
        this.fileMapper = fileMapper;
        this.properties = properties;
    }

    @Transactional(rollbackFor = Exception.class)
    public SysFile createBlobAndFile(SysFileBlob blob, ValidatedFileInfo info, Long uploadUserId, Long directoryId,
            Date now)
    {
        blobMapper.insert(blob);
        return insertFile(blob, info, uploadUserId, directoryId, now);
    }

    @Transactional(rollbackFor = Exception.class)
    public SysFile createFile(SysFileBlob blob, ValidatedFileInfo info, Long uploadUserId, Long directoryId, Date now)
    {
        return insertFile(blob, info, uploadUserId, directoryId, now);
    }

    /**
     * 复用已删除（DELETED）的物理对象行：写入新物理对象后复活 blob 并创建文件；
     * 若并发中 blob 已被其他请求复活为 ACTIVE 则直接复用。
     */
    @Transactional(rollbackFor = Exception.class)
    public SysFile reactivateBlobAndCreateFile(Long blobId, Long companyId, String storageType, String storageKey,
            ValidatedFileInfo info, Long uploadUserId, Long directoryId, Date now)
    {
        SysFileBlob blob = blobMapper.selectForUpdate(blobId, companyId);
        if (blob == null)
        {
            throw new FileException(FileErrorCode.STORAGE_OBJECT_NOT_FOUND);
        }
        String status = blob.getBlobStatus();
        if (BlobStatus.ACTIVE.name().equals(status))
        {
            return insertFile(blob, info, uploadUserId, directoryId, now);
        }
        if (BlobStatus.DELETING.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_DELETING);
        }
        if (BlobStatus.QUARANTINED.name().equals(status))
        {
            throw new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "同内容文件已被隔离");
        }
        if (!BlobStatus.DELETED.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED);
        }
        int updated = blobMapper.reactivate(blobId, companyId, storageType, storageKey);
        if (updated != 1)
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED);
        }
        blob.setBlobStatus(BlobStatus.ACTIVE.name());
        blob.setStorageType(storageType);
        blob.setStorageKey(storageKey);
        return insertFile(blob, info, uploadUserId, directoryId, now);
    }

    private SysFile insertFile(SysFileBlob blob, ValidatedFileInfo info, Long uploadUserId, Long directoryId, Date now)
    {
        SysFile file = new SysFile();
        file.setCompanyId(blob.getCompanyId());
        file.setBlobId(blob.getId());
        file.setDirectoryId(directoryId);
        file.setOriginalName(info.getOriginalName());
        file.setFileExt(info.getFileExt());
        file.setContentType(info.getContentType());
        file.setFileCategory(info.getFileCategory());
        file.setImageWidth(info.getImageWidth());
        file.setImageHeight(info.getImageHeight());
        file.setFileStatus(FileStatus.TEMPORARY.name());
        file.setUploadUserId(uploadUserId);
        file.setUploadTime(now);
        file.setTempExpireTime(FileDateUtils.plusHours(now, properties.getLifecycle().getTemporaryExpireHours()));
        file.setCreateTime(now);
        file.setUpdateTime(now);
        fileMapper.insert(file);
        return file;
    }
}
