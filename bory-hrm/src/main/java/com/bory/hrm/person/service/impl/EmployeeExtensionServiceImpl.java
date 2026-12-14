package com.bory.hrm.person.service.impl;

import java.util.Date;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.domain.HrEmployeeExtension;
import com.bory.hrm.person.dto.HrmPersonDtos.EmployeeExtensionSaveDTO;
import com.bory.hrm.person.mapper.HrEmployeeExtensionMapper;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.service.IEmployeeExtensionService;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 员工扩展信息服务实现。
 * <p>
 * 保存语义：uk_employee_extension(employee_id) 决定「一行一员工」——存在则按 entity 重载做
 * 稀疏更新（仅 SET 业务字段 + update_by/update_time，不回写 company_id/employee_id），
 * 不存在则插入；并发首建由唯一键兜底并翻译为业务异常。写审计列显式落数字串操作人（Ruling L）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class EmployeeExtensionServiceImpl implements IEmployeeExtensionService
{
    private final HrEmployeeExtensionMapper extensionMapper;

    private final HrEmployeeMapper employeeMapper;

    private final HrmCompanyContext companyContext;

    public EmployeeExtensionServiceImpl(HrEmployeeExtensionMapper extensionMapper,
                                        HrEmployeeMapper employeeMapper,
                                        HrmCompanyContext companyContext)
    {
        this.extensionMapper = extensionMapper;
        this.employeeMapper = employeeMapper;
        this.companyContext = companyContext;
    }

    @Override
    public HrEmployeeExtension getByEmployeeId(Long employeeId)
    {
        if (employeeId == null)
        {
            return null;
        }
        return selectByEmployeeId(companyContext.getCompanyId(), employeeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeExtension save(EmployeeExtensionSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        HrEmployee employee = employeeMapper.selectById(dto.getEmployeeId());
        if (employee == null || (employee.getCompanyId() != null && !companyId.equals(employee.getCompanyId())))
        {
            throw new ServiceException("员工不存在");
        }
        HrEmployeeExtension existing = selectByEmployeeId(companyId, dto.getEmployeeId());
        try
        {
            if (existing != null)
            {
                // 稀疏更新：patch 仅带 id + 业务字段 + 审计，禁止回写 company_id/employee_id
                HrEmployeeExtension patch = new HrEmployeeExtension();
                patch.setId(existing.getId());
                applyBusinessFields(patch, dto);
                // Ruling L：update 路径只写 update_by 并显式推进 update_time
                patch.setUpdateBy(operator);
                patch.setGmtModified(new Date());
                extensionMapper.updateById(patch);
            }
            else
            {
                HrEmployeeExtension entity = new HrEmployeeExtension();
                entity.setCompanyId(companyId);
                entity.setEmployeeId(dto.getEmployeeId());
                applyBusinessFields(entity, dto);
                entity.setCreateBy(operator);
                entity.setUpdateBy(operator);
                extensionMapper.insert(entity);
            }
        }
        catch (DuplicateKeyException e)
        {
            // uk_employee_extension(employee_id) 并发首建冲突：提示按更新重试
            throw new ServiceException("员工扩展信息已存在，请刷新后重试");
        }
        return selectByEmployeeId(companyId, dto.getEmployeeId());
    }

    /** 按公司归属取扩展行；跨公司 employeeId 视同不存在。 */
    private HrEmployeeExtension selectByEmployeeId(Long companyId, Long employeeId)
    {
        return extensionMapper.selectOne(Wrappers.<HrEmployeeExtension>lambdaQuery()
                .eq(HrEmployeeExtension::getCompanyId, companyId)
                .eq(HrEmployeeExtension::getEmployeeId, employeeId));
    }

    /** 业务字段全量装载（实体上均声明 updateStrategy=ALWAYS，稀疏更新即可支持清空）。 */
    private static void applyBusinessFields(HrEmployeeExtension target, EmployeeExtensionSaveDTO dto)
    {
        target.setEducationLevel(dto.getEducationLevel());
        target.setGraduateSchool(dto.getGraduateSchool());
        target.setMajor(dto.getMajor());
        target.setAddress(dto.getAddress());
        target.setEmergencyContact(dto.getEmergencyContact());
        target.setEmergencyPhone(dto.getEmergencyPhone());
        target.setBankAccountEncrypted(dto.getBankAccountEncrypted());
        target.setBankName(dto.getBankName());
        target.setRemark(dto.getRemark());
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
