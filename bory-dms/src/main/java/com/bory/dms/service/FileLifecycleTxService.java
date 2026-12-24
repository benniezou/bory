package com.bory.dms.service;

import java.util.Date;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.enums.BlobStatus;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileRelationMapper;
import com.bory.dms.mapper.SysFileVersionMapper;

/**
 * 文件生命周期状态迁移事务服务：所有状态推进均使用行锁 + 条件更新，物理删除在事务提交后由调用方执行。
 */
@Service
public class FileLifecycleTxService
{
    private final SysFileMapper fileMapper;

    private final SysFileBlobMapper blobMapper;

    private final SysFileRelationMapper relationMapper;

    private final SysFileVersionMapper versionMapper;

    public FileLifecycleTxService(SysFileMapper fileMapper, SysFileBlobMapper blobMapper,
            SysFileRelationMapper relationMapper, SysFileVersionMapper versionMapper)
    {
        this.fileMapper = fileMapper;
        this.blobMapper = blobMapper;
        this.relationMapper = relationMapper;
        this.versionMapper = versionMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean markTemporaryDeleting(Long fileId, Long companyId, Date now)
    {
        SysFile file = fileMapper.selectForUpdate(fileId, companyId);
        if (file == null || !FileStatus.TEMPORARY.name().equals(file.getFileStatus()))
        {
            return false;
        }
        if (file.getTempExpireTime() == null || file.getTempExpireTime().getTime() > now.getTime())
        {
            return false;
        }
        if (relationMapper.countActiveByFileId(companyId, fileId) > 0)
        {
            return false;
        }
        return fileMapper.updateStatus(fileId, companyId, FileStatus.TEMPORARY.name(), FileStatus.DELETING.name()) == 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean markOrphanDeleting(Long fileId, Long companyId, Date cutoff)
    {
        SysFile file = fileMapper.selectForUpdate(fileId, companyId);
        if (file == null || !FileStatus.ACTIVE.name().equals(file.getFileStatus()))
        {
            return false;
        }
        if (file.getCreateTime() == null || file.getCreateTime().getTime() > cutoff.getTime())
        {
            return false;
        }
        if (relationMapper.countActiveByFileId(companyId, fileId) > 0)
        {
            return false;
        }
        if (versionMapper.countByFileId(fileId, companyId) > 0)
        {
            return false;
        }
        return fileMapper.updateStatus(fileId, companyId, FileStatus.ACTIVE.name(), FileStatus.DELETING.name()) == 1;
    }

    /**
     * DELETING → DELETED，并在物理对象无任何存活逻辑文件引用时将其标记为 DELETING；返回结果中携带需在事务提交后删除的物理对象。
     */
    @Transactional(rollbackFor = Exception.class)
    public DeletionOutcome markFileDeletedAndDetachBlob(Long fileId, Long companyId)
    {
        SysFile file = fileMapper.selectForUpdate(fileId, companyId);
        if (file == null || !FileStatus.DELETING.name().equals(file.getFileStatus()))
        {
            return DeletionOutcome.notDeleted();
        }
        int updated = fileMapper.updateStatus(fileId, companyId, FileStatus.DELETING.name(),
                FileStatus.DELETED.name());
        if (updated != 1)
        {
            return DeletionOutcome.notDeleted();
        }
        SysFileBlob blob = blobMapper.selectForUpdate(file.getBlobId(), companyId);
        if (blob == null || !BlobStatus.ACTIVE.name().equals(blob.getBlobStatus()))
        {
            return DeletionOutcome.deleted(null);
        }
        if (fileMapper.countLiveByBlobId(blob.getId(), companyId) > 0)
        {
            return DeletionOutcome.deleted(null);
        }
        if (versionMapper.countByBlobId(blob.getId(), companyId) > 0)
        {
            return DeletionOutcome.deleted(null);
        }
        int blobUpdated = blobMapper.updateStatus(blob.getId(), companyId, BlobStatus.ACTIVE.name(),
                BlobStatus.DELETING.name());
        if (blobUpdated != 1)
        {
            return DeletionOutcome.deleted(null);
        }
        return DeletionOutcome.deleted(new DetachedBlob(blob.getId(), blob.getCompanyId(), blob.getStorageType(),
                blob.getStorageKey()));
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean markBlobDeleted(Long blobId, Long companyId)
    {
        return blobMapper.updateStatus(blobId, companyId, BlobStatus.DELETING.name(), BlobStatus.DELETED.name()) == 1;
    }

    /**
     * 将无任何存活逻辑文件引用的 ACTIVE 物理对象标记为 DELETING，防止并发上传继续复用。
     */
    @Transactional(rollbackFor = Exception.class)
    public DetachedBlob detachUnreferencedBlob(Long blobId, Long companyId)
    {
        SysFileBlob blob = blobMapper.selectForUpdate(blobId, companyId);
        if (blob == null || !BlobStatus.ACTIVE.name().equals(blob.getBlobStatus()))
        {
            return null;
        }
        if (fileMapper.countLiveByBlobId(blobId, companyId) > 0)
        {
            return null;
        }
        if (versionMapper.countByBlobId(blobId, companyId) > 0)
        {
            return null;
        }
        int updated = blobMapper.updateStatus(blobId, companyId, BlobStatus.ACTIVE.name(),
                BlobStatus.DELETING.name());
        if (updated != 1)
        {
            return null;
        }
        return new DetachedBlob(blob.getId(), blob.getCompanyId(), blob.getStorageType(), blob.getStorageKey());
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean quarantineBlob(Long blobId, Long companyId)
    {
        return blobMapper.updateStatus(blobId, companyId, BlobStatus.ACTIVE.name(), BlobStatus.QUARANTINED.name()) == 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public void quarantine(Long fileId, Long companyId)
    {
        SysFile file = fileMapper.selectForUpdate(fileId, companyId);
        if (file == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND);
        }
        String status = file.getFileStatus();
        if (FileStatus.QUARANTINED.name().equals(status))
        {
            quarantineSharedBlob(file, companyId);
            return;
        }
        if (FileStatus.DELETING.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_DELETING);
        }
        if (FileStatus.DELETED.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "已删除文件不可隔离");
        }
        int updated = fileMapper.updateStatus(fileId, companyId, status, FileStatus.QUARANTINED.name());
        if (updated != 1)
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "文件状态已变更，请重试");
        }
        quarantineSharedBlob(file, companyId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void restore(Long fileId, Long companyId)
    {
        SysFile file = fileMapper.selectForUpdate(fileId, companyId);
        if (file == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND);
        }
        if (!FileStatus.QUARANTINED.name().equals(file.getFileStatus()))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "仅隔离状态文件可恢复");
        }
        SysFileBlob blob = blobMapper.selectForUpdate(file.getBlobId(), companyId);
        if (blob == null || BlobStatus.DELETED.name().equals(blob.getBlobStatus()))
        {
            throw new FileException(FileErrorCode.STORAGE_OBJECT_NOT_FOUND, "物理对象已删除，无法恢复");
        }
        if (BlobStatus.DELETING.name().equals(blob.getBlobStatus()))
        {
            throw new FileException(FileErrorCode.FILE_DELETING);
        }
        if (BlobStatus.QUARANTINED.name().equals(blob.getBlobStatus()))
        {
            int blobUpdated = blobMapper.updateStatus(blob.getId(), companyId, BlobStatus.QUARANTINED.name(),
                    BlobStatus.ACTIVE.name());
            if (blobUpdated != 1)
            {
                throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "物理对象状态已变更，无法恢复");
            }
        }
        int updated = fileMapper.updateStatus(fileId, companyId, FileStatus.QUARANTINED.name(), FileStatus.ACTIVE.name());
        if (updated != 1)
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "文件状态已变更，请重试");
        }
    }

    /**
     * 管理端逻辑删除：仍存在有效业务引用的文件禁止删除；已删除幂等返回。
     */
    @Transactional(rollbackFor = Exception.class)
    public void logicalDelete(Long fileId, Long companyId)
    {
        SysFile file = fileMapper.selectForUpdate(fileId, companyId);
        if (file == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND);
        }
        String status = file.getFileStatus();
        if (FileStatus.DELETED.name().equals(status))
        {
            return;
        }
        if (FileStatus.DELETING.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_DELETING);
        }
        if (relationMapper.countActiveByFileId(companyId, fileId) > 0)
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "文件存在有效业务引用，禁止删除");
        }
        int updated = fileMapper.updateStatus(fileId, companyId, status, FileStatus.DELETED.name());
        if (updated != 1)
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "文件状态已变更，请重试");
        }
    }

    private void quarantineSharedBlob(SysFile file, Long companyId)
    {
        SysFileBlob blob = blobMapper.selectForUpdate(file.getBlobId(), companyId);
        if (blob == null)
        {
            return;
        }
        if (BlobStatus.ACTIVE.name().equals(blob.getBlobStatus()))
        {
            blobMapper.updateStatus(blob.getId(), companyId, BlobStatus.ACTIVE.name(), BlobStatus.QUARANTINED.name());
        }
    }

    public static final class DetachedBlob
    {
        private final Long blobId;

        private final Long companyId;

        private final String storageType;

        private final String storageKey;

        public DetachedBlob(Long blobId, Long companyId, String storageType, String storageKey)
        {
            this.blobId = blobId;
            this.companyId = companyId;
            this.storageType = storageType;
            this.storageKey = storageKey;
        }

        public Long getBlobId()
        {
            return blobId;
        }

        public Long getCompanyId()
        {
            return companyId;
        }

        public String getStorageType()
        {
            return storageType;
        }

        public String getStorageKey()
        {
            return storageKey;
        }
    }

    public static final class DeletionOutcome
    {
        private final boolean deleted;

        private final DetachedBlob detachedBlob;

        private DeletionOutcome(boolean deleted, DetachedBlob detachedBlob)
        {
            this.deleted = deleted;
            this.detachedBlob = detachedBlob;
        }

        public static DeletionOutcome notDeleted()
        {
            return new DeletionOutcome(false, null);
        }

        public static DeletionOutcome deleted(DetachedBlob detachedBlob)
        {
            return new DeletionOutcome(true, detachedBlob);
        }

        public boolean isDeleted()
        {
            return deleted;
        }

        public DetachedBlob getDetachedBlob()
        {
            return detachedBlob;
        }
    }
}
