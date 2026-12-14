package com.bory.hrm.person.service.impl;

import java.util.Date;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.domain.HrEmployeeSkill;
import com.bory.hrm.person.dto.HrmSkillDtos.SkillSaveDTO;
import com.bory.hrm.person.dto.HrmSkillDtos.SkillUpdateDTO;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmployeeSkillMapper;
import com.bory.hrm.person.service.ISkillService;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 员工技能服务实现（spec §4.2，Ruling AD）。
 * <p>
 * hr_employee_skill <b>有审计列、无 del_flag、无 remark</b>：remove 为物理删除。
 * create 校验员工存在+本公司，skill_code/skill_name 必填，
 * verification_status 强制 PENDING（不收前端值）、skill_status 默认 ACTIVE；
 * update 冻结 employeeId/skillCode 与核验列（verificationStatus/verifiedBy/verifiedTime
 * 不可手改），以带 id+company_id 条件的稀疏更新落库（rows!=1 即拒绝）。
 * verify 口径：预检 selectById（公司归属 + PENDING），已核验直接拒绝；
 * 核验盖章走 Mapper.markVerified 三参（id/companyId/operatorId，SQL 条件
 * verification_status='PENDING'），rows!=1 抛「技能已核验或不存在」。
 * 审计口径（Ruling L）：BIGINT 审计列显式落 String.valueOf(operatorId)，operatorId 为空即拒绝。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class SkillServiceImpl implements ISkillService
{
    /** 核验状态：待核验（新增默认；VERIFIED 由 Mapper.markVerified 盖章） */
    private static final String VERIFICATION_PENDING = "PENDING";

    /** 技能状态默认值 */
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final HrEmployeeSkillMapper skillMapper;

    private final HrEmployeeMapper employeeMapper;

    private final HrmCompanyContext companyContext;

    public SkillServiceImpl(HrEmployeeSkillMapper skillMapper,
                            HrEmployeeMapper employeeMapper,
                            HrmCompanyContext companyContext)
    {
        this.skillMapper = skillMapper;
        this.employeeMapper = employeeMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<HrEmployeeSkill> selectPage(Page<HrEmployeeSkill> page, HrEmployeeSkill query)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeSkill q = query == null ? new HrEmployeeSkill() : query;
        LambdaQueryWrapper<HrEmployeeSkill> wrapper = Wrappers.<HrEmployeeSkill>lambdaQuery()
                .eq(HrEmployeeSkill::getCompanyId, companyId)
                .eq(q.getEmployeeId() != null, HrEmployeeSkill::getEmployeeId, q.getEmployeeId())
                .eq(StringUtils.hasText(q.getSkillCode()), HrEmployeeSkill::getSkillCode, q.getSkillCode())
                .eq(StringUtils.hasText(q.getVerificationStatus()),
                        HrEmployeeSkill::getVerificationStatus, q.getVerificationStatus())
                .eq(StringUtils.hasText(q.getSkillStatus()),
                        HrEmployeeSkill::getSkillStatus, q.getSkillStatus())
                .orderByDesc(HrEmployeeSkill::getId);
        return skillMapper.selectPage(page, wrapper);
    }

    @Override
    public HrEmployeeSkill getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeSkill skill = id == null ? null : skillMapper.selectById(id);
        if (skill == null || (skill.getCompanyId() != null && !companyId.equals(skill.getCompanyId())))
        {
            throw new ServiceException("技能不存在");
        }
        return skill;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeSkill create(SkillSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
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
        // 2. 必填复验
        if (!StringUtils.hasText(dto.getSkillCode()) || !StringUtils.hasText(dto.getSkillName()))
        {
            throw new ServiceException("技能编码/技能名称不能为空");
        }
        if (dto.getSkillStatus() != null && !StringUtils.hasText(dto.getSkillStatus()))
        {
            throw new ServiceException("技能状态不能为空");
        }
        // 3. 落库：核验状态强制 PENDING（核验结果只经 verify 动作产生）
        HrEmployeeSkill skill = new HrEmployeeSkill();
        skill.setCompanyId(companyId);
        skill.setEmployeeId(dto.getEmployeeId());
        skill.setSkillCode(dto.getSkillCode());
        skill.setSkillName(dto.getSkillName());
        skill.setSkillLevel(dto.getSkillLevel());
        skill.setCertificateNo(dto.getCertificateNo());
        skill.setIssueDate(dto.getIssueDate());
        skill.setExpiryDate(dto.getExpiryDate());
        skill.setVerificationStatus(VERIFICATION_PENDING);
        skill.setVerifiedBy(null);
        skill.setVerifiedTime(null);
        skill.setSkillStatus(dto.getSkillStatus() == null ? STATUS_ACTIVE : dto.getSkillStatus());
        skill.setCreateBy(operator);
        skill.setUpdateBy(operator);
        skillMapper.insert(skill);
        return skill;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeSkill update(SkillUpdateDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (dto.getId() == null)
        {
            throw new ServiceException("技能ID不能为空");
        }
        Long companyId = companyContext.getCompanyId();
        HrEmployeeSkill existing = skillMapper.selectById(dto.getId());
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("技能不存在");
        }
        // 稀疏 patch 条件更新：employeeId/skillCode 与核验列（verificationStatus/verifiedBy/
        // verifiedTime）冻结，绝不进 SET——核验结果不可手改
        HrEmployeeSkill patch = new HrEmployeeSkill();
        patch.setId(existing.getId());
        if (dto.getSkillName() != null)
        {
            if (!StringUtils.hasText(dto.getSkillName()))
            {
                throw new ServiceException("技能名称不能为空");
            }
            patch.setSkillName(dto.getSkillName());
        }
        if (dto.getSkillLevel() != null)
        {
            patch.setSkillLevel(dto.getSkillLevel());
        }
        if (dto.getCertificateNo() != null)
        {
            patch.setCertificateNo(dto.getCertificateNo());
        }
        if (dto.getIssueDate() != null)
        {
            patch.setIssueDate(dto.getIssueDate());
        }
        if (dto.getExpiryDate() != null)
        {
            patch.setExpiryDate(dto.getExpiryDate());
        }
        if (dto.getSkillStatus() != null)
        {
            if (!StringUtils.hasText(dto.getSkillStatus()))
            {
                throw new ServiceException("技能状态不能为空");
            }
            patch.setSkillStatus(dto.getSkillStatus());
        }
        patch.setUpdateBy(operator);
        patch.setGmtModified(new Date());
        int rows = skillMapper.update(patch, Wrappers.<HrEmployeeSkill>lambdaUpdate()
                .eq(HrEmployeeSkill::getId, existing.getId())
                .eq(HrEmployeeSkill::getCompanyId, companyId));
        if (rows != 1)
        {
            throw new ServiceException("技能不存在或已变更，请刷新后重试");
        }
        // 出参以预检实体装配新值返回，免额外回查
        if (patch.getSkillName() != null)
        {
            existing.setSkillName(patch.getSkillName());
        }
        if (patch.getSkillLevel() != null)
        {
            existing.setSkillLevel(patch.getSkillLevel());
        }
        if (patch.getCertificateNo() != null)
        {
            existing.setCertificateNo(patch.getCertificateNo());
        }
        if (patch.getIssueDate() != null)
        {
            existing.setIssueDate(patch.getIssueDate());
        }
        if (patch.getExpiryDate() != null)
        {
            existing.setExpiryDate(patch.getExpiryDate());
        }
        if (patch.getSkillStatus() != null)
        {
            existing.setSkillStatus(patch.getSkillStatus());
        }
        existing.setUpdateBy(operator);
        existing.setGmtModified(patch.getGmtModified());
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        HrEmployeeSkill existing = id == null ? null : skillMapper.selectById(id);
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("技能不存在");
        }
        // 该表无 del_flag：物理删除（Ruling V）
        skillMapper.deleteById(existing.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void verify(Long skillId, Long operatorId)
    {
        requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        // 预检：存在 + 公司归属 + 待核验（已核验不必踏 SQL，直接拒绝）
        HrEmployeeSkill skill = skillId == null ? null : skillMapper.selectById(skillId);
        if (skill == null
                || (skill.getCompanyId() != null && !companyId.equals(skill.getCompanyId())))
        {
            throw new ServiceException("技能已核验或不存在");
        }
        if (!VERIFICATION_PENDING.equals(skill.getVerificationStatus()))
        {
            throw new ServiceException("技能已核验或不存在");
        }
        // 核验盖章（Ruling AD）：三参条件更新，SQL 再以 PENDING 兜底并发重复核验
        int rows = skillMapper.markVerified(skillId, companyId, operatorId);
        if (rows != 1)
        {
            throw new ServiceException("技能已核验或不存在");
        }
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
