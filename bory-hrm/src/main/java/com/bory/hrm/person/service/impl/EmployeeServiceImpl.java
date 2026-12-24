package com.bory.hrm.person.service.impl;

import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.person.domain.Employee;
import com.bory.hrm.person.domain.EmployeeAssignment;
import com.bory.hrm.person.domain.EmployeeExtension;
import com.bory.hrm.person.domain.Employment;
import com.bory.hrm.person.dto.PersonDtos.EmployeeSaveDTO;
import com.bory.hrm.person.mapper.EmployeeAssignmentMapper;
import com.bory.hrm.person.mapper.EmployeeMapper;
import com.bory.hrm.person.mapper.EmploymentMapper;
import com.bory.hrm.person.service.IEmployeeExtensionService;
import com.bory.hrm.person.service.IEmployeeService;
import com.bory.hrm.person.support.EmployeePhotoSupport;
import com.bory.hrm.person.vo.EmployeeVo;
import com.bory.hrm.support.EmployeeCategory;
import com.bory.hrm.support.NoSequenceService;

/**
 * 员工统一身份主档服务实现（spec §5.3）。
 * <p>
 * 安全口径（Ruling S/Q）：HTTP 出参一律 VO——扩展实体携带 idNoEncrypted 原文与 idNoHmac、
 * 银行账号原文，绝不出服务层；证件号/银行账号只回显服务端掩码。
 * 审计口径（Ruling L）：hr_* 的 create_by/update_by 为 BIGINT 而 BaseEntity 为 String，
 * 写库前显式落 String.valueOf(operatorId)，避免 MetaObjectHandler 兜底填账号名撞 1366。
 * 照片绑定（HRM_EMPLOYEE / EMPLOYEE_PHOTO）随主档保存在同一事务内同步，失败整体回滚。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class EmployeeServiceImpl implements IEmployeeService
{
    /** 建档默认状态 */
    private static final String STATUS_ACTIVE = "ACTIVE";

    private static final String DUPLICATE_ID_NO_MESSAGE = "证件号已存在，禁止重复建档";

    private final EmployeeMapper employeeMapper;

    private final EmploymentMapper employmentMapper;

    private final EmployeeAssignmentMapper assignmentMapper;

    private final NoSequenceService noSequenceService;

    private final IEmployeeExtensionService extensionService;

    private final EmployeePhotoSupport photoSupport;

    public EmployeeServiceImpl(EmployeeMapper employeeMapper,
                               EmploymentMapper employmentMapper,
                               EmployeeAssignmentMapper assignmentMapper,
                               NoSequenceService noSequenceService,
                               IEmployeeExtensionService extensionService,
                               EmployeePhotoSupport photoSupport)
    {
        this.employeeMapper = employeeMapper;
        this.employmentMapper = employmentMapper;
        this.assignmentMapper = assignmentMapper;
        this.noSequenceService = noSequenceService;
        this.extensionService = extensionService;
        this.photoSupport = photoSupport;
    }

    @Override
    public Page<EmployeeVo> selectPage(Page<Employee> page, Employee query)
    {
        Employee q = query == null ? new Employee() : query;
        LambdaQueryWrapper<Employee> wrapper = Wrappers.<Employee>lambdaQuery()
                .like(StringUtils.hasText(q.getEmployeeName()), Employee::getEmployeeName, q.getEmployeeName())
                .like(StringUtils.hasText(q.getCode()), Employee::getCode, q.getCode())
                .eq(StringUtils.hasText(q.getPersonCategory()), Employee::getPersonCategory, q.getPersonCategory())
                .eq(StringUtils.hasText(q.getEmployeeStatus()), Employee::getEmployeeStatus, q.getEmployeeStatus())
                .orderByAsc(Employee::getCode);
        if (q.getOrgId() != null)
        {
            List<Long> employeeIds = assignmentMapper.selectList(Wrappers.<EmployeeAssignment>lambdaQuery()
                            .select(EmployeeAssignment::getEmployeeId)
                            .eq(EmployeeAssignment::getOrgId, q.getOrgId())
                            .eq(EmployeeAssignment::getAssignmentStatus, "ACTIVE"))
                    .stream()
                    .map(EmployeeAssignment::getEmployeeId)
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList();
            if (employeeIds.isEmpty())
            {
                Page<EmployeeVo> empty = new Page<>(page.getCurrent(), page.getSize(), 0);
                empty.setRecords(List.of());
                return empty;
            }
            wrapper.in(Employee::getId, employeeIds);
        }
        Page<Employee> result = employeeMapper.selectPage(page, wrapper);
        List<EmployeeVo> records = result.getRecords().stream().map(EmployeeVo::from).toList();
        Page<EmployeeVo> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records);
        return voPage;
    }

    @Override
    public EmployeeVo getInfo(Long id)
    {
        Employee employee = id == null ? null : employeeMapper.selectById(id);
        if (employee == null)
        {
            throw new ServiceException("员工不存在");
        }
        EmployeeExtension extension = extensionService.getByEmployeeId(id);
        return EmployeeVo.from(employee, extension);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmployeeVo create(EmployeeSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        String category = dto.getPersonCategory();
        if (EmployeeCategory.fromCode(category) == null)
        {
            throw new ServiceException("人员类别非法（仅支持 EMPLOYEE/LABOR/CONTRACT/MOM）");
        }
        Date now = new Date();
        Employee employee = new Employee();
        employee.setPersonCategory(category);
        // 全局工号服务端取号（正式工空/LABOR→L/CONTRACT→H/MOM→X + yyyyMM + 3位月流水），与建档同事务
        employee.setCode(noSequenceService.nextNo(category));
        employee.setNaturalNo(blankToNull(dto.getNaturalNo()));
        employee.setEmployeeName(dto.getEmployeeName());
        employee.setNameEn(blankToNull(dto.getNameEn()));
        employee.setGender(blankToNull(dto.getGender()));
        employee.setBirthday(dto.getBirthday());
        employee.setMobile(blankToNull(dto.getMobile()));
        employee.setEmail(blankToNull(dto.getEmail()));
        employee.setPhotoAttachmentId(dto.getPhotoAttachmentId());
        employee.setEmployeeStatus(StringUtils.hasText(dto.getEmployeeStatus())
                ? dto.getEmployeeStatus() : STATUS_ACTIVE);
        employee.setRemark(blankToNull(dto.getRemark()));
        // Ruling L：BIGINT 审计列显式落数字串操作人
        employee.setCreateBy(operator);
        employee.setUpdateBy(operator);
        employee.setGmtCreate(now);
        employee.setGmtModified(now);
        try
        {
            employeeMapper.insert(employee);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException(translateDuplicateKey(e));
        }
        EmployeeExtension savedExtension;
        try
        {
            savedExtension = extensionService.saveForEmployee(employee.getId(), dto, operatorId);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException(DUPLICATE_ID_NO_MESSAGE);
        }
        photoSupport.syncPhoto(employee.getId(), null, employee.getPhotoAttachmentId());
        return EmployeeVo.from(employee, savedExtension);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmployeeVo update(EmployeeSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (dto.getId() == null)
        {
            throw new ServiceException("员工ID不能为空");
        }
        Employee existing = employeeMapper.selectById(dto.getId());
        if (existing == null)
        {
            throw new ServiceException("员工不存在");
        }
        Long oldPhotoId = existing.getPhotoAttachmentId();
        // 禁改 code/personCategory：先留存库中原值，白名单覆写后强制写回（变更走异动流程）
        String code = existing.getCode();
        String personCategory = existing.getPersonCategory();
        existing.setEmployeeName(dto.getEmployeeName());
        if (dto.getNaturalNo() != null)
        {
            existing.setNaturalNo(blankToNull(dto.getNaturalNo()));
        }
        existing.setNameEn(blankToNull(dto.getNameEn()));
        existing.setGender(blankToNull(dto.getGender()));
        existing.setBirthday(dto.getBirthday());
        existing.setMobile(blankToNull(dto.getMobile()));
        existing.setEmail(blankToNull(dto.getEmail()));
        existing.setPhotoAttachmentId(dto.getPhotoAttachmentId());
        if (StringUtils.hasText(dto.getEmployeeStatus()))
        {
            existing.setEmployeeStatus(dto.getEmployeeStatus());
        }
        existing.setRemark(blankToNull(dto.getRemark()));
        existing.setCode(code);
        existing.setPersonCategory(personCategory);
        // Ruling L：update 路径只写 update_by 并显式推进 update_time
        existing.setUpdateBy(operator);
        existing.setGmtModified(new Date());
        try
        {
            employeeMapper.updateById(existing);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException(translateDuplicateKey(e));
        }
        EmployeeExtension savedExtension;
        try
        {
            savedExtension = extensionService.saveForEmployee(existing.getId(), dto, operatorId);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException(DUPLICATE_ID_NO_MESSAGE);
        }
        photoSupport.syncPhoto(existing.getId(), oldPhotoId, existing.getPhotoAttachmentId());
        return EmployeeVo.from(existing, savedExtension);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Employee existing = id == null ? null : employeeMapper.selectById(id);
        if (existing == null)
        {
            throw new ServiceException("员工不存在");
        }
        // 员工主档全局：任一公司存在 ACTIVE 用工关系均禁止删除主档（先结束用工关系）
        Long activeEmployments = employmentMapper.selectCount(Wrappers.<Employment>lambdaQuery()
                .eq(Employment::getEmployeeId, id)
                .eq(Employment::getEmploymentStatus, "ACTIVE"));
        if (activeEmployments != null && activeEmployments > 0)
        {
            throw new ServiceException("存在在职用工关系，禁止删除");
        }
        // 先解绑照片（文件业务存在性校验依赖员工行仍存在），再逻辑删除扩展与主档
        photoSupport.unbindAll(id);
        extensionService.deleteByEmployeeId(id, operatorId);
        // 逻辑删除走实体重载：deleteById(entity) 的 UPDATE 会带上 update_by/update_time
        Employee del = new Employee();
        del.setId(id);
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        employeeMapper.deleteById(del);
    }

    private static String translateDuplicateKey(DuplicateKeyException e)
    {
        String message = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
        if (message.contains("natural_no") || message.contains("natural"))
        {
            return "自然编号已存在";
        }
        if (message.contains("code"))
        {
            return "员工工号已存在，请重试";
        }
        return "员工信息重复，请检查工号或自然编号";
    }

    private static String blankToNull(String value)
    {
        return StringUtils.hasText(value) ? value : null;
    }

    /**
     * 操作人必填：operatorId 为空时若放任 BoryMetaObjectHandler 兜底，
     * 会向 hr_* 的 BIGINT 审计列写账号名（如 'admin'），触发 MySQL 1366。
     */
    private static String requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        return String.valueOf(operatorId);
    }
}
