package com.bory.hrm.person.service.impl;

import java.time.LocalDate;
import java.util.Date;
import java.util.Objects;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.domain.HrEmployeeContract;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.dto.HrmContractDtos.ContractSaveDTO;
import com.bory.hrm.person.dto.HrmContractDtos.ContractUpdateDTO;
import com.bory.hrm.person.mapper.HrEmployeeContractMapper;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.person.service.IContractService;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 劳动合同服务实现（spec §4.2，Ruling V：以冻结 DDL 为准）。
 * <p>
 * 合同状态：hr_employee_contract 的 DDL <b>无 CHECK 约束</b>（已核对迁移脚本），
 * 服务层按 {DRAFT, SIGNED, ACTIVE, EXPIRED, TERMINATED} 白名单收口，默认 DRAFT；
 * 合同号取号 "HT" + IdWorker.getIdStr()，唯一性由 uk(company_id, contract_no) 兜底
 * （冲突翻译为业务异常）。
 * create 校验顺序（先全部校验、后写库）：员工存在+本公司 → 用工关系存在+本公司+ACTIVE+
 * 员工匹配 → 状态白名单 → 日期合法（end_date 有则 ≥ start_date）→ 落库。
 * update 冻结 employeeId/employmentId/contractNo/contractType（绝不进 SET），
 * 可改日期/状态/签署方/提醒天数/终止信息；end_date 为稀疏更新（Ruling AE：null 保持原值，
 * V1 不支持通过 edit 清空结束日期），日期合法性按「结果态」校验（结果态 end 有则 ≥ 结果态 start）；
 * 已终止合同不得重新激活（termination 信息存在时拒绝置 ACTIVE）；
 * 以带 id+company_id 条件的稀疏更新落库（rows!=1 即拒绝）。
 * remove 逻辑删除（del_flag=2）并落审计，不物理删除。
 * 审计口径（Ruling L）：BIGINT 审计列显式落 String.valueOf(operatorId)，operatorId 为空即拒绝。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class ContractServiceImpl implements IContractService
{
    /** 合同状态白名单（本表 DDL 无 CHECK，服务层对齐 spec 口径） */
    private static final Set<String> CONTRACT_STATUSES =
            Set.of("DRAFT", "SIGNED", "ACTIVE", "EXPIRED", "TERMINATED");

    private static final String STATUS_DRAFT = "DRAFT";

    private static final String STATUS_ACTIVE = "ACTIVE";

    private static final String EMPLOYMENT_ACTIVE = "ACTIVE";

    /** 到期提醒天数默认值 */
    private static final int DEFAULT_REMIND_DAYS = 30;

    private final HrEmployeeContractMapper contractMapper;

    private final HrEmployeeMapper employeeMapper;

    private final HrEmploymentMapper employmentMapper;

    private final HrmCompanyContext companyContext;

    public ContractServiceImpl(HrEmployeeContractMapper contractMapper,
                               HrEmployeeMapper employeeMapper,
                               HrEmploymentMapper employmentMapper,
                               HrmCompanyContext companyContext)
    {
        this.contractMapper = contractMapper;
        this.employeeMapper = employeeMapper;
        this.employmentMapper = employmentMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<HrEmployeeContract> selectPage(Page<HrEmployeeContract> page, HrEmployeeContract query)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeContract q = query == null ? new HrEmployeeContract() : query;
        LambdaQueryWrapper<HrEmployeeContract> wrapper = Wrappers.<HrEmployeeContract>lambdaQuery()
                .eq(HrEmployeeContract::getCompanyId, companyId)
                .eq(q.getEmployeeId() != null, HrEmployeeContract::getEmployeeId, q.getEmployeeId())
                .eq(q.getEmploymentId() != null, HrEmployeeContract::getEmploymentId, q.getEmploymentId())
                .eq(StringUtils.hasText(q.getContractStatus()),
                        HrEmployeeContract::getContractStatus, q.getContractStatus())
                .eq(StringUtils.hasText(q.getContractType()),
                        HrEmployeeContract::getContractType, q.getContractType())
                .eq(q.getEndDate() != null, HrEmployeeContract::getEndDate, q.getEndDate())
                .orderByDesc(HrEmployeeContract::getStartDate)
                .orderByDesc(HrEmployeeContract::getId);
        return contractMapper.selectPage(page, wrapper);
    }

    @Override
    public HrEmployeeContract getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeContract contract = id == null ? null : contractMapper.selectById(id);
        if (contract == null
                || (contract.getCompanyId() != null && !companyId.equals(contract.getCompanyId())))
        {
            throw new ServiceException("合同不存在");
        }
        return contract;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeContract create(ContractSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        // 1. 员工：存在 + 本公司
        requireEmployee(dto.getEmployeeId(), companyId);
        // 2. 用工关系：存在 + 本公司 + ACTIVE + 员工匹配
        HrEmployment employment = dto.getEmploymentId() == null
                ? null : employmentMapper.selectById(dto.getEmploymentId());
        if (employment == null
                || (employment.getCompanyId() != null && !companyId.equals(employment.getCompanyId()))
                || !EMPLOYMENT_ACTIVE.equals(employment.getEmploymentStatus()))
        {
            throw new ServiceException("用工关系不存在或已结束");
        }
        if (!Objects.equals(employment.getEmployeeId(), dto.getEmployeeId()))
        {
            throw new ServiceException("合同员工与用工关系所属员工不一致");
        }
        // 3. 状态白名单（本表 DDL 无 CHECK，服务层白名单收口）
        String status = dto.getContractStatus() == null ? STATUS_DRAFT : dto.getContractStatus();
        if (!CONTRACT_STATUSES.contains(status))
        {
            throw new ServiceException("合同状态非法（仅支持 DRAFT/SIGNED/ACTIVE/EXPIRED/TERMINATED）");
        }
        // 4. 日期合法（end_date 有则 ≥ start_date）
        LocalDate startDate = dto.getStartDate();
        if (startDate == null)
        {
            throw new ServiceException("开始日期不能为空");
        }
        LocalDate endDate = dto.getEndDate();
        if (endDate != null && endDate.isBefore(startDate))
        {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        // 5. 落库（合同号服务端取号；提醒天数缺省 30）
        HrEmployeeContract contract = new HrEmployeeContract();
        contract.setCompanyId(companyId);
        contract.setContractNo("HT" + IdWorker.getIdStr());
        contract.setEmployeeId(dto.getEmployeeId());
        contract.setEmploymentId(dto.getEmploymentId());
        contract.setContractType(dto.getContractType());
        contract.setSigningPartyType(dto.getSigningPartyType());
        contract.setSigningPartyId(dto.getSigningPartyId());
        contract.setStartDate(startDate);
        contract.setEndDate(endDate);
        contract.setSignedDate(dto.getSignedDate());
        contract.setContractStatus(status);
        contract.setRenewalRemindDays(dto.getRenewalRemindDays() == null
                ? DEFAULT_REMIND_DAYS : dto.getRenewalRemindDays());
        contract.setAttachmentId(dto.getAttachmentId());
        contract.setTerminationDate(dto.getTerminationDate());
        contract.setTerminationReason(dto.getTerminationReason());
        contract.setCreateBy(operator);
        contract.setUpdateBy(operator);
        try
        {
            contractMapper.insert(contract);
        }
        catch (DuplicateKeyException e)
        {
            // uk_contract_no(company_id, contract_no) 唯一冲突（雪花号重号概率极低，防御性翻译）
            throw new ServiceException("合同编号已存在，请重试");
        }
        return contract;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeContract update(ContractUpdateDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (dto.getId() == null)
        {
            throw new ServiceException("合同ID不能为空");
        }
        Long companyId = companyContext.getCompanyId();
        HrEmployeeContract existing = contractMapper.selectById(dto.getId());
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("合同不存在");
        }
        // 状态白名单（仅当显式传入）
        if (dto.getContractStatus() != null && !CONTRACT_STATUSES.contains(dto.getContractStatus()))
        {
            throw new ServiceException("合同状态非法（仅支持 DRAFT/SIGNED/ACTIVE/EXPIRED/TERMINATED）");
        }
        // 日期合法：按「结果态」校验（Ruling AE 稀疏更新：dto 未传则沿用库值；
        // 结果态 end 为 null 即无固定期限，恒合法；否则 end 不得早于结果态 start）
        LocalDate effectiveStart = dto.getStartDate() == null ? existing.getStartDate() : dto.getStartDate();
        LocalDate effectiveEnd = dto.getEndDate() == null ? existing.getEndDate() : dto.getEndDate();
        if (effectiveEnd != null && effectiveStart != null && effectiveEnd.isBefore(effectiveStart))
        {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        // 已终止合同不得重新激活（终止信息存在时禁止置 ACTIVE，避免残留终止数据）
        String status = dto.getContractStatus() == null ? existing.getContractStatus() : dto.getContractStatus();
        if (STATUS_ACTIVE.equals(status)
                && (existing.getTerminationDate() != null
                        || StringUtils.hasText(existing.getTerminationReason())))
        {
            throw new ServiceException("合同已终止，不能重新激活");
        }
        // 稀疏 patch 条件更新：employeeId/employmentId/contractNo/contractType 冻结列绝不进 SET
        HrEmployeeContract patch = new HrEmployeeContract();
        patch.setId(existing.getId());
        if (dto.getStartDate() != null)
        {
            patch.setStartDate(dto.getStartDate());
        }
        // end_date 稀疏更新（Ruling AE）：null 保持原值；V1 不支持通过 edit 清空结束日期
        if (dto.getEndDate() != null)
        {
            patch.setEndDate(dto.getEndDate());
        }
        if (dto.getSignedDate() != null)
        {
            patch.setSignedDate(dto.getSignedDate());
        }
        if (dto.getContractStatus() != null)
        {
            patch.setContractStatus(dto.getContractStatus());
        }
        if (dto.getSigningPartyType() != null)
        {
            if (!StringUtils.hasText(dto.getSigningPartyType()))
            {
                throw new ServiceException("签署方类型不能为空");
            }
            patch.setSigningPartyType(dto.getSigningPartyType());
            patch.setSigningPartyId(dto.getSigningPartyId());
        }
        else if (dto.getSigningPartyId() != null)
        {
            patch.setSigningPartyId(dto.getSigningPartyId());
        }
        if (dto.getRenewalRemindDays() != null)
        {
            patch.setRenewalRemindDays(dto.getRenewalRemindDays());
        }
        if (dto.getTerminationDate() != null)
        {
            patch.setTerminationDate(dto.getTerminationDate());
        }
        if (dto.getTerminationReason() != null)
        {
            patch.setTerminationReason(dto.getTerminationReason());
        }
        patch.setUpdateBy(operator);
        patch.setGmtModified(new Date());
        int rows = contractMapper.update(patch, Wrappers.<HrEmployeeContract>lambdaUpdate()
                .eq(HrEmployeeContract::getId, existing.getId())
                .eq(HrEmployeeContract::getCompanyId, companyId));
        if (rows != 1)
        {
            throw new ServiceException("合同不存在或已变更，请刷新后重试");
        }
        // 出参以预检实体装配新值返回，免额外回查
        existing.setStartDate(effectiveStart);
        existing.setEndDate(effectiveEnd);
        if (dto.getSignedDate() != null)
        {
            existing.setSignedDate(dto.getSignedDate());
        }
        existing.setContractStatus(status);
        if (dto.getSigningPartyType() != null)
        {
            existing.setSigningPartyType(dto.getSigningPartyType());
            existing.setSigningPartyId(dto.getSigningPartyId());
        }
        else if (dto.getSigningPartyId() != null)
        {
            existing.setSigningPartyId(dto.getSigningPartyId());
        }
        if (dto.getRenewalRemindDays() != null)
        {
            existing.setRenewalRemindDays(dto.getRenewalRemindDays());
        }
        if (dto.getTerminationDate() != null)
        {
            existing.setTerminationDate(dto.getTerminationDate());
        }
        if (dto.getTerminationReason() != null)
        {
            existing.setTerminationReason(dto.getTerminationReason());
        }
        existing.setUpdateBy(operator);
        existing.setGmtModified(patch.getGmtModified());
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        HrEmployeeContract existing = id == null ? null : contractMapper.selectById(id);
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("合同不存在");
        }
        // 逻辑删除走实体重载：deleteById(entity) 的 UPDATE 会带上 update_by/update_time
        HrEmployeeContract del = new HrEmployeeContract();
        del.setId(existing.getId());
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        contractMapper.deleteById(del);
    }

    /** 员工校验：存在 + 本公司。 */
    private HrEmployee requireEmployee(Long employeeId, Long companyId)
    {
        if (employeeId == null)
        {
            throw new ServiceException("员工ID不能为空");
        }
        HrEmployee employee = employeeMapper.selectById(employeeId);
        if (employee == null
                || (employee.getCompanyId() != null && !companyId.equals(employee.getCompanyId())))
        {
            throw new ServiceException("员工不存在");
        }
        return employee;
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
