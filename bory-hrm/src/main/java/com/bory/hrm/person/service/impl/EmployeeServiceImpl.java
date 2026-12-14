package com.bory.hrm.person.service.impl;

import java.util.Date;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.dto.HrmPersonDtos.EmployeeSaveDTO;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.person.service.IEmployeeService;
import com.bory.hrm.person.vo.EmployeeVo;
import com.bory.hrm.support.HrmCompanyContext;
import com.bory.hrm.support.HrmIdHmacSupport;
import com.bory.hrm.support.HrmNoSequenceService;

/**
 * 员工身份主档服务实现（spec §5.3）。
 * <p>
 * 安全口径（Ruling S）：HTTP 出参一律 VO——实体携带 idNoEncrypted 原文与 idNoHmac，
 * 绝不出服务层；证件号只回显服务端掩码 idNoMasked（Ruling Q）。
 * 审计口径（Ruling L）：hr_employee 的 create_by/update_by 为 BIGINT 而 BaseEntity 为 String，
 * 写库前显式落 String.valueOf(operatorId)，避免 MetaObjectHandler 兜底填账号名撞 1366。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class EmployeeServiceImpl implements IEmployeeService
{
    /** 人员类别白名单：决定取号序列（E/L） */
    private static final String CATEGORY_EMPLOYEE = "EMPLOYEE";
    private static final String CATEGORY_LABOR = "LABOR";

    /** 建档默认状态 */
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final HrEmployeeMapper employeeMapper;

    private final HrEmploymentMapper employmentMapper;

    private final HrmCompanyContext companyContext;

    private final HrmNoSequenceService noSequenceService;

    private final HrmIdHmacSupport hmacSupport;

    public EmployeeServiceImpl(HrEmployeeMapper employeeMapper,
                               HrEmploymentMapper employmentMapper,
                               HrmCompanyContext companyContext,
                               HrmNoSequenceService noSequenceService,
                               HrmIdHmacSupport hmacSupport)
    {
        this.employeeMapper = employeeMapper;
        this.employmentMapper = employmentMapper;
        this.companyContext = companyContext;
        this.noSequenceService = noSequenceService;
        this.hmacSupport = hmacSupport;
    }

    @Override
    public Page<EmployeeVo> selectPage(Page<HrEmployee> page, HrEmployee query)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployee q = query == null ? new HrEmployee() : query;
        LambdaQueryWrapper<HrEmployee> wrapper = Wrappers.<HrEmployee>lambdaQuery()
                .eq(HrEmployee::getCompanyId, companyId)
                .like(StringUtils.hasText(q.getEmployeeName()), HrEmployee::getEmployeeName, q.getEmployeeName())
                .like(StringUtils.hasText(q.getEmployeeNo()), HrEmployee::getEmployeeNo, q.getEmployeeNo())
                .eq(StringUtils.hasText(q.getPersonCategory()), HrEmployee::getPersonCategory, q.getPersonCategory())
                .eq(StringUtils.hasText(q.getEmployeeStatus()), HrEmployee::getEmployeeStatus, q.getEmployeeStatus())
                .orderByAsc(HrEmployee::getEmployeeNo);
        Page<HrEmployee> result = employeeMapper.selectPage(page, wrapper);
        List<EmployeeVo> records = result.getRecords().stream().map(this::toVo).toList();
        Page<EmployeeVo> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records);
        return voPage;
    }

    @Override
    public EmployeeVo getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployee employee = id == null ? null : employeeMapper.selectById(id);
        if (employee == null || (employee.getCompanyId() != null && !companyId.equals(employee.getCompanyId())))
        {
            throw new ServiceException("员工不存在");
        }
        return toVo(employee);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmployeeVo create(EmployeeSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        String category = dto.getPersonCategory();
        if (!CATEGORY_EMPLOYEE.equals(category) && !CATEGORY_LABOR.equals(category))
        {
            throw new ServiceException("人员类别非法（仅支持 EMPLOYEE/LABOR）");
        }
        Long companyId = companyContext.getCompanyId();
        HrEmployee employee = new HrEmployee();
        employee.setCompanyId(companyId);
        employee.setPersonCategory(category);
        // 工号服务端取号（EMPLOYEE→E、LABOR→L），与建档同事务
        employee.setEmployeeNo(noSequenceService.nextNo(category));
        employee.setEmployeeName(dto.getEmployeeName());
        employee.setGender(dto.getGender());
        employee.setBirthday(dto.getBirthday());
        employee.setMobile(dto.getMobile());
        employee.setEmail(dto.getEmail());
        employee.setIdType(dto.getIdType());
        employee.setIdNoEncrypted(dto.getIdNo());
        employee.setIdNoHmac(hmacSupport.hmacOrNull(dto.getIdNo()));
        employee.setNationality(dto.getNationality());
        employee.setEmployeeStatus(STATUS_ACTIVE);
        employee.setRemark(dto.getRemark());
        // Ruling L：BIGINT 审计列显式落数字串操作人
        employee.setCreateBy(operator);
        employee.setUpdateBy(operator);
        try
        {
            employeeMapper.insert(employee);
        }
        catch (DuplicateKeyException e)
        {
            // uk_employee_id_hmac(company_id, id_no_hmac) 唯一冲突：同一证件号禁止重复建档
            throw new ServiceException("证件号已存在，禁止重复建档");
        }
        return toVo(employee);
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
        Long companyId = companyContext.getCompanyId();
        HrEmployee existing = employeeMapper.selectById(dto.getId());
        if (existing == null || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("员工不存在");
        }
        // 禁改 employeeNo/personCategory：先留存库中原值，白名单覆写后强制写回（变更走 Task 9 异动）
        String employeeNo = existing.getEmployeeNo();
        String personCategory = existing.getPersonCategory();
        existing.setEmployeeName(dto.getEmployeeName());
        existing.setGender(dto.getGender());
        existing.setBirthday(dto.getBirthday());
        existing.setMobile(dto.getMobile());
        existing.setEmail(dto.getEmail());
        existing.setIdType(dto.getIdType());
        existing.setNationality(dto.getNationality());
        existing.setRemark(dto.getRemark());
        if (StringUtils.hasText(dto.getEmployeeStatus()))
        {
            existing.setEmployeeStatus(dto.getEmployeeStatus());
        }
        existing.setEmployeeNo(employeeNo);
        existing.setPersonCategory(personCategory);
        // 证件号：非空且与库中不同才更新并重算 HMAC；为空表示不修改证件相关列
        String idNo = dto.getIdNo();
        if (StringUtils.hasText(idNo) && !idNo.equals(existing.getIdNoEncrypted()))
        {
            existing.setIdNoEncrypted(idNo);
            existing.setIdNoHmac(hmacSupport.hmacOrNull(idNo));
        }
        // Ruling L：update 路径只写 update_by 并显式推进 update_time
        existing.setUpdateBy(operator);
        existing.setGmtModified(new Date());
        try
        {
            employeeMapper.updateById(existing);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("证件号已存在，禁止重复建档");
        }
        return toVo(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        HrEmployee existing = id == null ? null : employeeMapper.selectById(id);
        if (existing == null || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("员工不存在");
        }
        // Task 8 回补（Ruling R/W）：存在 ACTIVE 用工关系时禁止删除主档（先结束用工关系）
        Long activeEmployments = employmentMapper.selectCount(Wrappers.<HrEmployment>lambdaQuery()
                .eq(HrEmployment::getCompanyId, companyId)
                .eq(HrEmployment::getEmployeeId, id)
                .eq(HrEmployment::getEmploymentStatus, "ACTIVE"));
        if (activeEmployments != null && activeEmployments > 0)
        {
            throw new ServiceException("存在在职用工关系，禁止删除");
        }
        // 逻辑删除走实体重载：deleteById(entity) 的 UPDATE 会带上 update_by/update_time
        HrEmployee del = new HrEmployee();
        del.setId(id);
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        employeeMapper.deleteById(del);
    }

    /** 实体 → 脱敏 VO：证件掩码由本服务生成后注入（Ruling Q/S），VO 不接触原文与 HMAC。 */
    private EmployeeVo toVo(HrEmployee employee)
    {
        EmployeeVo vo = EmployeeVo.from(employee);
        if (vo != null)
        {
            vo.setIdNoMasked(mask(employee.getIdNoEncrypted()));
        }
        return vo;
    }

    /**
     * 证件号掩码（Ruling Q）：
     * null/空白 → null；长度≥7 → 前 4 + * ×(len−6) + 后 2；
     * 2≤len≤6 → 首 1 + * ×(len−2) + 尾 1；len&lt;2 → * ×len。
     */
    private static String mask(String idNo)
    {
        if (idNo == null || idNo.isBlank())
        {
            return null;
        }
        int len = idNo.length();
        if (len >= 7)
        {
            return idNo.substring(0, 4) + "*".repeat(len - 6) + idNo.substring(len - 2);
        }
        if (len >= 2)
        {
            return idNo.substring(0, 1) + "*".repeat(len - 2) + idNo.substring(len - 1);
        }
        return "*".repeat(len);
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
