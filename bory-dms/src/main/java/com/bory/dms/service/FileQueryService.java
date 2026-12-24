package com.bory.dms.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.dto.FileBusinessQuery;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.entity.SysFileRelation;
import com.bory.dms.domain.vo.FileAttachmentVO;
import com.bory.dms.domain.vo.FileInfoVO;
import com.bory.dms.domain.vo.FileRelationRecordVO;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.handler.FileBusinessHandler;
import com.bory.dms.handler.FileBusinessHandlerRegistry;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileRelationMapper;
import com.bory.dms.security.FileTypeRegistry;
import com.bory.dms.support.FileDateUtils;
import com.bory.dms.support.FileIdUtils;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;

/**
 * 文件查询服务：元数据查询、批量查询（权限/公司过滤）、业务附件列表与绑定关系查询。
 */
@Service
public class FileQueryService
{
    private static final int MAX_BATCH_QUERY = 100;

    private final FileProperties properties;

    private final FileOperatorProvider operatorProvider;

    private final FileBusinessConfigService configService;

    private final FileBusinessHandlerRegistry handlerRegistry;

    private final FileAccessService accessService;

    private final SysFileMapper fileMapper;

    private final SysFileBlobMapper blobMapper;

    private final SysFileRelationMapper relationMapper;

    public FileQueryService(FileProperties properties, FileOperatorProvider operatorProvider,
            FileBusinessConfigService configService, FileBusinessHandlerRegistry handlerRegistry,
            FileAccessService accessService, SysFileMapper fileMapper, SysFileBlobMapper blobMapper,
            SysFileRelationMapper relationMapper)
    {
        this.properties = properties;
        this.operatorProvider = operatorProvider;
        this.configService = configService;
        this.handlerRegistry = handlerRegistry;
        this.accessService = accessService;
        this.fileMapper = fileMapper;
        this.blobMapper = blobMapper;
        this.relationMapper = relationMapper;
    }

    public FileInfoVO getFileInfo(Long fileId)
    {
        FileOperator operator = operatorProvider.current();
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
        if (!operator.isAdmin() && !accessService.canAccess(file, operator.getUserId(), companyId, false))
        {
            throw new FileException(FileErrorCode.ACCESS_DENIED);
        }
        SysFileBlob blob = blobMapper.selectByIdAndCompany(file.getBlobId(), companyId);
        return toInfo(file, blob == null ? null : blob.getFileSize());
    }

    public List<FileInfoVO> getBatchInfo(List<String> rawFileIds)
    {
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        if (rawFileIds == null || rawFileIds.isEmpty())
        {
            return new ArrayList<>();
        }
        if (rawFileIds.size() > MAX_BATCH_QUERY)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "单次最多查询 " + MAX_BATCH_QUERY + " 个文件");
        }
        Set<Long> idSet = new LinkedHashSet<>();
        for (String raw : rawFileIds)
        {
            Long id = FileIdUtils.parseLong(raw);
            if (id != null)
            {
                idSet.add(id);
            }
        }
        List<SysFile> accessible = new ArrayList<>();
        Set<Long> blobIds = new LinkedHashSet<>();
        for (Long id : idSet)
        {
            SysFile file = fileMapper.selectByIdAndCompany(id, companyId);
            if (file == null)
            {
                continue;
            }
            if (!operator.isAdmin() && !accessService.canAccess(file, operator.getUserId(), companyId, false))
            {
                continue;
            }
            accessible.add(file);
            blobIds.add(file.getBlobId());
        }
        Map<Long, Long> blobSizes = new HashMap<>();
        if (blobIds.isEmpty())
        {
            return new ArrayList<>();
        }
        List<SysFileBlob> blobs = blobMapper.selectByIds(blobIds);
        if (blobs != null)
        {
            for (SysFileBlob blob : blobs)
            {
                if (companyId.equals(blob.getCompanyId()))
                {
                    blobSizes.put(blob.getId(), blob.getFileSize());
                }
            }
        }
        List<FileInfoVO> result = new ArrayList<>();
        for (SysFile file : accessible)
        {
            result.add(toInfo(file, blobSizes.get(file.getBlobId())));
        }
        return result;
    }

    public List<FileAttachmentVO> listByBusiness(FileBusinessQuery query)
    {
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        if (query == null)
        {
            throw new FileException(FileErrorCode.BUSINESS_TYPE_NOT_SUPPORTED, "业务类型不能为空");
        }
        String businessType = FileIdUtils.trimToNull(query.getBusinessType());
        if (businessType == null)
        {
            throw new FileException(FileErrorCode.BUSINESS_TYPE_NOT_SUPPORTED, "业务类型不能为空");
        }
        configService.requireEnabledBusinessType(businessType);
        Long businessId = FileIdUtils.parseLong(query.getBusinessId());
        if (businessId == null)
        {
            throw new FileException(FileErrorCode.BUSINESS_NOT_FOUND, "业务ID非法");
        }
        FileBusinessHandler handler = handlerRegistry.getHandler(businessType);
        if (!handler.exists(companyId, businessId) || !handler.belongsToCompany(companyId, businessId))
        {
            throw new FileException(FileErrorCode.BUSINESS_NOT_FOUND);
        }
        if (!operator.isAdmin() && !handler.canViewAttachment(operator.getUserId(), companyId, businessId))
        {
            throw new FileException(FileErrorCode.ACCESS_DENIED, "无该业务记录的附件查看权限");
        }
        String attachmentType = FileIdUtils.trimToNull(query.getAttachmentType());
        List<FileAttachmentVO> rows = relationMapper.selectAttachmentRows(companyId, businessType, businessId,
                attachmentType);
        boolean includePreview = !Boolean.FALSE.equals(query.getIncludePreview());
        boolean officeConvertible = properties.getPreview().isOfficeConvertEnabled()
                && FileIdUtils.trimToNull(properties.getPreview().getOfficeConvertServiceUrl()) != null;
        if (rows != null)
        {
            for (FileAttachmentVO row : rows)
            {
                if (includePreview)
                {
                    String ext = row.getFileExt();
                    if (ext == null || ext.isEmpty())
                    {
                        ext = com.bory.dms.security.FileNameSanitizer
                                .extensionOf(row.getOriginalName());
                    }
                    row.setPreviewAvailable(FileTypeRegistry.isPreviewable(ext, officeConvertible));
                }
                else
                {
                    row.setPreviewAvailable(null);
                }
            }
        }
        return rows == null ? new ArrayList<>() : rows;
    }

    public List<FileRelationRecordVO> getRelationsByIds(Collection<Long> relationIds)
    {
        Long companyId = properties.getCompanyId();
        if (relationIds == null || relationIds.isEmpty())
        {
            return new ArrayList<>();
        }
        List<FileRelationRecordVO> rows = relationMapper.selectRecordsByIds(companyId, relationIds);
        return rows == null ? new ArrayList<>() : rows;
    }

    public List<FileRelationRecordVO> getRelationsByBusiness(String businessType, Long businessId)
    {
        Long companyId = properties.getCompanyId();
        if (FileIdUtils.trimToNull(businessType) == null || businessId == null)
        {
            return new ArrayList<>();
        }
        List<SysFileRelation> relations = relationMapper.selectActiveByBusiness(companyId, businessType.trim(),
                businessId);
        if (relations == null || relations.isEmpty())
        {
            return new ArrayList<>();
        }
        List<Long> ids = new ArrayList<>();
        for (SysFileRelation relation : relations)
        {
            ids.add(relation.getId());
        }
        return getRelationsByIds(ids);
    }

    static FileInfoVO toInfo(SysFile file, Long fileSize)
    {
        FileInfoVO vo = new FileInfoVO();
        vo.setFileId(String.valueOf(file.getId()));
        vo.setOriginalName(file.getOriginalName());
        vo.setFileExt(file.getFileExt());
        vo.setContentType(file.getContentType());
        vo.setFileSize(fileSize);
        vo.setFileCategory(file.getFileCategory());
        vo.setFileStatus(file.getFileStatus());
        vo.setUploadTime(FileDateUtils.format(file.getUploadTime()));
        vo.setImageWidth(file.getImageWidth());
        vo.setImageHeight(file.getImageHeight());
        vo.setDirectoryId(file.getDirectoryId() == null ? null : String.valueOf(file.getDirectoryId()));
        return vo;
    }
}
