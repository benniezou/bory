package com.bory.dms.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.dto.ChunkInitRequest;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileDirectory;
import com.bory.dms.domain.entity.SysFileUploadSession;
import com.bory.dms.domain.enums.OperationType;
import com.bory.dms.domain.enums.UploadSessionStatus;
import com.bory.dms.domain.vo.ChunkSessionVO;
import com.bory.dms.domain.vo.FileUploadResult;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileUploadSessionMapper;
import com.bory.dms.security.FileHashUtils;
import com.bory.dms.security.FileNameSanitizer;
import com.bory.dms.security.FileUploadValidator;
import com.bory.dms.security.ValidatedFileInfo;
import com.bory.dms.storage.FileStorageProvider;
import com.bory.dms.storage.LocalFileStorageProvider;
import com.bory.dms.support.FileDateUtils;
import com.bory.dms.support.FileIdUtils;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;
import com.bory.dms.support.StorageKeyGenerator;

/**
 * 分片上传/断点续传服务：会话初始化、分片幂等上传、状态查询、合并校验（SHA-256 与安全校验）与取消。
 */
@Service
public class FileChunkUploadService
{
    private static final Logger log = LoggerFactory.getLogger(FileChunkUploadService.class);

    private final FileProperties properties;

    private final FileOperatorProvider operatorProvider;

    private final FileUploadService uploadService;

    private final FileUploadValidator validator;

    private final FileStorageProvider storageProvider;

    private final SysFileUploadSessionMapper sessionMapper;

    private final FileChunkTxService chunkTxService;

    private final FileAuditService auditService;

    private final FileDirectoryService directoryService;

    public FileChunkUploadService(FileProperties properties, FileOperatorProvider operatorProvider,
            FileUploadService uploadService, FileUploadValidator validator, FileStorageProvider storageProvider,
            SysFileUploadSessionMapper sessionMapper, FileChunkTxService chunkTxService, FileAuditService auditService,
            FileDirectoryService directoryService)
    {
        this.properties = properties;
        this.operatorProvider = operatorProvider;
        this.uploadService = uploadService;
        this.validator = validator;
        this.storageProvider = storageProvider;
        this.sessionMapper = sessionMapper;
        this.chunkTxService = chunkTxService;
        this.auditService = auditService;
        this.directoryService = directoryService;
    }

    public ChunkSessionVO init(ChunkInitRequest request)
    {
        requireChunkEnabled();
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        if (request == null)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "分片上传参数不能为空");
        }
        String rawName = FileIdUtils.trimToNull(request.getOriginalName());
        if (rawName == null)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "文件名不能为空");
        }
        String originalName = FileNameSanitizer.sanitize(rawName);
        String ext = FileNameSanitizer.extensionOf(originalName);
        if (ext.isEmpty() || !validator.isAllowedExtension(ext))
        {
            throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "不支持的文件类型");
        }
        Long totalSize = request.getTotalSize();
        if (totalSize == null || totalSize <= 0)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "文件大小不合法");
        }
        if (totalSize > properties.getUpload().getMaxFileSize())
        {
            throw new FileException(FileErrorCode.FILE_SIZE_EXCEEDED, "文件大小超过上限");
        }
        String fileHash = FileIdUtils.trimToNull(request.getFileHash());
        if (fileHash == null || !FileHashUtils.isSha256Hex(fileHash))
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "文件哈希格式不正确");
        }
        fileHash = fileHash.toLowerCase(Locale.ROOT);
        long chunkSize = request.getChunkSize() == null ? properties.getChunk().getChunkSize()
                : request.getChunkSize();
        if (chunkSize <= 0 || chunkSize > properties.getUpload().getMaxFileSize())
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "分片大小不合法");
        }
        long chunkCount = (totalSize + chunkSize - 1) / chunkSize;
        if (chunkCount > properties.getChunk().getMaxChunks())
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "分片数量超过上限");
        }
        SysFileDirectory directory = directoryService.resolveDirectoryForUpload(companyId, request.getDirectoryId());
        Date now = new Date();
        SysFileUploadSession session = new SysFileUploadSession();
        session.setCompanyId(companyId);
        session.setDirectoryId(directory.getId());
        session.setUploadUserId(operator.getUserId());
        session.setOriginalName(originalName);
        session.setTotalSize(totalSize);
        session.setFileHash(fileHash);
        session.setChunkSize(chunkSize);
        session.setTotalChunks((int) chunkCount);
        session.setUploadedChunks(0);
        session.setSessionStatus(UploadSessionStatus.INITIALIZED.name());
        session.setExpireTime(FileDateUtils.plusHours(now, Math.max(1, properties.getChunk().getSessionExpireHours())));
        session.setCreateTime(now);
        session.setUpdateTime(now);
        sessionMapper.insert(session);
        session.setStorageTempKey(StorageKeyGenerator.chunkPrefix(session.getId()));
        sessionMapper.updateById(session);
        return toVO(session);
    }

    public ChunkSessionVO uploadChunk(Long sessionId, Integer chunkIndex, MultipartFile chunk)
    {
        requireChunkEnabled();
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        if (chunk == null || chunk.isEmpty())
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "分片文件不能为空");
        }
        if (chunkIndex == null || chunkIndex < 0)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "分片序号不合法");
        }
        SysFileUploadSession session = sessionMapper.selectByIdAndCompany(sessionId, companyId);
        if (session == null)
        {
            throw new FileException(FileErrorCode.UPLOAD_SESSION_EXPIRED, "上传会话不存在或已过期");
        }
        checkOwner(session, operator);
        String status = session.getSessionStatus();
        if (UploadSessionStatus.COMPLETED.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "上传会话已完成");
        }
        if (UploadSessionStatus.COMPLETING.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "上传会话正在合并");
        }
        if (UploadSessionStatus.EXPIRED.name().equals(status))
        {
            throw new FileException(FileErrorCode.UPLOAD_SESSION_EXPIRED);
        }
        Date now = new Date();
        if (session.getExpireTime() != null && !session.getExpireTime().after(now))
        {
            sessionMapper.updateProgress(session.getId(), companyId, UploadSessionStatus.EXPIRED.name(),
                    session.getUploadedChunks());
            throw new FileException(FileErrorCode.UPLOAD_SESSION_EXPIRED);
        }
        int totalChunks = session.getTotalChunks() == null ? 0 : session.getTotalChunks();
        if (chunkIndex >= totalChunks)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "分片序号超出范围");
        }
        long chunkSize = session.getChunkSize() == null || session.getChunkSize() <= 0
                ? properties.getChunk().getChunkSize()
                : session.getChunkSize();
        long expectedSize = chunkIndex == totalChunks - 1
                ? session.getTotalSize() - chunkSize * (totalChunks - 1)
                : chunkSize;
        if (chunk.getSize() != expectedSize)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "分片大小不正确");
        }
        String key = chunkKey(session, chunkIndex);
        boolean existedBefore = storageProvider.exists(key);
        try (InputStream in = chunk.getInputStream())
        {
            storageProvider.put(in, key, chunk.getSize(), "application/octet-stream");
        }
        catch (FileException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "分片写入失败", e);
        }
        int uploaded = session.getUploadedChunks() == null ? 0 : session.getUploadedChunks();
        if (!existedBefore)
        {
            uploaded = Math.min(totalChunks, uploaded + 1);
        }
        sessionMapper.updateProgress(session.getId(), companyId, UploadSessionStatus.UPLOADING.name(), uploaded);
        session.setSessionStatus(UploadSessionStatus.UPLOADING.name());
        session.setUploadedChunks(uploaded);
        return toVO(session);
    }

    public ChunkSessionVO status(Long sessionId)
    {
        requireChunkEnabled();
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        SysFileUploadSession session = sessionMapper.selectByIdAndCompany(sessionId, companyId);
        if (session == null)
        {
            throw new FileException(FileErrorCode.UPLOAD_SESSION_EXPIRED, "上传会话不存在或已过期");
        }
        checkOwner(session, operator);
        String status = session.getSessionStatus();
        boolean active = UploadSessionStatus.INITIALIZED.name().equals(status)
                || UploadSessionStatus.UPLOADING.name().equals(status)
                || UploadSessionStatus.FAILED.name().equals(status);
        if (active)
        {
            Date now = new Date();
            if (session.getExpireTime() != null && !session.getExpireTime().after(now))
            {
                sessionMapper.updateProgress(session.getId(), companyId, UploadSessionStatus.EXPIRED.name(),
                        session.getUploadedChunks());
                session.setSessionStatus(UploadSessionStatus.EXPIRED.name());
            }
            else
            {
                int actual = countUploadedChunks(session);
                int recorded = session.getUploadedChunks() == null ? 0 : session.getUploadedChunks();
                if (actual != recorded)
                {
                    sessionMapper.updateProgress(session.getId(), companyId, session.getSessionStatus(), actual);
                    session.setUploadedChunks(actual);
                }
            }
        }
        return toVO(session);
    }

    public FileUploadResult complete(Long sessionId)
    {
        requireChunkEnabled();
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        SysFileUploadSession session = null;
        boolean completed = false;
        Path merged = null;
        try
        {
            session = chunkTxService.beginCompleting(sessionId, companyId, operator.getUserId(), operator.isAdmin(),
                    new Date());
            SysFileDirectory directory = session.getDirectoryId() == null
                    ? directoryService.getDefaultDirectory(companyId)
                    : directoryService.requireUploadableDirectory(companyId, session.getDirectoryId());
            int totalChunks = session.getTotalChunks() == null ? 0 : session.getTotalChunks();
            for (int i = 0; i < totalChunks; i++)
            {
                if (!storageProvider.exists(chunkKey(session, i)))
                {
                    throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "分片不完整，请重新上传缺失分片");
                }
            }
            merged = createMergedTempFile();
            try (OutputStream out = Files.newOutputStream(merged, StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE))
            {
                for (int i = 0; i < totalChunks; i++)
                {
                    try (InputStream in = storageProvider.get(chunkKey(session, i)))
                    {
                        if (in == null)
                        {
                            throw new FileException(FileErrorCode.STORAGE_OBJECT_NOT_FOUND, "分片对象不存在");
                        }
                        in.transferTo(out);
                    }
                }
            }
            long mergedSize = Files.size(merged);
            if (session.getTotalSize() == null || mergedSize != session.getTotalSize())
            {
                throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "合并后文件大小与声明不一致");
            }
            ValidatedFileInfo info = validator.validate(merged, session.getOriginalName(), session.getTotalSize(), null,
                    null);
            if (!info.getFileHash().equalsIgnoreCase(session.getFileHash()))
            {
                throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "文件 SHA-256 校验失败");
            }
            SysFile file = uploadService.storeValidatedFile(info, merged, companyId, operator.getUserId(),
                    directory.getId());
            chunkTxService.markCompleted(session.getId(), companyId);
            completed = true;
            auditService.success(OperationType.UPLOAD, companyId, file.getId(), file.getBlobId(), null,
                    operator.getUserId());
            deleteChunksQuietly(session);
            return toUploadResult(file, info, directory);
        }
        catch (FileException e)
        {
            markFailedQuietly(session, completed, companyId);
            auditService.failure(OperationType.UPLOAD, companyId, null, null, null, operator.getUserId(), e.getMessage());
            throw e;
        }
        catch (IOException e)
        {
            log.warn("分片合并失败 sessionId={}: {}", sessionId, e.getMessage());
            markFailedQuietly(session, completed, companyId);
            auditService.failure(OperationType.UPLOAD, companyId, null, null, null, operator.getUserId(), "分片合并失败");
            throw new FileException(FileErrorCode.UPLOAD_FAILED, "分片合并失败", e);
        }
        catch (RuntimeException e)
        {
            log.error("分片合并异常 sessionId={}", sessionId, e);
            markFailedQuietly(session, completed, companyId);
            auditService.failure(OperationType.UPLOAD, companyId, null, null, null, operator.getUserId(), "分片合并失败");
            throw e;
        }
        finally
        {
            deleteLocalQuietly(merged);
        }
    }

    public void cancel(Long sessionId)
    {
        requireChunkEnabled();
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        SysFileUploadSession session = chunkTxService.cancel(sessionId, companyId, operator.getUserId(),
                operator.isAdmin());
        deleteChunksQuietly(session);
    }

    private void requireChunkEnabled()
    {
        if (!properties.isEnabled())
        {
            throw new FileException(FileErrorCode.FILE_DISABLED);
        }
        if (!properties.getChunk().isEnabled())
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "分片上传未启用");
        }
    }

    private void checkOwner(SysFileUploadSession session, FileOperator operator)
    {
        if (operator.isAdmin())
        {
            return;
        }
        if (operator.getUserId() == null || !operator.getUserId().equals(session.getUploadUserId()))
        {
            throw new FileException(FileErrorCode.ACCESS_DENIED, "无权操作该上传会话");
        }
    }

    private String chunkKey(SysFileUploadSession session, int index)
    {
        String prefix = session.getStorageTempKey();
        if (prefix == null || prefix.isBlank())
        {
            prefix = StorageKeyGenerator.chunkPrefix(session.getId());
        }
        return StorageKeyGenerator.chunkKey(prefix, index);
    }

    private int countUploadedChunks(SysFileUploadSession session)
    {
        int totalChunks = session.getTotalChunks() == null ? 0 : session.getTotalChunks();
        int count = 0;
        for (int i = 0; i < totalChunks; i++)
        {
            if (storageProvider.exists(chunkKey(session, i)))
            {
                count++;
            }
        }
        return count;
    }

    private void markFailedQuietly(SysFileUploadSession session, boolean completed, Long companyId)
    {
        if (session == null || completed)
        {
            return;
        }
        try
        {
            chunkTxService.markFailed(session.getId(), companyId);
        }
        catch (Exception e)
        {
            log.warn("标记分片会话失败状态异常 sessionId={}: {}", session.getId(), e.getMessage());
        }
    }

    private Path createMergedTempFile() throws IOException
    {
        Path tempDir = resolveTempDir();
        Files.createDirectories(tempDir);
        return tempDir.resolve("chunk-merge-" + UUID.randomUUID().toString().replace("-", "") + ".tmp");
    }

    private Path resolveTempDir()
    {
        if (storageProvider instanceof LocalFileStorageProvider local)
        {
            return local.getRoot().resolve("temp");
        }
        return Path.of(System.getProperty("java.io.tmpdir"), "bory-file-temp");
    }

    private void deleteChunksQuietly(SysFileUploadSession session)
    {
        if (session == null)
        {
            return;
        }
        int totalChunks = session.getTotalChunks() == null ? 0 : session.getTotalChunks();
        for (int i = 0; i < totalChunks; i++)
        {
            try
            {
                storageProvider.delete(chunkKey(session, i));
            }
            catch (Exception ignored)
            {
                // 分片临时对象清理失败可忽略
            }
        }
    }

    private void deleteLocalQuietly(Path tempFile)
    {
        if (tempFile == null)
        {
            return;
        }
        try
        {
            Files.deleteIfExists(tempFile);
        }
        catch (IOException ignored)
        {
            // 临时文件清理失败不影响结果
        }
    }

    private ChunkSessionVO toVO(SysFileUploadSession session)
    {
        ChunkSessionVO vo = new ChunkSessionVO();
        vo.setSessionId(session.getId());
        vo.setOriginalName(session.getOriginalName());
        vo.setDirectoryId(session.getDirectoryId());
        vo.setTotalSize(session.getTotalSize());
        vo.setFileHash(session.getFileHash());
        vo.setChunkSize(session.getChunkSize());
        vo.setTotalChunks(session.getTotalChunks());
        vo.setUploadedChunks(session.getUploadedChunks() == null ? 0 : session.getUploadedChunks());
        vo.setStatus(session.getSessionStatus());
        vo.setExpireTime(session.getExpireTime());
        return vo;
    }

    private FileUploadResult toUploadResult(SysFile file, ValidatedFileInfo info, SysFileDirectory directory)
    {
        FileUploadResult result = new FileUploadResult();
        result.setFileId(String.valueOf(file.getId()));
        result.setOriginalName(file.getOriginalName());
        result.setFileSize(info.getFileSize());
        result.setFileExt(file.getFileExt());
        result.setContentType(file.getContentType());
        result.setFileCategory(file.getFileCategory());
        result.setFileStatus(file.getFileStatus());
        result.setUploadTime(FileDateUtils.format(file.getUploadTime()));
        result.setDirectoryId(file.getDirectoryId() == null ? null : String.valueOf(file.getDirectoryId()));
        result.setDirectoryName(directory == null ? null : directory.getDirectoryName());
        return result;
    }
}
