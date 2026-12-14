package com.bory.hrm.person.service.impl;

import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Set;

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
import com.bory.hrm.person.dto.HrmPersonDtos.EmploymentSaveDTO;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.person.service.IEmploymentService;
import com.bory.hrm.support.HrmCompanyContext;
import com.bory.hrm.support.HrmNoSequenceService;

/**
 * 用工关系服务实现（spec §4.2，E1~E4 + 期间重叠，Ruling U/L）。
 * <p>
 * E1~E4 落地：employment_type 四值、source_type DIRECT/AGENCY、settlement_party_type
 * PERSON/SUPPLIER（AGENCY 作废）、settlement_party_id 必填、uk(company_id, employment_no)。
 * 联动规则：AGENCY ⇒ providerId 非空且 = settlementPartyId；PERSON ⇒ settlementPartyId 必须为
 * 员工本人；SUPPLIER ⇒ settlementPartyId 为 BORY supplier_id——<b>provider 准入映射校验
 * （hr_labor_provider ACTIVE）留给计划 B 的 provider 服务接入</b>，本任务只做结构校验。
 * 期间重叠：同公司同人 ACTIVE 用工关系按半开区间 [start, end) 互斥（countOverlap），
 * update 改日期时以 excludeId=自身 重跑。
 * 生命周期：create → ACTIVE；endEmployment → ENDED（不物理删除，不得改回 ACTIVE）。
 * 并发口径（fix 轮 1）：update/endEmployment 一律「稀疏 patch 实体 + 带
 * employment_status='ACTIVE' 条件的 update」，冻结列绝不进 SET，状态迁移以条件更新的
 * 影响行数为准（rows != 1 即拒绝），杜绝并发 ENDED→ACTIVE 回写；SELECT 预检仅用于校验消息。
 * 审计口径（Ruling L）：BIGINT 审计列显式落 String.valueOf(operatorId)，
 * update/endEmployment 显式推进 update_time。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class EmploymentServiceImpl implements IEmploymentService
{
    /** 用工类型白名单（E2） */
    private static final Set<String> EMPLOYMENT_TYPES = Set.of(
            "LABOR_CONTRACT", "SERVICE_AGREEMENT", "DISPATCH", "OTHER");

    /** 用工来源白名单 */
    private static final Set<String> SOURCE_TYPES = Set.of("DIRECT", "AGENCY");

    /** 结算对象类型白名单（E1：AGENCY 作废） */
    private static final Set<String> SETTLEMENT_TYPES = Set.of("PERSON", "SUPPLIER");

    private static final String SOURCE_AGENCY = "AGENCY";

    private static final String SETTLEMENT_PERSON = "PERSON";

    private static final String STATUS_ACTIVE = "ACTIVE";

    private static final String STATUS_ENDED = "ENDED";

    private final HrEmploymentMapper employmentMapper;

    private final HrEmployeeMapper employeeMapper;

    private final HrmCompanyContext companyContext;

    private final HrmNoSequenceService noSequenceService;

    public EmploymentServiceImpl(HrEmploymentMapper employmentMapper,
                                 HrEmployeeMapper employeeMapper,
                                 HrmCompanyContext companyContext,
                                 HrmNoSequenceService noSequenceService)
    {
        this.employmentMapper = employmentMapper;
        this.employeeMapper = employeeMapper;
        this.companyContext = companyContext;
        this.noSequenceService = noSequenceService;
    }

    @Override
    public Page<HrEmployment> selectPage(Page<HrEmployment> page, HrEmployment query)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployment q = query == null ? new HrEmployment() : query;
        LambdaQueryWrapper<HrEmployment> wrapper = Wrappers.<HrEmployment>lambdaQuery()
                .eq(HrEmployment::getCompanyId, companyId)
                .eq(q.getEmployeeId() != null, HrEmployment::getEmployeeId, q.getEmployeeId())
                .eq(StringUtils.hasText(q.getEmploymentNo()), HrEmployment::getEmploymentNo, q.getEmploymentNo())
                .eq(StringUtils.hasText(q.getEmploymentType()), HrEmployment::getEmploymentType, q.getEmploymentType())
                .eq(StringUtils.hasText(q.getSourceType()), HrEmployment::getSourceType, q.getSourceType())
                .eq(StringUtils.hasText(q.getEmploymentStatus()), HrEmployment::getEmploymentStatus, q.getEmploymentStatus())
                .eq(q.getProviderId() != null, HrEmployment::getProviderId, q.getProviderId())
                .orderByDesc(HrEmployment::getStartDate)
                .orderByDesc(HrEmployment::getId);
        return employmentMapper.selectPage(page, wrapper);
    }

    @Override
    public HrEmployment getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployment employment = id == null ? null : employmentMapper.selectById(id);
        if (employment == null
                || (employment.getCompanyId() != null && !companyId.equals(employment.getCompanyId())))
        {
            throw new ServiceException("用工关系不存在");
        }
        return employment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployment create(EmploymentSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        // 1. 员工必须存在、本公司且在职（离职后禁止新建用工关系）
        HrEmployee employee = dto.getEmployeeId() == null ? null : employeeMapper.selectById(dto.getEmployeeId());
        if (employee == null || !STATUS_ACTIVE.equals(employee.getEmployeeStatus())
                || (employee.getCompanyId() != null && !companyId.equals(employee.getCompanyId())))
        {
            throw new ServiceException("员工不存在或已离职");
        }
        // 2. 类型/来源/结算对象类型白名单（E1/E2）
        validateWhitelists(dto.getEmploymentType(), dto.getSourceType(), dto.getSettlementPartyType());
        // 0I-1：跨模块调用面不以 DTO @NotNull 兜底，结算对象在联动规则前显式判空
        if (dto.getSettlementPartyId() == null)
        {
            throw new ServiceException("结算对象不能为空");
        }
        // 3. AGENCY/PERSON 结算联动
        validateSettlement(dto.getSourceType(), dto.getProviderId(),
                dto.getSettlementPartyType(), dto.getSettlementPartyId(), dto.getEmployeeId());
        // 4. 日期合法性（零长度/倒置一律拒绝）+ 期间重叠（半开区间，create 不排除任何行）
        LocalDate startDate = dto.getStartDate();
        if (startDate == null)
        {
            throw new ServiceException("开始日期不能为空");
        }
        LocalDate endDate = dto.getEndDate();
        if (endDate != null && !endDate.isAfter(startDate))
        {
            // 0I-3：endDate == startDate 的零长度期间与 endDate < startDate 统一拒绝
            throw new ServiceException("结束日期必须晚于开始日期");
        }
        if (employmentMapper.countOverlap(companyId, dto.getEmployeeId(), startDate, endDate, null) > 0)
        {
            throw new ServiceException("该期间与既有用工关系重叠");
        }
        // 5. EMPLOYMENT 序列取号 → 落库（默认 ACTIVE）
        HrEmployment employment = new HrEmployment();
        employment.setCompanyId(companyId);
        employment.setEmployeeId(dto.getEmployeeId());
        employment.setEmploymentNo(noSequenceService.nextNo("EMPLOYMENT"));
        employment.setEmploymentType(dto.getEmploymentType());
        employment.setSourceType(dto.getSourceType());
        employment.setProviderId(dto.getProviderId());
        employment.setStartDate(startDate);
        employment.setEndDate(endDate);
        employment.setSettlementPartyType(dto.getSettlementPartyType());
        employment.setSettlementPartyId(dto.getSettlementPartyId());
        employment.setEmploymentStatus(STATUS_ACTIVE);
        // Ruling L：BIGINT 审计列显式落数字串操作人
        employment.setCreateBy(operator);
        employment.setUpdateBy(operator);
        try
        {
            employmentMapper.insert(employment);
        }
        catch (DuplicateKeyException e)
        {
            // uk_employment_no(company_id, employment_no) 唯一冲突（取号并发/序列回拨）
            throw new ServiceException("用工编号已存在，请重试");
        }
        return employment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployment update(EmploymentSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (dto.getId() == null)
        {
            throw new ServiceException("用工关系ID不能为空");
        }
        Long companyId = companyContext.getCompanyId();
        HrEmployment existing = employmentMapper.selectById(dto.getId());
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("用工关系不存在");
        }
        // 0I-2：ENDED 不可编辑（并发窗口由下方带状态条件的更新兜底）
        if (!STATUS_ACTIVE.equals(existing.getEmploymentStatus()))
        {
            throw new ServiceException("仅生效中的用工关系可编辑");
        }
        // 0I-1：跨模块调用面不以 DTO @NotNull 兜底，结算对象在联动规则前显式判空
        if (dto.getSettlementPartyId() == null)
        {
            throw new ServiceException("结算对象不能为空");
        }
        // 结算规则复验：sourceType/employeeId/providerId 沿用库值，settlement 用新入参
        if (!SETTLEMENT_TYPES.contains(dto.getSettlementPartyType()))
        {
            throw new ServiceException("结算对象类型非法（仅支持 PERSON/SUPPLIER）");
        }
        validateSettlement(existing.getSourceType(), existing.getProviderId(),
                dto.getSettlementPartyType(), dto.getSettlementPartyId(), existing.getEmployeeId());
        // 只允许改 startDate/endDate/settlement*；endDate 传 null 即清空（长期有效）
        LocalDate startDate = dto.getStartDate() == null ? existing.getStartDate() : dto.getStartDate();
        LocalDate endDate = dto.getEndDate();
        if (startDate == null)
        {
            throw new ServiceException("开始日期不能为空");
        }
        if (endDate != null && !endDate.isAfter(startDate))
        {
            // 0I-3：与 create 同口径，零长度/倒置期间统一拒绝
            throw new ServiceException("结束日期必须晚于开始日期");
        }
        // 改日期才重跑重叠校验（excludeId=自身），未改则沿用原结论
        boolean datesChanged = !Objects.equals(startDate, existing.getStartDate())
                || !Objects.equals(endDate, existing.getEndDate());
        if (datesChanged
                && employmentMapper.countOverlap(companyId, existing.getEmployeeId(),
                        startDate, endDate, existing.getId()) > 0)
        {
            throw new ServiceException("该期间与既有用工关系重叠");
        }
        // I1：稀疏 patch 条件更新。SET 仅 startDate/endDate/settlementPartyType/settlementPartyId
        // + updateBy + gmtModified；employeeId/employmentNo/employmentType/sourceType/providerId/
        // employmentStatus 等冻结列绝不进 SET，状态以 WHERE 条件守护（杜绝 ENDED→ACTIVE 回写）
        HrEmployment patch = new HrEmployment();
        patch.setId(existing.getId());
        patch.setStartDate(startDate);
        patch.setEndDate(endDate);
        patch.setSettlementPartyType(dto.getSettlementPartyType());
        patch.setSettlementPartyId(dto.getSettlementPartyId());
        patch.setUpdateBy(operator);
        patch.setGmtModified(new Date());
        int rows = employmentMapper.update(patch, Wrappers.<HrEmployment>lambdaUpdate()
                .eq(HrEmployment::getId, existing.getId())
                .eq(HrEmployment::getCompanyId, companyId)
                .eq(HrEmployment::getEmploymentStatus, STATUS_ACTIVE));
        if (rows != 1)
        {
            throw new ServiceException("仅生效中的用工关系可编辑");
        }
        // 出参以预检实体装配新值返回，免额外回查
        existing.setStartDate(startDate);
        existing.setEndDate(endDate);
        existing.setSettlementPartyType(dto.getSettlementPartyType());
        existing.setSettlementPartyId(dto.getSettlementPartyId());
        existing.setUpdateBy(operator);
        existing.setGmtModified(patch.getGmtModified());
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void endEmployment(Long employmentId, LocalDate endDate, String reason, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        HrEmployment existing = employmentId == null ? null : employmentMapper.selectById(employmentId);
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("用工关系不存在");
        }
        if (!STATUS_ACTIVE.equals(existing.getEmploymentStatus()))
        {
            throw new ServiceException("仅生效中的用工关系可结束");
        }
        if (endDate == null)
        {
            throw new ServiceException("结束日期不能为空");
        }
        // 0I-3：零长度期间（endDate == startDate）与倒置期间统一拒绝
        if (existing.getStartDate() != null && !endDate.isAfter(existing.getStartDate()))
        {
            throw new ServiceException("结束日期必须晚于开始日期");
        }
        // I1：条件更新迁移 ACTIVE → ENDED（不物理删除）。SET 仅 employmentStatus=ENDED/
        // endDate/terminationReason + updateBy + gmtModified；WHERE 携带 companyId +
        // employment_status='ACTIVE'，并发下影响行数 != 1 即拒绝，杜绝 ENDED→ACTIVE 回写
        HrEmployment patch = new HrEmployment();
        patch.setId(employmentId);
        patch.setEmploymentStatus(STATUS_ENDED);
        patch.setEndDate(endDate);
        patch.setTerminationReason(reason);
        patch.setUpdateBy(operator);
        patch.setGmtModified(new Date());
        int rows = employmentMapper.update(patch, Wrappers.<HrEmployment>lambdaUpdate()
                .eq(HrEmployment::getId, employmentId)
                .eq(HrEmployment::getCompanyId, companyId)
                .eq(HrEmployment::getEmploymentStatus, STATUS_ACTIVE));
        if (rows != 1)
        {
            throw new ServiceException("仅生效中的用工关系可结束");
        }
    }

    @Override
    public HrEmployment getActiveEmployment(Long companyId, Long employeeId, LocalDate date)
    {
        if (companyId == null || employeeId == null)
        {
            return null;
        }
        LocalDate effectiveDate = date == null ? LocalDate.now() : date;
        LambdaQueryWrapper<HrEmployment> wrapper = Wrappers.<HrEmployment>lambdaQuery()
                .eq(HrEmployment::getCompanyId, companyId)
                .eq(HrEmployment::getEmployeeId, employeeId)
                .eq(HrEmployment::getEmploymentStatus, STATUS_ACTIVE)
                .le(HrEmployment::getStartDate, effectiveDate)
                .and(w -> w.isNull(HrEmployment::getEndDate)
                        .or().gt(HrEmployment::getEndDate, effectiveDate))
                .orderByDesc(HrEmployment::getStartDate)
                .last("LIMIT 1");
        List<HrEmployment> list = employmentMapper.selectList(wrapper);
        return list.isEmpty() ? null : list.get(0);
    }

    /** E1/E2 与来源白名单：类型字符串先于任何联动规则拒绝。 */
    private static void validateWhitelists(String employmentType, String sourceType, String settlementPartyType)
    {
        if (!EMPLOYMENT_TYPES.contains(employmentType))
        {
            throw new ServiceException("用工类型非法（仅支持 LABOR_CONTRACT/SERVICE_AGREEMENT/DISPATCH/OTHER）");
        }
        if (!SOURCE_TYPES.contains(sourceType))
        {
            throw new ServiceException("用工来源非法（仅支持 DIRECT/AGENCY）");
        }
        if (!SETTLEMENT_TYPES.contains(settlementPartyType))
        {
            throw new ServiceException("结算对象类型非法（仅支持 PERSON/SUPPLIER）");
        }
    }

    /**
     * 结算联动校验：AGENCY ⇒ providerId 非空且 = settlementPartyId（与 DDL ck_employment_agency 同口径）；
     * PERSON ⇒ settlementPartyId 即员工本人（写入前强制）；SUPPLIER 的 supplier_id 准入映射校验
     * 留给计划 B（provider 服务接入），本任务不做存在性校验。
     */
    private static void validateSettlement(String sourceType, Long providerId,
            String settlementPartyType, Long settlementPartyId, Long employeeId)
    {
        if (SOURCE_AGENCY.equals(sourceType)
                && (providerId == null || !providerId.equals(settlementPartyId)))
        {
            throw new ServiceException("劳务公司用工必须指定劳务供应商");
        }
        if (SETTLEMENT_PERSON.equals(settlementPartyType)
                && !Objects.equals(settlementPartyId, employeeId))
        {
            throw new ServiceException("个人结算对象必须为员工本人");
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
