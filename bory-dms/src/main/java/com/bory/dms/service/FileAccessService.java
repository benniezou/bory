package com.bory.dms.service;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import com.bory.dms.domain.dto.FileAccessContext;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileRelation;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.handler.FileBusinessHandler;
import com.bory.dms.handler.FileBusinessHandlerRegistry;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileRelationMapper;

/**
 * 文件访问授权服务：公司隔离 + 临时文件上传人规则 + 业务 Handler 真实数据权限校验。
 */
@Service
public class FileAccessService
{
    private static final Logger log = LoggerFactory.getLogger(FileAccessService.class);

    private final SysFileMapper fileMapper;

    private final SysFileRelationMapper relationMapper;

    private final FileBusinessHandlerRegistry handlerRegistry;

    public FileAccessService(SysFileMapper fileMapper, SysFileRelationMapper relationMapper,
            FileBusinessHandlerRegistry handlerRegistry)
    {
        this.fileMapper = fileMapper;
        this.relationMapper = relationMapper;
        this.handlerRegistry = handlerRegistry;
    }

    public boolean canAccess(Long fileId, FileAccessContext context)
    {
        if (fileId == null || context == null || context.getUserId() == null || context.getCompanyId() == null)
        {
            return false;
        }
        SysFile file = fileMapper.selectByIdAndCompany(fileId, context.getCompanyId());
        if (file == null)
        {
            return false;
        }
        return canAccess(file, context.getUserId(), context.getCompanyId(), context.isAdmin());
    }

    public boolean canAccess(SysFile file, Long userId, Long companyId, boolean admin)
    {
        if (file == null || userId == null || companyId == null)
        {
            return false;
        }
        if (!companyId.equals(file.getCompanyId()))
        {
            return false;
        }
        String status = file.getFileStatus();
        boolean uploader = userId.equals(file.getUploadUserId());
        if (FileStatus.TEMPORARY.name().equals(status))
        {
            return admin || uploader;
        }
        if (!FileStatus.ACTIVE.name().equals(status))
        {
            return false;
        }
        if (admin)
        {
            return true;
        }
        List<SysFileRelation> relations = relationMapper.selectActiveByFileId(companyId, file.getId());
        if (relations == null || relations.isEmpty())
        {
            return uploader;
        }
        for (SysFileRelation relation : relations)
        {
            FileBusinessHandler handler = handlerRegistry.getHandlers().get(relation.getBusinessType());
            if (handler == null)
            {
                continue;
            }
            try
            {
                if (handler.canViewAttachment(userId, companyId, relation.getBusinessId()))
                {
                    return true;
                }
            }
            catch (Exception e)
            {
                log.warn("业务附件查看权限校验异常 businessType={}, businessId={}: {}", relation.getBusinessType(),
                        relation.getBusinessId(), e.getMessage());
            }
        }
        return false;
    }
}
