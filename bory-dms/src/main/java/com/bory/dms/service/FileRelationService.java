package com.bory.dms.service;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.dto.FileBindCommand;
import com.bory.dms.domain.dto.FileUnbindCommand;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileAttachmentType;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.entity.SysFileBusinessType;
import com.bory.dms.domain.entity.SysFileRelation;
import com.bory.dms.domain.enums.BlobStatus;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.domain.enums.OperationType;
import com.bory.dms.domain.enums.RelationStatus;
import com.bory.dms.domain.vo.FileRelationResult;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.handler.FileBusinessHandler;
import com.bory.dms.handler.FileBusinessHandlerRegistry;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileRelationMapper;
import com.bory.dms.support.FileIdUtils;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;

/**
 * 文件绑定/解绑服务：单数据库事务、业务 Handler 权限校验、行锁防并发重复与附件数量限制。
 */
@Service
public class FileRelationService
{
    private static final Logger log = LoggerFactory.getLogger(FileRelationService.class);

    private static final int MAX_BATCH_SIZE = 100;

    private static final int MAX_ATTACHMENT_NAME_LENGTH = 255;

    private final FileProperties properties;

    private final FileOperatorProvider operatorProvider;

    private final FileBusinessConfigService configService;

    private final FileBusinessHandlerRegistry handlerRegistry;

    private final SysFileMapper fileMapper;

    private final SysFileBlobMapper blobMapper;

    private final SysFileRelationMapper relationMapper;

    private final FileAuditService auditService;

    private final FileVersionService versionService;

    public FileRelationService(FileProperties properties, FileOperatorProvider operatorProvider,
            FileBusinessConfigService configService, FileBusinessHandlerRegistry handlerRegistry,
            SysFileMapper fileMapper, SysFileBlobMapper blobMapper, SysFileRelationMapper relationMapper,
            FileVersionService versionService, FileAuditService auditService)
    {
        this.properties = properties;
        this.operatorProvider = operatorProvider;
        this.configService = configService;
        this.handlerRegistry = handlerRegistry;
        this.fileMapper = fileMapper;
        this.blobMapper = blobMapper;
        this.relationMapper = relationMapper;
        this.versionService = versionService;
        this.auditService = auditService;
    }

    /**
     * 绑定（批量绑定复用同一入口）：整体成功或整体回滚；重复绑定同一文件幂等返回现有 relationId。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<FileRelationResult> bind(FileBindCommand command)
    {
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        try
        {
            if (command == null)
            {
                throw new FileException(FileErrorCode.BIND_FAILED, "绑定参数不能为空");
            }
            String businessType = FileIdUtils.trimToNull(command.getBusinessType());
            if (businessType == null)
            {
                throw new FileException(FileErrorCode.BUSINESS_TYPE_NOT_SUPPORTED, "业务类型不能为空");
            }
            SysFileBusinessType businessConfig = configService.requireEnabledBusinessType(businessType);
            String attachmentType = FileIdUtils.trimToNull(command.getAttachmentType());
            if (attachmentType == null)
            {
                throw new FileException(FileErrorCode.ATTACHMENT_TYPE_NOT_SUPPORTED, "附件用途不能为空");
            }
            SysFileAttachmentType attachmentConfig = configService.requireEnabledAttachmentType(businessType,
                    attachmentType);
            Long businessId = FileIdUtils.parseLong(command.getBusinessId());
            if (businessId == null)
            {
                throw new FileException(FileErrorCode.BUSINESS_NOT_FOUND, "业务ID非法");
            }
            List<Long> fileIds = parseFileIds(command.getFileIds());
            FileBusinessHandler handler = handlerRegistry.getHandler(businessType);
            if (!handler.exists(companyId, businessId) || !handler.belongsToCompany(companyId, businessId))
            {
                throw new FileException(FileErrorCode.BUSINESS_NOT_FOUND);
            }
            if (!handler.canManageAttachment(operator.getUserId(), companyId, businessId))
            {
                throw new FileException(FileErrorCode.ACCESS_DENIED, "无该业务记录的附件管理权限");
            }

            List<SysFileRelation> activeRelations = relationMapper.selectActiveByBusinessForUpdate(companyId,
                    businessType, businessId);
            int maxAttachmentCount = attachmentConfig.getMaxCount() == null ? 0 : attachmentConfig.getMaxCount();
            int maxBusinessCount = businessConfig.getMaxFileCount() == null ? 0 : businessConfig.getMaxFileCount();
            int attachCount = 0;
            int maxSortOrder = 0;
            for (SysFileRelation relation : activeRelations)
            {
                if (attachmentType.equals(relation.getAttachmentType()))
                {
                    attachCount++;
                }
                if (relation.getSortOrder() != null && relation.getSortOrder() > maxSortOrder)
                {
                    maxSortOrder = relation.getSortOrder();
                }
            }
            int totalCount = activeRelations.size();

            String defaultName = FileIdUtils.trimToNull(command.getAttachmentName());
            if (defaultName == null)
            {
                defaultName = attachmentConfig.getAttachmentName();
            }
            defaultName = FileIdUtils.truncate(defaultName, MAX_ATTACHMENT_NAME_LENGTH);
            boolean wantPrimary = Boolean.TRUE.equals(command.getIsPrimary());
            boolean primaryAssigned = false;
            List<FileRelationResult> results = new ArrayList<>();
            Date now = new Date();
            for (Long fileId : fileIds)
            {
                SysFileRelation existing = findActiveBinding(activeRelations, fileId, attachmentType);
                if (existing != null)
                {
                    results.add(new FileRelationResult(String.valueOf(existing.getId()), String.valueOf(fileId), true));
                    continue;
                }
                if (maxAttachmentCount > 0 && attachCount >= maxAttachmentCount)
                {
                    throw new FileException(FileErrorCode.ATTACHMENT_LIMIT_EXCEEDED,
                            "附件用途 " + attachmentType + " 最多允许 " + maxAttachmentCount + " 个附件");
                }
                if (maxBusinessCount > 0 && totalCount >= maxBusinessCount)
                {
                    throw new FileException(FileErrorCode.ATTACHMENT_LIMIT_EXCEEDED,
                            "业务附件最多允许 " + maxBusinessCount + " 个");
                }
                SysFile file = fileMapper.selectForUpdate(fileId, companyId);
                if (file == null)
                {
                    throw new FileException(FileErrorCode.FILE_NOT_FOUND, "文件不存在：" + fileId);
                }
                checkBindableFile(file, companyId);
                boolean temporary = FileStatus.TEMPORARY.name().equals(file.getFileStatus());
                int primary = wantPrimary && !primaryAssigned ? 1 : 0;
                if (primary == 1)
                {
                    relationMapper.clearPrimary(companyId, businessType, businessId, attachmentType, 0L);
                    primaryAssigned = true;
                }
                Integer sortOrder = command.getSortOrder() != null ? command.getSortOrder() : ++maxSortOrder;
                SysFileRelation relation = new SysFileRelation();
                relation.setCompanyId(companyId);
                relation.setFileId(fileId);
                relation.setBusinessType(businessType);
                relation.setBusinessId(businessId);
                relation.setAttachmentType(attachmentType);
                relation.setAttachmentName(defaultName);
                relation.setSortOrder(sortOrder);
                relation.setIsPrimary(primary);
                relation.setRelationStatus(RelationStatus.ACTIVE.name());
                relation.setCreateBy(operator.getUserId());
                relation.setCreateTime(now);
                relationMapper.insert(relation);

                if (temporary)
                {
                    int updated = fileMapper.updateStatus(fileId, companyId, FileStatus.TEMPORARY.name(),
                            FileStatus.ACTIVE.name());
                    if (updated != 1)
                    {
                        throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "文件状态已变更，绑定失败：" + fileId);
                    }
                }
                versionService.ensureBaseline(fileId, companyId, operator.getUserId());
                auditService.success(OperationType.BIND, companyId, fileId, file.getBlobId(), relation.getId(),
                        operator.getUserId());
                activeRelations.add(relation);
                attachCount++;
                totalCount++;
                results.add(new FileRelationResult(String.valueOf(relation.getId()), String.valueOf(fileId), false));
            }
            return results;
        }
        catch (FileException e)
        {
            auditService.failure(OperationType.BIND, companyId, null, null, null, operator.getUserId(), e.getMessage());
            throw e;
        }
        catch (RuntimeException e)
        {
            log.error("文件绑定失败", e);
            auditService.failure(OperationType.BIND, companyId, null, null, null, operator.getUserId(), "文件绑定失败");
            throw new FileException(FileErrorCode.BIND_FAILED, "文件绑定失败", e);
        }
    }

    /**
     * 解绑：只标记关系为 REMOVED，不删除文件与物理对象；已解绑关系幂等跳过。
     */
    @Transactional(rollbackFor = Exception.class)
    public void unbind(FileUnbindCommand command)
    {
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        try
        {
            if (command == null || command.getRelationIds() == null || command.getRelationIds().isEmpty())
            {
                throw new FileException(FileErrorCode.UNBIND_FAILED, "解绑关系ID列表不能为空");
            }
            if (command.getRelationIds().size() > MAX_BATCH_SIZE)
            {
                throw new FileException(FileErrorCode.UNBIND_FAILED, "单次最多解绑 " + MAX_BATCH_SIZE + " 个关系");
            }
            List<Long> relationIds = FileIdUtils.parseLongList(command.getRelationIds());
            if (relationIds == null)
            {
                throw new FileException(FileErrorCode.UNBIND_FAILED, "解绑关系ID非法");
            }
            Date now = new Date();
            for (Long relationId : relationIds)
            {
                SysFileRelation relation = relationMapper.selectForUpdate(relationId, companyId);
                if (relation == null)
                {
                    throw new FileException(FileErrorCode.UNBIND_FAILED, "绑定关系不存在：" + relationId);
                }
                if (RelationStatus.REMOVED.name().equals(relation.getRelationStatus()))
                {
                    continue;
                }
                checkUnbindPermission(operator, companyId, relation);
                int updated = relationMapper.markRemoved(relationId, companyId, operator.getUserId(), now);
                if (updated != 1)
                {
                    throw new FileException(FileErrorCode.UNBIND_FAILED, "绑定关系状态已变更，请重试：" + relationId);
                }
                auditService.success(OperationType.UNBIND, companyId, relation.getFileId(), null, relationId,
                        operator.getUserId());
            }
        }
        catch (FileException e)
        {
            auditService.failure(OperationType.UNBIND, companyId, null, null, null, operator.getUserId(), e.getMessage());
            throw e;
        }
        catch (RuntimeException e)
        {
            log.error("文件解绑失败", e);
            auditService.failure(OperationType.UNBIND, companyId, null, null, null, operator.getUserId(), "文件解绑失败");
            throw new FileException(FileErrorCode.UNBIND_FAILED, "文件解绑失败", e);
        }
    }

    private void checkBindableFile(SysFile file, Long companyId)
    {
        String status = file.getFileStatus();
        if (FileStatus.DELETING.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_DELETING);
        }
        if (FileStatus.QUARANTINED.name().equals(status))
        {
            throw new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "文件已被隔离，禁止绑定");
        }
        if (FileStatus.TEMPORARY.name().equals(status))
        {
            if (file.getTempExpireTime() != null && file.getTempExpireTime().getTime() <= System.currentTimeMillis())
            {
                throw new FileException(FileErrorCode.FILE_EXPIRED, "文件已过期，请重新上传");
            }
        }
        else if (!FileStatus.ACTIVE.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "文件当前状态不允许绑定：" + status);
        }
        SysFileBlob blob = blobMapper.selectByIdAndCompany(file.getBlobId(), companyId);
        if (blob == null)
        {
            throw new FileException(FileErrorCode.STORAGE_OBJECT_NOT_FOUND);
        }
        String blobStatus = blob.getBlobStatus();
        if (BlobStatus.ACTIVE.name().equals(blobStatus))
        {
            return;
        }
        if (BlobStatus.QUARANTINED.name().equals(blobStatus))
        {
            throw new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "文件已被隔离，禁止绑定");
        }
        if (BlobStatus.DELETING.name().equals(blobStatus))
        {
            throw new FileException(FileErrorCode.FILE_DELETING);
        }
        throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "文件物理对象状态不允许绑定：" + blobStatus);
    }

    private void checkUnbindPermission(FileOperator operator, Long companyId, SysFileRelation relation)
    {
        FileBusinessHandler handler = handlerRegistry.getHandler(relation.getBusinessType());
        Long businessId = relation.getBusinessId();
        boolean businessAlive = handler.exists(companyId, businessId) && handler.belongsToCompany(companyId, businessId);
        if (!businessAlive)
        {
            if (!operator.isAdmin())
            {
                throw new FileException(FileErrorCode.BUSINESS_NOT_FOUND);
            }
            return;
        }
        if (!handler.canManageAttachment(operator.getUserId(), companyId, businessId))
        {
            throw new FileException(FileErrorCode.ACCESS_DENIED, "无该业务记录的附件管理权限");
        }
    }

    private List<Long> parseFileIds(List<String> rawFileIds)
    {
        if (rawFileIds == null || rawFileIds.isEmpty())
        {
            throw new FileException(FileErrorCode.BIND_FAILED, "文件ID列表不能为空");
        }
        if (rawFileIds.size() > MAX_BATCH_SIZE)
        {
            throw new FileException(FileErrorCode.BIND_FAILED, "单次最多绑定 " + MAX_BATCH_SIZE + " 个文件");
        }
        List<Long> ids = FileIdUtils.parseLongList(rawFileIds);
        if (ids == null)
        {
            throw new FileException(FileErrorCode.BIND_FAILED, "文件ID非法");
        }
        return ids;
    }

    private SysFileRelation findActiveBinding(List<SysFileRelation> activeRelations, Long fileId,
            String attachmentType)
    {
        for (SysFileRelation relation : activeRelations)
        {
            if (fileId.equals(relation.getFileId()) && attachmentType.equals(relation.getAttachmentType()))
            {
                return relation;
            }
        }
        return null;
    }
}
