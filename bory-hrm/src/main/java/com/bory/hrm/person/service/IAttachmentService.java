package com.bory.hrm.person.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.person.domain.HrEmployeeAttachment;
import com.bory.hrm.person.dto.HrmAttachmentDtos.AttachmentSaveDTO;
import com.bory.hrm.person.dto.HrmAttachmentDtos.AttachmentUpdateDTO;

/**
 * 员工附件元数据服务（spec §4.2 hr_employee_attachment）。
 * <p>
 * V1 仅登记元数据、不深集成文件中心：create 校验员工存在+本公司，
 * file_name/file_path/attachment_type 必填，security_level 默认 PRIVATE，
 * upload_by/upload_time 由服务端盖章；update 仅允许改 file_name/security_level/remark
 * （路径/哈希不可改——防替换攻击面）；remove 物理删除（DDL 无 del_flag）。
 * create/update/remove 均以 Long operatorId 为末参（Ruling U/L）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IAttachmentService
{
    /** 附件分页（本公司 + 可选 employeeId/attachmentType 过滤）。 */
    Page<HrEmployeeAttachment> selectPage(Page<HrEmployeeAttachment> page, HrEmployeeAttachment query);

    /** 附件详情（校验公司归属）。 */
    HrEmployeeAttachment getInfo(Long id);

    /** 新建附件元数据（员工校验 → 服务端盖上传人/时间 → 落库，默认 PRIVATE）。 */
    HrEmployeeAttachment create(AttachmentSaveDTO dto, Long operatorId);

    /** 修改附件元数据（仅 file_name/security_level/remark；条件更新 rows==1）。 */
    HrEmployeeAttachment update(AttachmentUpdateDTO dto, Long operatorId);

    /** 删除附件（物理删除，DDL 无逻辑删除列）。 */
    void remove(Long id, Long operatorId);
}
