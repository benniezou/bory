package com.bory.dms.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.dms.domain.entity.SysFileAttachmentType;
import com.bory.dms.domain.entity.SysFileBusinessType;
import com.bory.dms.domain.vo.FileAttachmentTypeVO;
import com.bory.dms.domain.vo.FileBusinessTypeVO;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileAttachmentTypeMapper;
import com.bory.dms.mapper.SysFileBusinessTypeMapper;

/**
 * 文件业务类型与附件用途配置服务（sys_file_business_type / sys_file_attachment_type）。
 */
@Service
public class FileBusinessConfigService
{
    private static final String STATUS_ENABLED = "ENABLED";

    private final SysFileBusinessTypeMapper businessTypeMapper;

    private final SysFileAttachmentTypeMapper attachmentTypeMapper;

    public FileBusinessConfigService(SysFileBusinessTypeMapper businessTypeMapper,
            SysFileAttachmentTypeMapper attachmentTypeMapper)
    {
        this.businessTypeMapper = businessTypeMapper;
        this.attachmentTypeMapper = attachmentTypeMapper;
    }

    public SysFileBusinessType requireEnabledBusinessType(String businessType)
    {
        if (businessType == null || businessType.trim().isEmpty())
        {
            throw new FileException(FileErrorCode.BUSINESS_TYPE_NOT_SUPPORTED, "业务类型不能为空");
        }
        String type = businessType.trim();
        SysFileBusinessType entity = businessTypeMapper.selectOne(new LambdaQueryWrapper<SysFileBusinessType>()
                .eq(SysFileBusinessType::getBusinessType, type).last("LIMIT 1"));
        if (entity == null || !STATUS_ENABLED.equals(entity.getStatus()))
        {
            throw new FileException(FileErrorCode.BUSINESS_TYPE_NOT_SUPPORTED, "业务类型未注册或未启用：" + type);
        }
        return entity;
    }

    public SysFileAttachmentType requireEnabledAttachmentType(String businessType, String attachmentType)
    {
        if (businessType == null || businessType.trim().isEmpty())
        {
            throw new FileException(FileErrorCode.BUSINESS_TYPE_NOT_SUPPORTED, "业务类型不能为空");
        }
        if (attachmentType == null || attachmentType.trim().isEmpty())
        {
            throw new FileException(FileErrorCode.ATTACHMENT_TYPE_NOT_SUPPORTED, "附件用途不能为空");
        }
        String bizType = businessType.trim();
        String attachType = attachmentType.trim();
        SysFileAttachmentType entity = attachmentTypeMapper.selectOne(new LambdaQueryWrapper<SysFileAttachmentType>()
                .eq(SysFileAttachmentType::getBusinessType, bizType)
                .eq(SysFileAttachmentType::getAttachmentType, attachType).last("LIMIT 1"));
        if (entity == null || !STATUS_ENABLED.equals(entity.getStatus()))
        {
            throw new FileException(FileErrorCode.ATTACHMENT_TYPE_NOT_SUPPORTED,
                    "附件用途未注册或未启用：" + bizType + "/" + attachType);
        }
        return entity;
    }

    public Set<String> allowedCategories(SysFileBusinessType businessType)
    {
        Set<String> result = new LinkedHashSet<>();
        if (businessType == null || businessType.getAllowFileCategory() == null)
        {
            return result;
        }
        Arrays.stream(businessType.getAllowFileCategory().split(",")).map(String::trim)
                .filter(item -> !item.isEmpty()).forEach(result::add);
        return result;
    }

    public List<FileBusinessTypeVO> listBusinessTypes()
    {
        List<SysFileBusinessType> entities = businessTypeMapper.selectList(new LambdaQueryWrapper<SysFileBusinessType>()
                .eq(SysFileBusinessType::getStatus, STATUS_ENABLED).orderByAsc(SysFileBusinessType::getId));
        List<FileBusinessTypeVO> result = new ArrayList<>();
        for (SysFileBusinessType entity : entities)
        {
            FileBusinessTypeVO vo = new FileBusinessTypeVO();
            vo.setBusinessType(entity.getBusinessType());
            vo.setBusinessName(entity.getBusinessName());
            vo.setModuleCode(entity.getModuleCode());
            vo.setStatus(entity.getStatus());
            vo.setMaxFileCount(entity.getMaxFileCount());
            vo.setMaxFileSize(entity.getMaxFileSize());
            vo.setAllowFileCategories(new ArrayList<>(allowedCategories(entity)));
            result.add(vo);
        }
        return result;
    }

    public List<FileAttachmentTypeVO> listAttachmentTypes(String businessType)
    {
        LambdaQueryWrapper<SysFileAttachmentType> wrapper = new LambdaQueryWrapper<SysFileAttachmentType>()
                .eq(SysFileAttachmentType::getStatus, STATUS_ENABLED)
                .orderByAsc(SysFileAttachmentType::getBusinessType)
                .orderByAsc(SysFileAttachmentType::getSortOrder)
                .orderByAsc(SysFileAttachmentType::getId);
        if (businessType != null && !businessType.trim().isEmpty())
        {
            wrapper.eq(SysFileAttachmentType::getBusinessType, businessType.trim());
        }
        List<SysFileAttachmentType> entities = attachmentTypeMapper.selectList(wrapper);
        List<FileAttachmentTypeVO> result = new ArrayList<>();
        for (SysFileAttachmentType entity : entities)
        {
            FileAttachmentTypeVO vo = new FileAttachmentTypeVO();
            vo.setBusinessType(entity.getBusinessType());
            vo.setAttachmentType(entity.getAttachmentType());
            vo.setAttachmentName(entity.getAttachmentName());
            vo.setStatus(entity.getStatus());
            vo.setMaxCount(entity.getMaxCount());
            vo.setSortOrder(entity.getSortOrder());
            result.add(vo);
        }
        return result;
    }
}
