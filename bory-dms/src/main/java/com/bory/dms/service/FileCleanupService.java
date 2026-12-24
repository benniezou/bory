package com.bory.dms.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.entity.SysFileUploadSession;
import com.bory.dms.domain.enums.BlobStatus;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.domain.enums.OperationType;
import com.bory.dms.domain.enums.UploadSessionStatus;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileUploadSessionMapper;
import com.bory.dms.security.FileHashUtils;
import com.bory.dms.service.FileLifecycleTxService.DeletionOutcome;
import com.bory.dms.service.FileLifecycleTxService.DetachedBlob;
import com.bory.dms.storage.FileStorageProvider;
import com.bory.dms.storage.LocalFileStorageProvider;
import com.bory.dms.storage.StorageMetadata;
import com.bory.dms.support.FileDateUtils;
import com.bory.dms.support.FileIdUtils;
import com.bory.dms.support.StorageKeyGenerator;

/**
 * 文件生命周期清理服务：过期临时文件、孤立文件/无引用物理对象、过期上传会话、存储对账与预览缓存清理。
 */
@Service
public class FileCleanupService
{
    private static final Logger log = LoggerFactory.getLogger(FileCleanupService.class);

    private static final int SESSION_CLEANUP_LIMIT = 200;

    private static final long ORPHAN_OBJECT_GRACE_MS = 3600_000L;

    private final FileProperties properties;

    private final SysFileMapper fileMapper;

    private final SysFileBlobMapper blobMapper;

    private final SysFileUploadSessionMapper sessionMapper;

    private final FileLifecycleTxService lifecycleTxService;

    private final FileStorageProvider storageProvider;

    private final FileAuditService auditService;

    public FileCleanupService(FileProperties properties, SysFileMapper fileMapper, SysFileBlobMapper blobMapper,
            SysFileUploadSessionMapper sessionMapper, FileLifecycleTxService lifecycleTxService,
            FileStorageProvider storageProvider, FileAuditService auditService)
    {
        this.properties = properties;
        this.fileMapper = fileMapper;
        this.blobMapper = blobMapper;
        this.sessionMapper = sessionMapper;
        this.lifecycleTxService = lifecycleTxService;
        this.storageProvider = storageProvider;
        this.auditService = auditService;
    }

    public int cleanupExpiredTemporaryFiles()
    {
        Date now = new Date();
        int limit = properties.getLifecycle().getTempCleanupLimit();
        List<SysFile> candidates = fileMapper.selectExpiredTemporary(now, limit);
        if (candidates == null || candidates.isEmpty())
        {
            return 0;
        }
        int count = 0;
        for (SysFile file : candidates)
        {
            try
            {
                if (lifecycleTxService.markTemporaryDeleting(file.getId(), file.getCompanyId(), now))
                {
                    count += finishDeletingFile(file.getId(), file.getCompanyId()) ? 1 : 0;
                }
            }
            catch (Exception e)
            {
                log.warn("清理过期临时文件失败 fileId={}: {}", file.getId(), e.getMessage());
            }
        }
        return count;
    }

    public int cleanupOrphanFiles()
    {
        Date now = new Date();
        int retentionDays = properties.getLifecycle().getOrphanRetentionDays();
        Date cutoff = FileDateUtils.plusDays(now, -Math.max(0, retentionDays));
        int limit = properties.getLifecycle().getTempCleanupLimit();
        List<SysFile> candidates = fileMapper.selectOrphanCandidates(cutoff, limit);
        if (candidates == null || candidates.isEmpty())
        {
            return 0;
        }
        int count = 0;
        for (SysFile file : candidates)
        {
            try
            {
                if (lifecycleTxService.markOrphanDeleting(file.getId(), file.getCompanyId(), cutoff))
                {
                    count += finishDeletingFile(file.getId(), file.getCompanyId()) ? 1 : 0;
                }
            }
            catch (Exception e)
            {
                log.warn("清理孤立文件失败 fileId={}: {}", file.getId(), e.getMessage());
            }
        }
        return count;
    }

    public int retryDeletingFiles()
    {
        int limit = properties.getLifecycle().getTempCleanupLimit();
        List<SysFile> candidates = fileMapper.selectDeletingFiles(limit);
        if (candidates == null || candidates.isEmpty())
        {
            return 0;
        }
        int count = 0;
        for (SysFile file : candidates)
        {
            try
            {
                count += finishDeletingFile(file.getId(), file.getCompanyId()) ? 1 : 0;
            }
            catch (Exception e)
            {
                log.warn("重试删除文件失败 fileId={}: {}", file.getId(), e.getMessage());
            }
        }
        return count;
    }

    public int cleanupUnreferencedBlobs()
    {
        Long companyId = properties.getCompanyId();
        int limit = properties.getLifecycle().getTempCleanupLimit();
        List<SysFileBlob> blobs = blobMapper.selectUnreferencedBlobs(companyId, limit);
        if (blobs == null || blobs.isEmpty())
        {
            return 0;
        }
        int count = 0;
        for (SysFileBlob blob : blobs)
        {
            try
            {
                DetachedBlob detached = lifecycleTxService.detachUnreferencedBlob(blob.getId(), companyId);
                if (detached != null)
                {
                    deleteDetachedBlob(detached);
                    auditService.success(OperationType.CLEANUP, companyId, null, detached.getBlobId(), null, null);
                    count++;
                }
            }
            catch (Exception e)
            {
                log.warn("清理无引用物理对象失败 blobId={}: {}", blob.getId(), e.getMessage());
            }
        }
        return count;
    }

    public int cleanupExpiredUploadSessions()
    {
        Date now = new Date();
        List<SysFileUploadSession> sessions = sessionMapper.selectExpired(now, SESSION_CLEANUP_LIMIT);
        if (sessions == null || sessions.isEmpty())
        {
            return 0;
        }
        int count = 0;
        for (SysFileUploadSession session : sessions)
        {
            try
            {
                int uploaded = session.getUploadedChunks() == null ? 0 : session.getUploadedChunks();
                int updated = sessionMapper.updateProgress(session.getId(), session.getCompanyId(),
                        UploadSessionStatus.EXPIRED.name(), uploaded);
                if (updated == 1)
                {
                    deleteChunkObjects(session);
                    auditService.success(OperationType.CLEANUP, session.getCompanyId(), null, null, null, null);
                    count++;
                }
            }
            catch (Exception e)
            {
                log.warn("清理过期上传会话失败 sessionId={}: {}", session.getId(), e.getMessage());
            }
        }
        return count;
    }

    public ReconcileResult reconcileStorage()
    {
        ReconcileResult result = new ReconcileResult();
        Long companyId = properties.getCompanyId();
        List<SysFileBlob> blobs = blobMapper.selectList(new LambdaQueryWrapper<SysFileBlob>()
                .eq(SysFileBlob::getCompanyId, companyId)
                .ne(SysFileBlob::getBlobStatus, BlobStatus.DELETED.name())
                .orderByAsc(SysFileBlob::getId));
        if (blobs == null)
        {
            blobs = new ArrayList<>();
        }
        Set<String> knownKeys = new HashSet<>();
        for (SysFileBlob blob : blobs)
        {
            result.checked++;
            if (blob.getStorageKey() != null)
            {
                knownKeys.add(blob.getStorageKey());
            }
            String status = blob.getBlobStatus();
            if (BlobStatus.DELETING.name().equals(status))
            {
                if (deleteDetachedBlob(new DetachedBlob(blob.getId(), blob.getCompanyId(), blob.getStorageType(),
                        blob.getStorageKey())))
                {
                    result.retriedDeletions++;
                }
                continue;
            }
            if (!BlobStatus.ACTIVE.name().equals(status))
            {
                continue;
            }
            try
            {
                StorageMetadata metadata = storageProvider.getMetadata(blob.getStorageKey());
                if (metadata == null || !metadata.isExists())
                {
                    if (quarantineBlobAndAudit(blob, "存储对账：物理文件缺失"))
                    {
                        result.quarantined++;
                    }
                    continue;
                }
                if (metadata.getSize() != blob.getFileSize())
                {
                    if (quarantineBlobAndAudit(blob, "存储对账：物理文件大小不一致"))
                    {
                        result.quarantined++;
                    }
                    continue;
                }
                Path localPath = storageProvider.locate(blob.getStorageKey());
                if (localPath != null && Files.isRegularFile(localPath))
                {
                    String actualHash = FileHashUtils.sha256(localPath);
                    if (!actualHash.equalsIgnoreCase(blob.getFileHash()))
                    {
                        if (quarantineBlobAndAudit(blob, "存储对账：文件哈希不一致"))
                        {
                            result.quarantined++;
                        }
                    }
                }
            }
            catch (Exception e)
            {
                log.warn("存储对账检查失败 blobId={}: {}", blob.getId(), e.getMessage());
            }
        }
        if (storageProvider instanceof LocalFileStorageProvider local)
        {
            result.orphanMoved = moveOrphanObjects(local, companyId, knownKeys);
        }
        return result;
    }

    public int cleanupPreviewCache()
    {
        if (!(storageProvider instanceof LocalFileStorageProvider local))
        {
            return 0;
        }
        Path previewDir = local.getRoot().resolve("preview");
        if (!Files.isDirectory(previewDir))
        {
            return 0;
        }
        Long companyId = properties.getCompanyId();
        long expireMs = Math.max(1, properties.getPreview().getCacheExpireHours()) * 3600_000L;
        long expireBefore = System.currentTimeMillis() - expireMs;
        Map<Long, Boolean> fileAliveCache = new HashMap<>();
        int deleted = 0;
        try (Stream<Path> stream = Files.walk(previewDir))
        {
            List<Path> paths = stream.sorted(Comparator.reverseOrder()).toList();
            for (Path path : paths)
            {
                if (Files.isDirectory(path))
                {
                    deleteEmptyDirQuietly(path, previewDir);
                    continue;
                }
                if (!Files.isRegularFile(path))
                {
                    continue;
                }
                boolean shouldDelete = false;
                Path rel = previewDir.relativize(path);
                if (rel.getNameCount() > 0)
                {
                    Long fileId = FileIdUtils.parseLong(rel.getName(0).toString());
                    if (fileId == null)
                    {
                        shouldDelete = true;
                    }
                    else
                    {
                        Boolean alive = fileAliveCache.computeIfAbsent(fileId, id -> {
                            SysFile file = fileMapper.selectByIdAndCompany(id, companyId);
                            return file != null && !FileStatus.DELETED.name().equals(file.getFileStatus());
                        });
                        if (!alive)
                        {
                            shouldDelete = true;
                        }
                    }
                }
                if (!shouldDelete)
                {
                    try
                    {
                        shouldDelete = Files.getLastModifiedTime(path).toMillis() < expireBefore;
                    }
                    catch (IOException e)
                    {
                        shouldDelete = false;
                    }
                }
                if (shouldDelete)
                {
                    try
                    {
                        if (Files.deleteIfExists(path))
                        {
                            deleted++;
                        }
                    }
                    catch (IOException e)
                    {
                        log.debug("删除预览缓存失败 path={}: {}", path, e.getMessage());
                    }
                }
            }
        }
        catch (IOException e)
        {
            log.warn("清理预览缓存失败: {}", e.getMessage());
        }
        return deleted;
    }

    /**
     * 删除 DELETING→DELETED 的文件并尝试删除其独占物理对象；返回是否完成了文件状态迁移。
     */
    private boolean finishDeletingFile(Long fileId, Long companyId)
    {
        DeletionOutcome outcome = lifecycleTxService.markFileDeletedAndDetachBlob(fileId, companyId);
        if (outcome == null || !outcome.isDeleted())
        {
            return false;
        }
        Long blobId = null;
        if (outcome.getDetachedBlob() != null)
        {
            blobId = outcome.getDetachedBlob().getBlobId();
            deleteDetachedBlob(outcome.getDetachedBlob());
        }
        auditService.success(OperationType.CLEANUP, companyId, fileId, blobId, null, null);
        return true;
    }

    private boolean deleteDetachedBlob(DetachedBlob detached)
    {
        if (detached == null)
        {
            return false;
        }
        try
        {
            if (detached.getStorageKey() != null && storageProvider.exists(detached.getStorageKey()))
            {
                storageProvider.delete(detached.getStorageKey());
            }
            lifecycleTxService.markBlobDeleted(detached.getBlobId(), detached.getCompanyId());
            return true;
        }
        catch (Exception e)
        {
            log.warn("删除物理文件失败 blobId={}: {}", detached.getBlobId(), e.getMessage());
            auditService.failure(OperationType.CLEANUP, detached.getCompanyId(), null, detached.getBlobId(), null, null,
                    "物理文件删除失败，等待重试");
            return false;
        }
    }

    private boolean quarantineBlobAndAudit(SysFileBlob blob, String reason)
    {
        try
        {
            boolean updated = lifecycleTxService.quarantineBlob(blob.getId(), blob.getCompanyId());
            if (updated)
            {
                auditService.failure(OperationType.QUARANTINE, blob.getCompanyId(), null, blob.getId(), null, null,
                        reason);
            }
            return updated;
        }
        catch (Exception e)
        {
            log.warn("隔离异常物理对象失败 blobId={}: {}", blob.getId(), e.getMessage());
            return false;
        }
    }

    private int moveOrphanObjects(LocalFileStorageProvider local, Long companyId, Set<String> knownKeys)
    {
        Path root = local.getRoot();
        Path objectsDir = root.resolve("objects");
        if (!Files.isDirectory(objectsDir))
        {
            return 0;
        }
        long modifiedBefore = System.currentTimeMillis() - ORPHAN_OBJECT_GRACE_MS;
        int moved = 0;
        try (Stream<Path> stream = Files.walk(objectsDir))
        {
            List<Path> files = stream.filter(Files::isRegularFile).toList();
            for (Path file : files)
            {
                String key = root.relativize(file).toString().replace('\\', '/');
                if (knownKeys.contains(key))
                {
                    continue;
                }
                try
                {
                    if (Files.getLastModifiedTime(file).toMillis() > modifiedBefore)
                    {
                        continue;
                    }
                }
                catch (IOException e)
                {
                    continue;
                }
                try
                {
                    local.move(key, "trash/" + key);
                    auditService.success(OperationType.CLEANUP, companyId, null, null, null, null);
                    moved++;
                }
                catch (Exception e)
                {
                    log.warn("回收孤立物理文件失败 key={}: {}", key, e.getMessage());
                }
            }
        }
        catch (IOException e)
        {
            log.warn("扫描孤立物理文件失败: {}", e.getMessage());
        }
        return moved;
    }

    private void deleteChunkObjects(SysFileUploadSession session)
    {
        String prefix = session.getStorageTempKey();
        if (prefix == null || prefix.isBlank())
        {
            return;
        }
        int total = session.getTotalChunks() == null ? 0 : session.getTotalChunks();
        for (int i = 0; i < total; i++)
        {
            try
            {
                storageProvider.delete(StorageKeyGenerator.chunkKey(prefix, i));
            }
            catch (Exception ignored)
            {
                // 分片临时对象清理失败可忽略
            }
        }
    }

    private void deleteEmptyDirQuietly(Path dir, Path previewDir)
    {
        if (dir.equals(previewDir))
        {
            return;
        }
        try (Stream<Path> children = Files.list(dir))
        {
            if (children.findAny().isEmpty())
            {
                Files.deleteIfExists(dir);
            }
        }
        catch (IOException ignored)
        {
            // 空目录清理失败可忽略
        }
    }

    public static final class ReconcileResult
    {
        private int checked;

        private int quarantined;

        private int orphanMoved;

        private int retriedDeletions;

        public int getChecked()
        {
            return checked;
        }

        public int getQuarantined()
        {
            return quarantined;
        }

        public int getOrphanMoved()
        {
            return orphanMoved;
        }

        public int getRetriedDeletions()
        {
            return retriedDeletions;
        }
    }
}
