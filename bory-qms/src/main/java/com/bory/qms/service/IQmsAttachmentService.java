package com.bory.qms.service;

import java.util.List;

import com.bory.qms.domain.QmAttachment;
import com.bory.qms.domain.dto.QmsDtos.AttachmentAddDTO;

/**
 * QMS 附件关联服务（qm_attachment ↔ 文件中心）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IQmsAttachmentService
{
    List<QmAttachment> listByOwner(String ownerType, Long ownerId);

    Long add(AttachmentAddDTO dto, Long userId);

    void remove(Long id);
}
