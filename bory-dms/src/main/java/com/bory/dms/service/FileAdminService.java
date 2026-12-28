package com.bory.dms.service;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.dto.FileAdminQuery;
import com.bory.dms.domain.dto.FileMoveRequest;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.entity.SysFileDirectory;
import com.bory.dms.domain.entity.SysFileOperationLog;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.domain.enums.OperationType;
import com.bory.dms.domain.vo.FileAdminDetailVO;
import com.bory.dms.domain.vo.FileAdminStatsVO;
import com.bory.dms.domain.vo.FileAdminVO;
import com.bory.dms.domain.vo.FileOperationLogVO;
import com.bory.dms.domain.vo.FileUploadUserVO;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileDirectoryMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileOperationLogMapper;
import com.bory.dms.mapper.SysFileRelationMapper;
import com.bory.dms.support.FileDateUtils;
import com.bory.dms.support.FileIdUtils;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;

/**
 * 文件管理后台服务：分页查询、详情、存储统计、审计日志、隔离/恢复/逻辑删除与手动清理。
 */
@Service
public class FileAdminService
{
    private static final Logger log = LoggerFactory.getLogger(FileAdminService.class);

    private static final int MAX_PAGE_SIZE = 200;

    private static final int UPLOAD_USER_OPTION_LIMIT = 20;

    private static final int DETAIL_LOG_LIMIT = 100;

    private final FileProperties properties;

    private final FileOperatorProvider operatorProvider;

    private final SysFileMapper fileMapper;

    private final SysFileBlobMapper blobMapper;

    private final SysFileRelationMapper relationMapper;

    private final SysFileOperationLogMapper logMapper;

    private final FileLifecycleTxService lifecycleTxService;

    private final FileCleanupService cleanupService;

    private final FileAuditService auditService;

    private final SysFileDirectoryMapper directoryMapper;

    private final FileDirectoryService directoryService;

    public FileAdminService(FileProperties properties, FileOperatorProvider operatorProvider,
            SysFileMapper fileMapper, SysFileBlobMapper blobMapper, SysFileRelationMapper relationMapper,
            SysFileOperationLogMapper logMapper, FileLifecycleTxService lifecycleTxService,
            FileCleanupService cleanupService, FileAuditService auditService,
            SysFileDirectoryMapper directoryMapper, FileDirectoryService directoryService)
    {
        this.properties = properties;
        this.operatorProvider = operatorProvider;
        this.fileMapper = fileMapper;
        this.blobMapper = blobMapper;
        this.relationMapper = relationMapper;
        this.logMapper = logMapper;
        this.lifecycleTxService = lifecycleTxService;
        this.cleanupService = cleanupService;
        this.auditService = auditService;
        this.directoryMapper = directoryMapper;
        this.directoryService = directoryService;
    }

    public IPage<FileAdminVO> page(FileAdminQuery query, int pageNum, int pageSize)
    {
        Long companyId = properties.getCompanyId();
        FileAdminQuery normalized = normalizeQuery(query);
        int safePage = Math.max(1, pageNum);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        Page<FileAdminVO> page = new Page<>(safePage, safeSize);
        return fileMapper.selectAdminPage(page, normalized, companyId);
    }

    public FileAdminDetailVO detail(Long fileId)
    {
        Long companyId = properties.getCompanyId();
        if (fileId == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND);
        }
        SysFile file = fileMapper.selectByIdAndCompany(fileId, companyId);
        if (file == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND);
        }
        SysFileBlob blob = blobMapper.selectByIdAndCompany(file.getBlobId(), companyId);
        FileAdminDetailVO vo = new FileAdminDetailVO();
        vo.setFileId(file.getId());
        vo.setOriginalName(file.getOriginalName());
        vo.setFileExt(file.getFileExt());
        vo.setContentType(file.getContentType());
        vo.setFileSize(blob == null ? null : blob.getFileSize());
        vo.setFileCategory(file.getFileCategory());
        vo.setFileStatus(file.getFileStatus());
        vo.setUploadUserId(file.getUploadUserId());
        if (file.getUploadUserId() != null)
        {
            FileUploadUserVO uploadUser = fileMapper.selectUploadUserById(file.getUploadUserId());
            if (uploadUser != null)
            {
                vo.setUploadUserName(uploadUser.getCnName());
                vo.setUploadUserJobCode(uploadUser.getJobCode());
            }
        }
        vo.setUploadTime(file.getUploadTime());
        vo.setTempExpireTime(file.getTempExpireTime());
        vo.setStorageType(blob == null ? null : blob.getStorageType());
        vo.setBlobStatus(blob == null ? null : blob.getBlobStatus());
        vo.setReferenceCount(relationMapper.countActiveByFileId(companyId, fileId));
        vo.setFileHash(blob == null ? null : blob.getFileHash());
        vo.setBlobId(file.getBlobId());
        vo.setCompanyId(file.getCompanyId());
        vo.setImageWidth(file.getImageWidth());
        vo.setImageHeight(file.getImageHeight());
        vo.setDirectoryId(file.getDirectoryId());
        SysFileDirectory directory = file.getDirectoryId() == null ? null
                : directoryMapper.selectAnyByIdAndCompany(file.getDirectoryId(), companyId);
        vo.setDirectoryName(directory == null ? null : directory.getDirectoryName());
        vo.setCreateTime(file.getCreateTime());
        vo.setUpdateTime(file.getUpdateTime());
        vo.setRelations(relationMapper.selectRecordsByFileId(companyId, fileId));
        List<SysFileOperationLog> logs = logMapper.selectList(new LambdaQueryWrapper<SysFileOperationLog>()
                .eq(SysFileOperationLog::getCompanyId, companyId)
                .eq(SysFileOperationLog::getFileId, fileId)
                .orderByDesc(SysFileOperationLog::getCreateTime)
                .orderByDesc(SysFileOperationLog::getId)
                .last("LIMIT " + DETAIL_LOG_LIMIT));
        List<FileOperationLogVO> logVos = new ArrayList<>();
        if (logs != null)
        {
            for (SysFileOperationLog entry : logs)
            {
                logVos.add(toLogVO(entry));
            }
        }
        vo.setLogs(logVos);
        return vo;
    }

    public List<FileUploadUserVO> searchUploadUsers(String keyword)
    {
        String normalized = FileIdUtils.trimToNull(keyword);
        return fileMapper.selectUploadUserOptions(normalized, UPLOAD_USER_OPTION_LIMIT);
    }

    public FileAdminStatsVO stats()
    {
        Long companyId = properties.getCompanyId();
        int retentionDays = properties.getLifecycle().getOrphanRetentionDays();
        Date cutoff = FileDateUtils.plusDays(new Date(), -Math.max(0, retentionDays));
        FileAdminStatsVO stats = fileMapper.selectStats(companyId, cutoff);
        if (stats == null)
        {
            stats = new FileAdminStatsVO();
        }
        return stats;
    }

    public IPage<FileOperationLogVO> logs(Long fileId, String operationType, String operatorId, String beginTime,
            String endTime, int pageNum, int pageSize)
    {
        Long companyId = properties.getCompanyId();
        LambdaQueryWrapper<SysFileOperationLog> wrapper = new LambdaQueryWrapper<SysFileOperationLog>()
                .eq(SysFileOperationLog::getCompanyId, companyId);
        if (fileId != null)
        {
            wrapper.eq(SysFileOperationLog::getFileId, fileId);
        }
        String type = FileIdUtils.trimToNull(operationType);
        if (type != null)
        {
            wrapper.eq(SysFileOperationLog::getOperationType, type);
        }
        String operatorRaw = FileIdUtils.trimToNull(operatorId);
        if (operatorRaw != null)
        {
            Long parsedOperator = FileIdUtils.parseLong(operatorRaw);
            if (parsedOperator == null)
            {
                throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "操作人ID非法");
            }
            wrapper.eq(SysFileOperationLog::getOperatorId, parsedOperator);
        }
        Date begin = parseTime(beginTime, "开始时间格式不正确");
        if (begin != null)
        {
            wrapper.ge(SysFileOperationLog::getCreateTime, begin);
        }
        Date end = parseTime(endTime, "结束时间格式不正确");
        if (end != null)
        {
            wrapper.le(SysFileOperationLog::getCreateTime, end);
        }
        wrapper.orderByDesc(SysFileOperationLog::getCreateTime).orderByDesc(SysFileOperationLog::getId);
        int safePage = Math.max(1, pageNum);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        Page<SysFileOperationLog> page = logMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        Page<FileOperationLogVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<FileOperationLogVO> records = new ArrayList<>();
        if (page.getRecords() != null)
        {
            for (SysFileOperationLog entry : page.getRecords())
            {
                records.add(toLogVO(entry));
            }
        }
        result.setRecords(records);
        return result;
    }

    public void quarantine(Long fileId)
    {
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        try
        {
            if (fileId == null)
            {
                throw new FileException(FileErrorCode.FILE_NOT_FOUND);
            }
            SysFile file = fileMapper.selectByIdAndCompany(fileId, companyId);
            if (file == null)
            {
                throw new FileException(FileErrorCode.FILE_NOT_FOUND);
            }
            lifecycleTxService.quarantine(fileId, companyId);
            auditService.success(OperationType.QUARANTINE, companyId, fileId, file.getBlobId(), null,
                    operator.getUserId());
        }
        catch (FileException e)
        {
            auditService.failure(OperationType.QUARANTINE, companyId, fileId, null, null, operator.getUserId(),
                    e.getMessage());
            throw e;
        }
        catch (RuntimeException e)
        {
            log.error("隔离文件失败 fileId={}", fileId, e);
            auditService.failure(OperationType.QUARANTINE, companyId, fileId, null, null, operator.getUserId(), "隔离文件失败");
            throw e;
        }
    }

    public void restore(Long fileId)
    {
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        try
        {
            if (fileId == null)
            {
                throw new FileException(FileErrorCode.FILE_NOT_FOUND);
            }
            lifecycleTxService.restore(fileId, companyId);
            SysFile file = fileMapper.selectByIdAndCompany(fileId, companyId);
            auditService.success(OperationType.QUARANTINE, companyId, fileId, file == null ? null : file.getBlobId(),
                    null, operator.getUserId());
        }
        catch (FileException e)
        {
            auditService.failure(OperationType.QUARANTINE, companyId, fileId, null, null, operator.getUserId(),
                    "恢复失败：" + e.getMessage());
            throw e;
        }
        catch (RuntimeException e)
        {
            log.error("恢复文件失败 fileId={}", fileId, e);
            auditService.failure(OperationType.QUARANTINE, companyId, fileId, null, null, operator.getUserId(), "恢复文件失败");
            throw e;
        }
    }

    public void logicalDelete(Long fileId)
    {
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        try
        {
            if (fileId == null)
            {
                throw new FileException(FileErrorCode.FILE_NOT_FOUND);
            }
            SysFile file = fileMapper.selectByIdAndCompany(fileId, companyId);
            lifecycleTxService.logicalDelete(fileId, companyId);
            auditService.success(OperationType.DELETE, companyId, fileId, file == null ? null : file.getBlobId(), null,
                    operator.getUserId());
        }
        catch (FileException e)
        {
            auditService.failure(OperationType.DELETE, companyId, fileId, null, null, operator.getUserId(),
                    e.getMessage());
            throw e;
        }
        catch (RuntimeException e)
        {
            log.error("文件逻辑删除失败 fileId={}", fileId, e);
            auditService.failure(OperationType.DELETE, companyId, fileId, null, null, operator.getUserId(), "文件删除失败");
            throw e;
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void moveFile(Long fileId, FileMoveRequest request)
    {
        Long companyId = properties.getCompanyId();
        if (fileId == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND);
        }
        if (request == null || request.getDirectoryId() == null)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "目标目录不能为空");
        }
        SysFile file = fileMapper.selectForUpdate(fileId, companyId);
        if (file == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND);
        }
        if (FileStatus.DELETED.name().equals(file.getFileStatus())
                || FileStatus.DELETING.name().equals(file.getFileStatus()))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "当前文件状态不允许移动目录");
        }
        SysFileDirectory target = directoryService.requireUploadableDirectory(companyId, request.getDirectoryId());
        if (target.getId().equals(file.getDirectoryId()))
        {
            return;
        }
        int updated = fileMapper.updateDirectory(fileId, companyId, target.getId(), new Date());
        if (updated != 1)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND);
        }
    }

    public Map<String, Integer> triggerCleanup()
    {
        Map<String, Integer> result = new LinkedHashMap<>();
        result.put("temporaryDeleted", cleanupService.cleanupExpiredTemporaryFiles());
        result.put("orphanDeleted", cleanupService.cleanupOrphanFiles());
        result.put("deletingRetried", cleanupService.retryDeletingFiles());
        result.put("blobsCleaned", cleanupService.cleanupUnreferencedBlobs());
        result.put("sessionsExpired", cleanupService.cleanupExpiredUploadSessions());
        result.put("previewCacheCleaned", cleanupService.cleanupPreviewCache());
        return result;
    }

    private FileAdminQuery normalizeQuery(FileAdminQuery query)
    {
        FileAdminQuery q = query == null ? new FileAdminQuery() : query;
        q.setOriginalName(FileIdUtils.trimToNull(q.getOriginalName()));
        q.setFileCategory(FileIdUtils.trimToNull(q.getFileCategory()));
        q.setFileStatus(FileIdUtils.trimToNull(q.getFileStatus()));
        String uploadUserId = FileIdUtils.trimToNull(q.getUploadUserId());
        if (uploadUserId != null && FileIdUtils.parseLong(uploadUserId) == null)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "上传人ID非法");
        }
        q.setUploadUserId(uploadUserId);
        q.setBusinessType(FileIdUtils.trimToNull(q.getBusinessType()));
        q.setScope(FileIdUtils.trimToNull(q.getScope()));
        String directoryIdRaw = FileIdUtils.trimToNull(q.getDirectoryId());
        Long directoryId = null;
        if (directoryIdRaw != null)
        {
            directoryId = FileIdUtils.parseLong(directoryIdRaw);
            if (directoryId == null)
            {
                throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "目录ID非法");
            }
        }
        q.setDirectoryId(directoryId == null ? null : String.valueOf(directoryId));
        q.setIncludeSubdirectories(directoryId != null && Boolean.TRUE.equals(q.getIncludeSubdirectories()));
        Date begin = parseTime(q.getBeginTime(), "开始时间格式不正确");
        Date end = parseTime(q.getEndTime(), "结束时间格式不正确");
        q.setBeginTime(begin == null ? null : FileDateUtils.format(begin));
        q.setEndTime(end == null ? null : FileDateUtils.format(end));
        return q;
    }

    private Date parseTime(String raw, String errorMessage)
    {
        String value = FileIdUtils.trimToNull(raw);
        if (value == null)
        {
            return null;
        }
        Date parsed = FileDateUtils.parse(value);
        if (parsed == null)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, errorMessage);
        }
        return parsed;
    }

    private FileOperationLogVO toLogVO(SysFileOperationLog entry)
    {
        FileOperationLogVO vo = new FileOperationLogVO();
        vo.setId(entry.getId());
        vo.setFileId(entry.getFileId());
        vo.setBlobId(entry.getBlobId());
        vo.setRelationId(entry.getRelationId());
        vo.setOperationType(entry.getOperationType());
        vo.setOperationResult(entry.getOperationResult());
        vo.setOperatorId(entry.getOperatorId());
        vo.setRequestId(entry.getRequestId());
        vo.setSourceIp(entry.getSourceIp());
        vo.setUserAgent(entry.getUserAgent());
        vo.setFailureReason(entry.getFailureReason());
        vo.setCreateTime(entry.getCreateTime());
        return vo;
    }
}
