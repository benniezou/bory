package com.bory.dms.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.dto.FileUploadCommand;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.entity.SysFileBusinessType;
import com.bory.dms.domain.entity.SysFileDirectory;
import com.bory.dms.domain.enums.BlobStatus;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.domain.enums.OperationType;
import com.bory.dms.domain.vo.FileBatchUploadFailure;
import com.bory.dms.domain.vo.FileBatchUploadResult;
import com.bory.dms.domain.vo.FileUploadResult;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.security.FileUploadValidator;
import com.bory.dms.security.ValidatedFileInfo;
import com.bory.dms.storage.FileStorageProvider;
import com.bory.dms.storage.LocalFileStorageProvider;
import com.bory.dms.storage.StorageResult;
import com.bory.dms.support.FileDateUtils;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;
import com.bory.dms.support.StorageKeyGenerator;

/**
 * 文件上传服务：临时写入 → 安全校验 → SHA-256 去重 → 原子落盘 → 数据库事务 → 失败补偿清理 → 审计。
 */
@Service
public class FileUploadService
{
    private static final Logger log = LoggerFactory.getLogger(FileUploadService.class);

    private final FileProperties properties;

    private final FileOperatorProvider operatorProvider;

    private final FileUploadValidator validator;

    private final FileStorageProvider storageProvider;

    private final SysFileBlobMapper blobMapper;

    private final FileUploadTxService uploadTxService;

    private final FileBusinessConfigService configService;

    private final FileAuditService auditService;

    private final FileDirectoryService directoryService;

    public FileUploadService(FileProperties properties, FileOperatorProvider operatorProvider,
            FileUploadValidator validator, FileStorageProvider storageProvider, SysFileBlobMapper blobMapper,
            FileUploadTxService uploadTxService, FileBusinessConfigService configService,
            FileAuditService auditService, FileDirectoryService directoryService)
    {
        this.properties = properties;
        this.operatorProvider = operatorProvider;
        this.validator = validator;
        this.storageProvider = storageProvider;
        this.blobMapper = blobMapper;
        this.uploadTxService = uploadTxService;
        this.configService = configService;
        this.auditService = auditService;
        this.directoryService = directoryService;
    }

    public FileUploadResult upload(FileUploadCommand command)
    {
        requireEnabled();
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        MultipartFile multipartFile = command == null ? null : command.getFile();
        String rawName = multipartFile == null ? null : multipartFile.getOriginalFilename();
        if (multipartFile == null || multipartFile.isEmpty())
        {
            auditService.failure(OperationType.UPLOAD, companyId, null, null, null, operator.getUserId(), "上传文件不能为空");
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "上传文件不能为空");
        }
        try
        {
            Long businessMaxSize = null;
            Set<String> allowedCategories = null;
            String businessType = trimToNull(command.getBusinessType());
            if (businessType != null)
            {
                SysFileBusinessType businessConfig = configService.requireEnabledBusinessType(businessType);
                businessMaxSize = businessConfig.getMaxFileSize();
                allowedCategories = configService.allowedCategories(businessConfig);
                String attachmentType = trimToNull(command.getAttachmentType());
                if (attachmentType != null)
                {
                    configService.requireEnabledAttachmentType(businessConfig.getBusinessType(), attachmentType);
                }
            }
            SysFileDirectory directory = directoryService.resolveDirectoryForUpload(companyId, command.getDirectoryId());
            Path tempFile = writeTempFile(multipartFile);
            try
            {
                ValidatedFileInfo info = validator.validate(tempFile, rawName, multipartFile.getSize(), businessMaxSize,
                        allowedCategories);
                SysFile file = storeValidatedFile(info, tempFile, companyId, operator.getUserId(), directory.getId());
                auditService.success(OperationType.UPLOAD, companyId, file.getId(), file.getBlobId(), null,
                        operator.getUserId());
                return toResult(file, info, directory);
            }
            finally
            {
                deleteLocalQuietly(tempFile);
            }
        }
        catch (FileException e)
        {
            auditService.failure(OperationType.UPLOAD, companyId, null, null, null, operator.getUserId(), e.getMessage());
            throw e;
        }
        catch (Exception e)
        {
            log.error("文件上传失败 name={}", rawName, e);
            auditService.failure(OperationType.UPLOAD, companyId, null, null, null, operator.getUserId(), "文件上传失败");
            throw new FileException(FileErrorCode.UPLOAD_FAILED, null, e);
        }
    }

    public FileBatchUploadResult batchUpload(List<MultipartFile> files, String uploadPurpose, String businessType,
            String attachmentType, Long directoryId)
    {
        requireEnabled();
        if (files == null || files.isEmpty())
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "上传文件列表不能为空");
        }
        int maxFiles = properties.getUpload().getMaxFilesPerRequest();
        if (files.size() > maxFiles)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "单次最多上传 " + maxFiles + " 个文件");
        }
        FileBatchUploadResult result = new FileBatchUploadResult();
        for (MultipartFile file : files)
        {
            FileUploadCommand command = new FileUploadCommand();
            command.setFile(file);
            command.setUploadPurpose(uploadPurpose);
            command.setBusinessType(businessType);
            command.setAttachmentType(attachmentType);
            command.setDirectoryId(directoryId);
            try
            {
                result.getSuccessList().add(upload(command));
            }
            catch (FileException e)
            {
                String name = file == null ? null : file.getOriginalFilename();
                result.getFailureList()
                        .add(new FileBatchUploadFailure(name, e.getErrorCode().getCode(), e.getMessage()));
            }
            catch (Exception e)
            {
                log.error("批量上传单文件失败 name={}", file == null ? null : file.getOriginalFilename(), e);
                String name = file == null ? null : file.getOriginalFilename();
                result.getFailureList().add(new FileBatchUploadFailure(name, FileErrorCode.UPLOAD_FAILED.getCode(),
                        FileErrorCode.UPLOAD_FAILED.getDefaultMessage()));
            }
        }
        return result;
    }

    /**
     * 将已校验的临时文件持久化为物理对象 + TEMPORARY 文件记录（供普通上传与分片合并复用）。
     * 调用方负责清理 tempFile 与写入审计日志。
     */
    public SysFile storeValidatedFile(ValidatedFileInfo info, Path tempFile, Long companyId, Long operatorId,
            Long directoryId)
    {
        requireEnabled();
        Long targetDirectoryId = directoryId;
        if (targetDirectoryId == null)
        {
            targetDirectoryId = directoryService.getDefaultDirectory(companyId).getId();
        }
        Date now = new Date();
        SysFileBlob existing = blobMapper.selectByHash(companyId, info.getFileHash(), info.getFileSize());
        if (existing != null)
        {
            return handleExistingBlob(existing, info, tempFile, companyId, operatorId, targetDirectoryId, now);
        }
        String newKey = StorageKeyGenerator.objectKey(companyId, info.getFileHash());
        StorageResult stored = putObject(tempFile, newKey, info);
        try
        {
            SysFileBlob blob = new SysFileBlob();
            blob.setCompanyId(companyId);
            blob.setStorageType(stored.getStorageType());
            blob.setStorageBucket("");
            blob.setStorageKey(stored.getStorageKey());
            blob.setFileHash(info.getFileHash());
            blob.setFileSize(info.getFileSize());
            blob.setBlobStatus(BlobStatus.ACTIVE.name());
            blob.setCreateTime(now);
            blob.setUpdateTime(now);
            return uploadTxService.createBlobAndFile(blob, info, operatorId, targetDirectoryId, now);
        }
        catch (DuplicateKeyException race)
        {
            deleteObjectQuietly(stored.getStorageKey());
            SysFileBlob raced = blobMapper.selectByHash(companyId, info.getFileHash(), info.getFileSize());
            if (raced == null)
            {
                throw new FileException(FileErrorCode.UPLOAD_FAILED, "文件对象并发创建失败，请重试");
            }
            return handleExistingBlob(raced, info, tempFile, companyId, operatorId, targetDirectoryId, now);
        }
        catch (RuntimeException e)
        {
            deleteObjectQuietly(stored.getStorageKey());
            throw e;
        }
    }

    private SysFile handleExistingBlob(SysFileBlob existing, ValidatedFileInfo info, Path tempFile, Long companyId,
            Long operatorId, Long directoryId, Date now)
    {
        String status = existing.getBlobStatus();
        if (BlobStatus.QUARANTINED.name().equals(status))
        {
            throw new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "同内容文件已被隔离，禁止上传");
        }
        if (BlobStatus.DELETING.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_DELETING);
        }
        if (BlobStatus.ACTIVE.name().equals(status))
        {
            return uploadTxService.createFile(existing, info, operatorId, directoryId, now);
        }
        if (BlobStatus.DELETED.name().equals(status))
        {
            String newKey = StorageKeyGenerator.objectKey(companyId, info.getFileHash());
            StorageResult stored = putObject(tempFile, newKey, info);
            try
            {
                SysFile file = uploadTxService.reactivateBlobAndCreateFile(existing.getId(), companyId,
                        stored.getStorageType(), stored.getStorageKey(), info, operatorId, directoryId, now);
                SysFileBlob after = blobMapper.selectByIdAndCompany(existing.getId(), companyId);
                if (after != null && !stored.getStorageKey().equals(after.getStorageKey()))
                {
                    deleteObjectQuietly(stored.getStorageKey());
                }
                return file;
            }
            catch (RuntimeException e)
            {
                deleteObjectQuietly(stored.getStorageKey());
                throw e;
            }
        }
        throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED);
    }

    private StorageResult putObject(Path tempFile, String storageKey, ValidatedFileInfo info)
    {
        try (InputStream in = Files.newInputStream(tempFile))
        {
            return storageProvider.put(in, storageKey, info.getFileSize(), info.getContentType());
        }
        catch (FileException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "文件存储失败", e);
        }
    }

    private void deleteObjectQuietly(String storageKey)
    {
        if (storageKey == null)
        {
            return;
        }
        try
        {
            storageProvider.delete(storageKey);
        }
        catch (Exception e)
        {
            log.warn("补偿删除物理文件失败 key={}: {}", storageKey, e.getMessage());
        }
    }

    private Path writeTempFile(MultipartFile multipartFile)
    {
        Path tempDir = resolveTempDir();
        try
        {
            Files.createDirectories(tempDir);
            Path tempFile = tempDir.resolve("upload-" + UUID.randomUUID().toString().replace("-", "") + ".tmp");
            try (InputStream in = multipartFile.getInputStream())
            {
                Files.copy(in, tempFile, StandardCopyOption.REPLACE_EXISTING);
            }
            return tempFile;
        }
        catch (IOException e)
        {
            throw new FileException(FileErrorCode.UPLOAD_FAILED, "写入临时文件失败", e);
        }
    }

    private Path resolveTempDir()
    {
        if (storageProvider instanceof LocalFileStorageProvider local)
        {
            return local.getRoot().resolve("temp");
        }
        return Path.of(System.getProperty("java.io.tmpdir"), "bory-file-temp");
    }

    private void requireEnabled()
    {
        if (!properties.isEnabled())
        {
            throw new FileException(FileErrorCode.FILE_DISABLED);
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
            // 临时文件清理失败不影响上传结果
        }
    }

    private FileUploadResult toResult(SysFile file, ValidatedFileInfo info, SysFileDirectory directory)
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

    private static String trimToNull(String value)
    {
        if (value == null)
        {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
