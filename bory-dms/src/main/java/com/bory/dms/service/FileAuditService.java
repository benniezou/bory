package com.bory.dms.service;

import java.util.Date;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import com.bory.dms.domain.entity.SysFileOperationLog;
import com.bory.dms.domain.enums.OperationResult;
import com.bory.dms.domain.enums.OperationType;
import com.bory.dms.mapper.SysFileOperationLogMapper;
import com.bory.dms.support.FileRequestMeta;
import com.bory.dms.support.FileRequestMetaResolver;

/**
 * 文件操作审计：成功日志随当前事务提交（业务回滚时一并回滚），失败日志使用独立事务保证留存。
 */
@Service
public class FileAuditService
{
    private static final Logger log = LoggerFactory.getLogger(FileAuditService.class);

    private final SysFileOperationLogMapper logMapper;

    private final TransactionTemplate requiresNewTemplate;

    private final FileRequestMetaResolver metaResolver;

    public FileAuditService(SysFileOperationLogMapper logMapper, PlatformTransactionManager transactionManager,
            FileRequestMetaResolver metaResolver)
    {
        this.logMapper = logMapper;
        this.metaResolver = metaResolver;
        this.requiresNewTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void success(OperationType type, Long companyId, Long fileId, Long blobId, Long relationId, Long operatorId)
    {
        insert(type, OperationResult.SUCCESS, companyId, fileId, blobId, relationId, operatorId, resolveMeta(), null);
    }

    public void failure(OperationType type, Long companyId, Long fileId, Long blobId, Long relationId, Long operatorId,
            String reason)
    {
        FileRequestMeta meta = resolveMeta();
        String safeReason = truncate(reason, 1000);
        try
        {
            requiresNewTemplate.executeWithoutResult(
                    status -> insert(type, OperationResult.FAILURE, companyId, fileId, blobId, relationId, operatorId, meta,
                            safeReason));
        }
        catch (Exception e)
        {
            log.warn("写入文件失败审计日志异常：type={}, reason={}", type, e.getMessage());
        }
    }

    private FileRequestMeta resolveMeta()
    {
        try
        {
            FileRequestMeta meta = metaResolver.resolve();
            return meta == null ? FileRequestMeta.none() : meta;
        }
        catch (Exception e)
        {
            return FileRequestMeta.none();
        }
    }

    private void insert(OperationType type, OperationResult result, Long companyId, Long fileId, Long blobId,
            Long relationId, Long operatorId, FileRequestMeta meta, String failureReason)
    {
        try
        {
            SysFileOperationLog entry = new SysFileOperationLog();
            entry.setCompanyId(companyId);
            entry.setFileId(fileId);
            entry.setBlobId(blobId);
            entry.setRelationId(relationId);
            entry.setOperationType(type.name());
            entry.setOperationResult(result.name());
            entry.setOperatorId(operatorId);
            entry.setRequestId(meta.getRequestId());
            entry.setSourceIp(meta.getSourceIp());
            entry.setUserAgent(meta.getUserAgent());
            entry.setFailureReason(failureReason);
            entry.setCreateTime(new Date());
            logMapper.insert(entry);
        }
        catch (Exception e)
        {
            log.warn("写入文件审计日志失败：type={}, reason={}", type, e.getMessage());
        }
    }

    private static String truncate(String value, int max)
    {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
