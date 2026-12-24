package com.bory.qms.attachment.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.attachment.domain.Attachment;
import com.bory.qms.attachment.domain.dto.AttachmentAddDTO;
import com.bory.qms.attachment.mapper.AttachmentMapper;
import com.bory.qms.attachment.service.IAttachmentService;

/**
 * QMS 附件关联服务实现
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class QualityAttachmentServiceImpl implements IAttachmentService
{
    @Autowired
    private AttachmentMapper attachmentMapper;

    @Override
    public List<Attachment> listByOwner(String ownerType, Long ownerId)
    {
        return attachmentMapper.selectList(new LambdaQueryWrapper<Attachment>()
                .eq(Attachment::getOwnerType, ownerType)
                .eq(Attachment::getOwnerId, ownerId)
                .orderByDesc(Attachment::getUploadedAt));
    }

    @Override
    public Long add(AttachmentAddDTO dto, Long userId)
    {
        if (dto == null || !StringUtils.hasText(dto.getOwnerType()) || dto.getOwnerId() == null
                || dto.getFileId() == null || !StringUtils.hasText(dto.getFileNameSnapshot()))
        {
            throw new ServiceException("附件登记缺少 ownerType/ownerId/fileId/fileNameSnapshot");
        }
        Attachment attachment = new Attachment();
        attachment.setOwnerType(dto.getOwnerType());
        attachment.setOwnerId(dto.getOwnerId());
        attachment.setFileId(dto.getFileId());
        attachment.setFileNameSnapshot(dto.getFileNameSnapshot());
        attachment.setFileExtension(dto.getFileExtension());
        attachment.setFileSize(dto.getFileSize());
        attachment.setAttachmentCategory(dto.getAttachmentCategory());
        attachment.setUploadedBy(userId == null ? 0L : userId);
        attachmentMapper.insert(attachment);
        return attachment.getId();
    }

    @Override
    public void remove(Long id)
    {
        attachmentMapper.deleteById(id);
    }
}
