package com.bory.hrm.person.service.impl;

import java.util.Date;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.domain.HrEmployeeAttachment;
import com.bory.hrm.person.dto.HrmAttachmentDtos.AttachmentSaveDTO;
import com.bory.hrm.person.dto.HrmAttachmentDtos.AttachmentUpdateDTO;
import com.bory.hrm.person.mapper.HrEmployeeAttachmentMapper;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.service.IAttachmentService;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 员工附件元数据服务实现（spec §4.2，Ruling V：以冻结 DDL 为准）。
 * <p>
 * hr_employee_attachment <b>无审计列、无 del_flag</b>（14 列：file_size BIGINT、
 * upload_by BIGINT、upload_time、remark）：create 校验员工存在+本公司，
 * file_name/file_path/attachment_type 必填，file_path 必须落在系统上传前缀下
 * （Ruling AG：以 bory.hrm.attachment.path-prefix 开头且不含 ".." 与反斜杠，防路径穿越/引用伪造），
 * security_level 白名单 {PUBLIC, INTERNAL, PRIVATE}（默认 PRIVATE），
 * upload_by=operatorId、upload_time=当前时间由服务端盖章（不信前端）；
 * update 仅允许改 file_name/security_level/remark——路径/哈希等元数据不可改
 * （防替换攻击面），密级同走白名单，以带 id+company_id 条件的稀疏更新落库（rows!=1 即拒绝）；
 * 读取侧按密级过滤在 V1 登记为推迟（不实现）。
 * remove 物理删除（DDL 无逻辑删除列）。本表无审计列可落，但写路径仍要求
 * operatorId 非空（Ruling L/U：操作人必须可从登录态取得）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class AttachmentServiceImpl implements IAttachmentService
{
    /** 密级默认值 */
    private static final String SECURITY_PRIVATE = "PRIVATE";

    /** 密级白名单（Ruling AG：本表 DDL 无 CHECK，服务层白名单收口） */
    private static final Set<String> SECURITY_LEVELS = Set.of("PUBLIC", "INTERNAL", "PRIVATE");

    private final HrEmployeeAttachmentMapper attachmentMapper;

    private final HrEmployeeMapper employeeMapper;

    private final HrmCompanyContext companyContext;

    /** 合法上传路径前缀（Ruling AG：file_path 必须落在系统上传根下；生产按环境覆盖） */
    private final String pathPrefix;

    public AttachmentServiceImpl(HrEmployeeAttachmentMapper attachmentMapper,
                                 HrEmployeeMapper employeeMapper,
                                 HrmCompanyContext companyContext,
                                 @Value("${bory.hrm.attachment.path-prefix:/profile/}") String pathPrefix)
    {
        this.attachmentMapper = attachmentMapper;
        this.employeeMapper = employeeMapper;
        this.companyContext = companyContext;
        this.pathPrefix = pathPrefix;
    }

    @Override
    public Page<HrEmployeeAttachment> selectPage(Page<HrEmployeeAttachment> page, HrEmployeeAttachment query)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeAttachment q = query == null ? new HrEmployeeAttachment() : query;
        LambdaQueryWrapper<HrEmployeeAttachment> wrapper = Wrappers.<HrEmployeeAttachment>lambdaQuery()
                .eq(HrEmployeeAttachment::getCompanyId, companyId)
                .eq(q.getEmployeeId() != null, HrEmployeeAttachment::getEmployeeId, q.getEmployeeId())
                .eq(q.getEmploymentId() != null, HrEmployeeAttachment::getEmploymentId, q.getEmploymentId())
                .eq(StringUtils.hasText(q.getAttachmentType()),
                        HrEmployeeAttachment::getAttachmentType, q.getAttachmentType())
                .orderByDesc(HrEmployeeAttachment::getUploadTime)
                .orderByDesc(HrEmployeeAttachment::getId);
        return attachmentMapper.selectPage(page, wrapper);
    }

    @Override
    public HrEmployeeAttachment getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeAttachment attachment = id == null ? null : attachmentMapper.selectById(id);
        if (attachment == null
                || (attachment.getCompanyId() != null && !companyId.equals(attachment.getCompanyId())))
        {
            throw new ServiceException("附件不存在");
        }
        return attachment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeAttachment create(AttachmentSaveDTO dto, Long operatorId)
    {
        requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        // 1. 员工：存在 + 本公司
        if (dto.getEmployeeId() == null)
        {
            throw new ServiceException("员工ID不能为空");
        }
        HrEmployee employee = employeeMapper.selectById(dto.getEmployeeId());
        if (employee == null
                || (employee.getCompanyId() != null && !companyId.equals(employee.getCompanyId())))
        {
            throw new ServiceException("员工不存在");
        }
        // 2. 必填元数据复验（API 面有 @NotBlank，服务层再兜底）
        if (!StringUtils.hasText(dto.getAttachmentType())
                || !StringUtils.hasText(dto.getFileName())
                || !StringUtils.hasText(dto.getFilePath()))
        {
            throw new ServiceException("附件类型/文件名/文件路径不能为空");
        }
        // 3. 路径与密级校验（Ruling AG）：file_path 必须落在系统上传前缀下，密级白名单收口
        validateFilePath(dto.getFilePath());
        String securityLevel = resolveSecurityLevel(dto.getSecurityLevel());
        // 4. 落库：上传人/上传时间服务端盖章，密级默认 PRIVATE
        HrEmployeeAttachment attachment = new HrEmployeeAttachment();
        attachment.setCompanyId(companyId);
        attachment.setEmployeeId(dto.getEmployeeId());
        attachment.setEmploymentId(dto.getEmploymentId());
        attachment.setAttachmentType(dto.getAttachmentType());
        attachment.setFileName(dto.getFileName());
        attachment.setFilePath(dto.getFilePath());
        attachment.setFileSize(dto.getFileSize());
        attachment.setFileExtension(dto.getFileExtension());
        attachment.setFileHash(dto.getFileHash());
        attachment.setSecurityLevel(securityLevel);
        attachment.setUploadBy(operatorId);
        attachment.setUploadTime(new Date());
        attachment.setRemark(dto.getRemark());
        attachmentMapper.insert(attachment);
        return attachment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeAttachment update(AttachmentUpdateDTO dto, Long operatorId)
    {
        requireOperator(operatorId);
        if (dto.getId() == null)
        {
            throw new ServiceException("附件ID不能为空");
        }
        Long companyId = companyContext.getCompanyId();
        HrEmployeeAttachment existing = attachmentMapper.selectById(dto.getId());
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("附件不存在");
        }
        // 仅 file_name/security_level/remark 可改；路径/哈希等元数据不可改（防替换攻击面）
        HrEmployeeAttachment patch = new HrEmployeeAttachment();
        patch.setId(existing.getId());
        boolean changed = false;
        if (dto.getFileName() != null)
        {
            if (!StringUtils.hasText(dto.getFileName()))
            {
                throw new ServiceException("文件名不能为空");
            }
            patch.setFileName(dto.getFileName());
            changed = true;
        }
        if (dto.getSecurityLevel() != null)
        {
            // 密级同走白名单（Ruling AG）：update 可改密级，不能在 create 收口后被绕过
            patch.setSecurityLevel(resolveSecurityLevel(dto.getSecurityLevel()));
            changed = true;
        }
        if (dto.getRemark() != null)
        {
            patch.setRemark(dto.getRemark());
            changed = true;
        }
        if (!changed)
        {
            throw new ServiceException("没有需要修改的字段");
        }
        int rows = attachmentMapper.update(patch, Wrappers.<HrEmployeeAttachment>lambdaUpdate()
                .eq(HrEmployeeAttachment::getId, existing.getId())
                .eq(HrEmployeeAttachment::getCompanyId, companyId));
        if (rows != 1)
        {
            throw new ServiceException("附件不存在或已变更，请刷新后重试");
        }
        // 出参以预检实体装配新值返回，免额外回查
        if (patch.getFileName() != null)
        {
            existing.setFileName(patch.getFileName());
        }
        if (patch.getSecurityLevel() != null)
        {
            existing.setSecurityLevel(patch.getSecurityLevel());
        }
        if (patch.getRemark() != null)
        {
            existing.setRemark(patch.getRemark());
        }
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        HrEmployeeAttachment existing = id == null ? null : attachmentMapper.selectById(id);
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("附件不存在");
        }
        // 该表无 del_flag：物理删除（Ruling V）
        attachmentMapper.deleteById(existing.getId());
    }

    /**
     * 附件路径校验（Ruling AG）：必须以系统上传前缀开头，且不含 ".."（路径穿越）
     * 与反斜杠（Windows 分隔符绕过）。读取侧按密级过滤在 V1 登记为推迟，不在此实现。
     */
    private void validateFilePath(String filePath)
    {
        if (!filePath.startsWith(pathPrefix)
                || filePath.contains("..")
                || filePath.indexOf('\\') >= 0)
        {
            throw new ServiceException("附件路径非法：必须以 " + pathPrefix
                    + " 开头且不含 \"..\" 或反斜杠");
        }
    }

    /** 密级白名单（Ruling AG）：null 取默认 PRIVATE，其余必须在 {PUBLIC, INTERNAL, PRIVATE} 内。 */
    private static String resolveSecurityLevel(String securityLevel)
    {
        String level = securityLevel == null ? SECURITY_PRIVATE : securityLevel;
        if (!SECURITY_LEVELS.contains(level))
        {
            throw new ServiceException("密级非法（仅支持 PUBLIC/INTERNAL/PRIVATE）");
        }
        return level;
    }

    /**
     * 操作人必填：本表虽无审计列，写路径仍要求登录态操作人（Ruling L/U）。
     */
    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }
}
