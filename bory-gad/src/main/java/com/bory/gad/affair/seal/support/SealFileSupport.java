package com.bory.gad.affair.seal.support;

import com.bory.common.exception.ServiceException;
import com.bory.dms.domain.dto.FileBindCommand;
import com.bory.dms.domain.dto.FileUnbindCommand;
import com.bory.dms.domain.enums.RelationStatus;
import com.bory.dms.domain.vo.FileRelationRecordVO;
import com.bory.dms.domain.vo.FileRelationResult;
import com.bory.dms.exception.FileException;
import com.bory.dms.service.DmsService;
import com.bory.gad.affair.seal.vo.SealFileVO;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 印章域附件关系支撑：委托统一文件管理（DmsService）完成绑定/解绑/视图装配。
 *
 * <p>业务流程通过本类适配统一文件异常为业务异常，不直接操作统一文件表；
 * 单附件替换先解绑同类旧关系再绑定新文件，多附件追加保留重复校验语义。
 */
@Component
public class SealFileSupport {

    private final DmsService dmsService;

    public SealFileSupport(DmsService dmsService) {
        this.dmsService = dmsService;
    }

    public void requireUploadFile(Long fileId) {
        Long validId = ValueFormats.requireId(fileId, "文件ID");
        try {
            dmsService.getFileInfo(validId);
        } catch (FileException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    /** 单附件业务对象替换绑定：解绑同类旧关系后绑定新文件（同文件已有效则直接复用）。 */
    public Long bindSingle(String businessType, Long businessId, String attachmentType,
                           Long fileId, OperatorContext operator) {
        Long validBusinessId = ValueFormats.requireId(businessId, "业务ID");
        Long validFileId = ValueFormats.requireId(fileId, "文件ID");
        try {
            List<FileRelationRecordVO> actives = listActiveRelations(businessType, validBusinessId);
            FileRelationRecordVO keep = null;
            List<String> toUnbind = new ArrayList<>();
            for (FileRelationRecordVO row : actives) {
                if (!attachmentType.equals(row.getAttachmentType())) {
                    continue;
                }
                if (keep == null && validFileId.equals(row.getFileId())) {
                    keep = row;
                } else {
                    toUnbind.add(String.valueOf(row.getRelationId()));
                }
            }
            if (!toUnbind.isEmpty()) {
                unbindRaw(toUnbind, "替换附件");
            }
            if (keep != null) {
                return keep.getRelationId();
            }
            return bindRaw(businessType, validBusinessId, attachmentType, validFileId);
        } catch (FileException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    /** 多附件业务对象追加绑定：同一文件已有效则拒绝，其余走统一绑定。 */
    public Long bindAdditional(String businessType, Long businessId, String attachmentType,
                               Long fileId, OperatorContext operator) {
        Long validBusinessId = ValueFormats.requireId(businessId, "业务ID");
        Long validFileId = ValueFormats.requireId(fileId, "文件ID");
        try {
            for (FileRelationRecordVO row : listActiveRelations(businessType, validBusinessId)) {
                if (attachmentType.equals(row.getAttachmentType())
                        && validFileId.equals(row.getFileId())) {
                    throw new ServiceException("该附件已绑定，请勿重复上传");
                }
            }
            return bindRaw(businessType, validBusinessId, attachmentType, validFileId);
        } catch (FileException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    public void unbindRelation(Long relationId, OperatorContext operator) {
        if (relationId == null) {
            return;
        }
        try {
            unbindRaw(List.of(String.valueOf(relationId)), null);
        } catch (FileException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    public void unbindByAttachmentType(String businessType, Long businessId, String attachmentType,
                                       OperatorContext operator) {
        if (businessId == null) {
            return;
        }
        try {
            List<String> ids = new ArrayList<>();
            for (FileRelationRecordVO row : listActiveRelations(businessType, businessId)) {
                if (attachmentType == null || attachmentType.equals(row.getAttachmentType())) {
                    ids.add(String.valueOf(row.getRelationId()));
                }
            }
            if (!ids.isEmpty()) {
                unbindRaw(ids, null);
            }
        } catch (FileException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    public FileRelationRecordVO findActive(Long relationId) {
        if (relationId == null) {
            return null;
        }
        List<FileRelationRecordVO> rows;
        try {
            rows = dmsService.getRelationsByIds(List.of(relationId));
        } catch (FileException e) {
            throw new ServiceException(e.getMessage());
        }
        if (rows == null) {
            return null;
        }
        for (FileRelationRecordVO row : rows) {
            if (row != null && relationId.equals(row.getRelationId())
                    && RelationStatus.ACTIVE.name().equals(row.getRelationStatus())) {
                return row;
            }
        }
        return null;
    }

    public List<FileRelationRecordVO> listActive(String businessType, Long businessId) {
        try {
            return listActiveRelations(businessType, businessId);
        } catch (FileException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    public Map<Long, SealFileVO> toVOMapByIds(Collection<Long> relationIds) {
        Map<Long, SealFileVO> result = new LinkedHashMap<>();
        if (relationIds == null || relationIds.isEmpty()) {
            return result;
        }
        List<Long> ids = new ArrayList<>();
        for (Long id : relationIds) {
            if (id != null && !ids.contains(id)) {
                ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            return result;
        }
        List<FileRelationRecordVO> relations;
        try {
            relations = dmsService.getRelationsByIds(ids);
        } catch (FileException e) {
            throw new ServiceException(e.getMessage());
        }
        if (relations != null) {
            for (FileRelationRecordVO relation : relations) {
                if (relation == null || relation.getRelationId() == null) {
                    continue;
                }
                result.put(relation.getRelationId(), toVO(relation));
            }
        }
        return result;
    }

    public SealFileVO toVO(FileRelationRecordVO relation) {
        if (relation == null) {
            return null;
        }
        SealFileVO vo = new SealFileVO();
        vo.setRelationId(ValueFormats.id(relation.getRelationId()));
        vo.setFileId(ValueFormats.id(relation.getFileId()));
        vo.setOriginalName(StringUtils.hasText(relation.getOriginalName())
                ? relation.getOriginalName() : relation.getAttachmentName());
        vo.setFileCategory(relation.getFileCategory());
        vo.setFileExtension(relation.getFileExt());
        vo.setMimeType(relation.getContentType());
        vo.setRelationStatus(relation.getRelationStatus());
        return vo;
    }

    private List<FileRelationRecordVO> listActiveRelations(String businessType, Long businessId) {
        List<FileRelationRecordVO> result = new ArrayList<>();
        if (!StringUtils.hasText(businessType) || businessId == null) {
            return result;
        }
        List<FileRelationRecordVO> rows = dmsService.getRelationsByBusiness(businessType, businessId);
        if (rows == null) {
            return result;
        }
        for (FileRelationRecordVO row : rows) {
            if (row != null && RelationStatus.ACTIVE.name().equals(row.getRelationStatus())) {
                result.add(row);
            }
        }
        return result;
    }

    private Long bindRaw(String businessType, Long businessId, String attachmentType, Long fileId) {
        FileBindCommand command = new FileBindCommand();
        command.setBusinessType(businessType);
        command.setBusinessId(String.valueOf(businessId));
        command.setAttachmentType(attachmentType);
        command.setFileIds(List.of(String.valueOf(fileId)));
        List<FileRelationResult> results = dmsService.bind(command);
        if (results == null || results.isEmpty() || results.get(0) == null
                || !StringUtils.hasText(results.get(0).getRelationId())) {
            throw new ServiceException("附件绑定失败");
        }
        try {
            return Long.valueOf(results.get(0).getRelationId().trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("附件绑定失败");
        }
    }

    private void unbindRaw(List<String> relationIds, String reason) {
        FileUnbindCommand command = new FileUnbindCommand();
        command.setRelationIds(relationIds);
        command.setReason(reason);
        dmsService.unbind(command);
    }
}
