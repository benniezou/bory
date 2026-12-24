package com.bory.dms.service;

import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.bory.dms.domain.dto.FileAccessContext;
import com.bory.dms.domain.dto.FileBindCommand;
import com.bory.dms.domain.dto.FileBusinessQuery;
import com.bory.dms.domain.dto.FileUnbindCommand;
import com.bory.dms.domain.dto.FileUploadCommand;
import com.bory.dms.domain.vo.FileAttachmentVO;
import com.bory.dms.domain.vo.FileBatchUploadResult;
import com.bory.dms.domain.vo.FileInfoVO;
import com.bory.dms.domain.vo.FileRelationRecordVO;
import com.bory.dms.domain.vo.FileRelationResult;
import com.bory.dms.domain.vo.FileUploadResult;
import com.bory.dms.domain.vo.FileVersionVO;

/**
 * 统一文件服务门面实现：委托上传、绑定、查询与访问控制子服务。
 */
@Service
public class DmsServiceImpl implements DmsService
{
    private final FileUploadService uploadService;

    private final FileRelationService relationService;

    private final FileQueryService queryService;

    private final FileAccessService accessService;

    private final FileVersionService versionService;

    public DmsServiceImpl(FileUploadService uploadService, FileRelationService relationService,
            FileQueryService queryService, FileAccessService accessService, FileVersionService versionService)
    {
        this.uploadService = uploadService;
        this.relationService = relationService;
        this.queryService = queryService;
        this.accessService = accessService;
        this.versionService = versionService;
    }

    @Override
    public FileUploadResult upload(FileUploadCommand command)
    {
        return uploadService.upload(command);
    }

    @Override
    public FileBatchUploadResult batchUpload(List<MultipartFile> files, String uploadPurpose, String businessType,
            String attachmentType, Long directoryId)
    {
        return uploadService.batchUpload(files, uploadPurpose, businessType, attachmentType, directoryId);
    }

    @Override
    public List<FileRelationResult> bind(FileBindCommand command)
    {
        return relationService.bind(command);
    }

    @Override
    public void unbind(FileUnbindCommand command)
    {
        relationService.unbind(command);
    }

    @Override
    public List<FileVersionVO> replaceVersion(String fileId, String incomingFileId, String changeRemark)
    {
        return versionService.replace(fileId, incomingFileId, changeRemark);
    }

    @Override
    public List<FileVersionVO> listVersions(String fileId)
    {
        return versionService.listVersions(fileId);
    }

    @Override
    public List<FileAttachmentVO> listByBusiness(FileBusinessQuery query)
    {
        return queryService.listByBusiness(query);
    }

    @Override
    public FileInfoVO getFileInfo(Long fileId)
    {
        return queryService.getFileInfo(fileId);
    }

    @Override
    public List<FileInfoVO> getBatchInfo(List<String> fileIds)
    {
        return queryService.getBatchInfo(fileIds);
    }

    @Override
    public boolean canAccess(Long fileId, FileAccessContext context)
    {
        return accessService.canAccess(fileId, context);
    }

    @Override
    public List<FileRelationRecordVO> getRelationsByIds(Collection<Long> relationIds)
    {
        return queryService.getRelationsByIds(relationIds);
    }

    @Override
    public List<FileRelationRecordVO> getRelationsByBusiness(String businessType, Long businessId)
    {
        return queryService.getRelationsByBusiness(businessType, businessId);
    }
}
