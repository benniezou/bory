package com.bory.hrm.person.support;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.bory.common.exception.ServiceException;
import com.bory.dms.domain.dto.FileBindCommand;
import com.bory.dms.domain.dto.FileUnbindCommand;
import com.bory.dms.domain.vo.FileRelationRecordVO;
import com.bory.dms.exception.FileException;
import com.bory.dms.service.FileQueryService;
import com.bory.dms.service.FileRelationService;

/**
 * 员工照片文件绑定支撑：业务类型 HRM_EMPLOYEE / 附件用途 EMPLOYEE_PHOTO。
 * <p>
 * 新增/修改员工时在业务事务内同步照片绑定关系：照片变更先解绑旧关系再绑定新文件，
 * 清空照片仅解绑；照片未变化不动作。绑定失败的 FileException 转为 ServiceException，
 * 由外层事务整体回滚（包含员工行与扩展行）。
 * </p>
 *
 * @author bory
 * @date 2026-12-21
 */
@Component
public class EmployeePhotoSupport
{
    public static final String BUSINESS_TYPE = "HRM_EMPLOYEE";

    public static final String ATTACHMENT_TYPE_PHOTO = "EMPLOYEE_PHOTO";

    private static final String PHOTO_ATTACHMENT_NAME = "员工照片";

    private final FileRelationService relationService;

    private final FileQueryService queryService;

    public EmployeePhotoSupport(FileRelationService relationService, FileQueryService queryService)
    {
        this.relationService = relationService;
        this.queryService = queryService;
    }

    /**
     * 同步员工照片绑定关系。
     *
     * @param employeeId 员工ID（业务记录已存在）
     * @param oldPhotoId 原照片附件ID
     * @param newPhotoId 新照片附件ID（null 表示清空）
     */
    public void syncPhoto(Long employeeId, Long oldPhotoId, Long newPhotoId)
    {
        if (employeeId == null || Objects.equals(oldPhotoId, newPhotoId))
        {
            return;
        }
        try
        {
            if (oldPhotoId != null)
            {
                unbindExistingPhoto(employeeId);
            }
            if (newPhotoId != null)
            {
                bindPhoto(employeeId, newPhotoId);
            }
        }
        catch (FileException e)
        {
            throw new ServiceException("员工照片保存失败：" + e.getMessage());
        }
    }

    /** 员工删除时解绑其全部员工照片关系。 */
    public void unbindAll(Long employeeId)
    {
        if (employeeId == null)
        {
            return;
        }
        try
        {
            unbindExistingPhoto(employeeId);
        }
        catch (FileException e)
        {
            throw new ServiceException("员工照片解绑失败：" + e.getMessage());
        }
    }

    private void unbindExistingPhoto(Long employeeId)
    {
        List<FileRelationRecordVO> relations = queryService.getRelationsByBusiness(BUSINESS_TYPE, employeeId);
        if (relations == null || relations.isEmpty())
        {
            return;
        }
        List<String> relationIds = relations.stream()
                .filter(relation -> ATTACHMENT_TYPE_PHOTO.equals(relation.getAttachmentType()))
                .filter(relation -> relation.getRelationId() != null)
                .map(relation -> String.valueOf(relation.getRelationId()))
                .toList();
        if (relationIds.isEmpty())
        {
            return;
        }
        FileUnbindCommand command = new FileUnbindCommand();
        command.setRelationIds(relationIds);
        command.setReason("员工照片替换或移除");
        relationService.unbind(command);
    }

    private void bindPhoto(Long employeeId, Long photoFileId)
    {
        FileBindCommand command = new FileBindCommand();
        command.setFileIds(List.of(String.valueOf(photoFileId)));
        command.setBusinessType(BUSINESS_TYPE);
        command.setBusinessId(String.valueOf(employeeId));
        command.setAttachmentType(ATTACHMENT_TYPE_PHOTO);
        command.setAttachmentName(PHOTO_ATTACHMENT_NAME);
        command.setSortOrder(1);
        command.setIsPrimary(Boolean.TRUE);
        relationService.bind(command);
    }
}
