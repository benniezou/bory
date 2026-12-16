package com.bory.qms.attachment.service;

import java.util.List;

import com.bory.qms.attachment.domain.Attachment;
import com.bory.qms.attachment.domain.dto.AttachmentAddDTO;

/**
 * QMS 附件关联服务（qm_attachment ↔ 文件中心）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IAttachmentService
{
    List<Attachment> listByOwner(String ownerType, Long ownerId);

    Long add(AttachmentAddDTO dto, Long userId);

    void remove(Long id);
}
