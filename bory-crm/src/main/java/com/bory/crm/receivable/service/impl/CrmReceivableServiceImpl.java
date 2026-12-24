package com.bory.crm.receivable.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.crm.common.domain.CrmAuditEntity;
import com.bory.crm.common.support.CrmCodeValidator;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;
import com.bory.crm.common.support.CrmEmployeeValidator;
import com.bory.crm.common.support.CrmNumberService;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.mapper.CrmCustomerMapper;
import com.bory.crm.receivable.constants.ReceivableConstants;
import com.bory.crm.receivable.domain.CrmCollectionFollowup;
import com.bory.crm.receivable.domain.CrmPaymentRecord;
import com.bory.crm.receivable.domain.CrmReceiptAllocationSync;
import com.bory.crm.receivable.domain.CrmReceiptSync;
import com.bory.crm.receivable.domain.CrmReceivablePlan;
import com.bory.crm.receivable.domain.CrmReceivablePlanAdjustment;
import com.bory.crm.receivable.domain.CrmReceivableSync;
import com.bory.crm.receivable.dto.CrmReceivableDtos;
import com.bory.crm.receivable.mapper.CrmCollectionFollowupMapper;
import com.bory.crm.receivable.mapper.CrmPaymentRecordMapper;
import com.bory.crm.receivable.mapper.CrmReceiptAllocationSyncMapper;
import com.bory.crm.receivable.mapper.CrmReceiptSyncMapper;
import com.bory.crm.receivable.mapper.CrmReceivablePlanAdjustmentMapper;
import com.bory.crm.receivable.mapper.CrmReceivablePlanMapper;
import com.bory.crm.receivable.mapper.CrmReceivableSyncMapper;
import com.bory.crm.receivable.service.ICrmReceivableService;
import com.bory.crm.receivable.vo.CrmCollectionFollowupVO;
import com.bory.crm.receivable.vo.CrmOverdueReceivableVO;
import com.bory.crm.receivable.vo.CrmPaymentRecordVO;
import com.bory.crm.receivable.vo.CrmReceiptAllocationSyncVO;
import com.bory.crm.receivable.vo.CrmReceiptSyncVO;
import com.bory.crm.receivable.vo.CrmReceivableAdjustmentVO;
import com.bory.crm.receivable.vo.CrmReceivableContractRefVO;
import com.bory.crm.receivable.vo.CrmReceivablePlanVO;
import com.bory.crm.receivable.vo.CrmReceivableSyncVO;

/**
 * CRM-05 应收与回款服务实现。
 *
 * <p>关键口径：</p>
 * <ul>
 *   <li>应收/回款不设独立负责人列，数据范围统一按所属合同（crm_contract）的 dept_id 判定；
 *       催收跟进的工作负责人记录在 crm_collection_followup.owner_employee_id。</li>
 *   <li>计划已生成 ERP 应收单（erp_receivable_id / erp_receivable_code 任一非空）后，
 *       禁止直接修改、发起调整、审批调整或应用调整，避免覆盖 ERP 权威数据。</li>
 *   <li>调整单状态机：DRAFT → PENDING_APPROVAL → APPROVED / REJECTED；
 *       APPROVED → APPLIED（覆盖计划金额与日期，并校验计划快照未被并发修改）。</li>
 *   <li>写入操作统一 @Transactional，保证计划行锁（SELECT ... FOR UPDATE）、
 *       调整单行锁与乐观锁版本校验在同一事务内完成。</li>
 *   <li>ERP 同步三表（应收/到账/到账分配）严格只读，服务仅提供分页查询。</li>
 * </ul>
 */
@Service
public class CrmReceivableServiceImpl implements ICrmReceivableService
{
    private static final String PLAN_STATUS_DRAFT = ReceivableConstants.PLAN_STATUS_DRAFT;
    private static final String PLAN_STATUS_ACTIVE = ReceivableConstants.PLAN_STATUS_ACTIVE;
    private static final String PLAN_STATUS_COMPLETED = ReceivableConstants.PLAN_STATUS_COMPLETED;
    private static final String PLAN_STATUS_CANCELLED = ReceivableConstants.PLAN_STATUS_CANCELLED;

    private static final String ADJUST_STATUS_PENDING_APPROVAL = ReceivableConstants.ADJUST_STATUS_PENDING_APPROVAL;
    private static final String ADJUST_STATUS_APPROVED = ReceivableConstants.ADJUST_STATUS_APPROVED;
    private static final String ADJUST_STATUS_REJECTED = ReceivableConstants.ADJUST_STATUS_REJECTED;
    private static final String ADJUST_STATUS_APPLIED = ReceivableConstants.ADJUST_STATUS_APPLIED;
    private static final String ADJUST_STATUS_CANCELLED = ReceivableConstants.ADJUST_STATUS_CANCELLED;

    private static final String PERMISSION_READ = ReceivableConstants.PERMISSION_READ;
    private static final String PERMISSION_ADJUST = ReceivableConstants.PERMISSION_ADJUST;

    private static final String RULE_RECEIVABLE_PLAN = ReceivableConstants.RULE_RECEIVABLE_PLAN;
    private static final String RULE_RECEIVABLE_ADJUSTMENT = ReceivableConstants.RULE_RECEIVABLE_ADJUSTMENT;
    private static final String RULE_PAYMENT = ReceivableConstants.RULE_PAYMENT;
    private static final String RULE_COLLECTION_FOLLOWUP = ReceivableConstants.RULE_COLLECTION_FOLLOWUP;

    private static final String DEL_FLAG_NORMAL = "0";

    private final CrmReceivablePlanMapper planMapper;
    private final CrmReceivablePlanAdjustmentMapper adjustmentMapper;
    private final CrmPaymentRecordMapper paymentMapper;
    private final CrmCollectionFollowupMapper followupMapper;
    private final CrmReceivableSyncMapper receivableSyncMapper;
    private final CrmReceiptSyncMapper receiptSyncMapper;
    private final CrmReceiptAllocationSyncMapper allocationSyncMapper;
    private final CrmCustomerMapper customerMapper;
    private final CrmCompanyContext companyContext;
    private final CrmDataScopeSupport dataScopeSupport;
    private final CrmEmployeeValidator employeeValidator;
    private final CrmNumberService numberService;

    public CrmReceivableServiceImpl(CrmReceivablePlanMapper planMapper,
            CrmReceivablePlanAdjustmentMapper adjustmentMapper, CrmPaymentRecordMapper paymentMapper,
            CrmCollectionFollowupMapper followupMapper, CrmReceivableSyncMapper receivableSyncMapper,
            CrmReceiptSyncMapper receiptSyncMapper, CrmReceiptAllocationSyncMapper allocationSyncMapper,
            CrmCustomerMapper customerMapper, CrmCompanyContext companyContext,
            CrmDataScopeSupport dataScopeSupport, CrmEmployeeValidator employeeValidator,
            CrmNumberService numberService)
    {
        this.planMapper = planMapper;
        this.adjustmentMapper = adjustmentMapper;
        this.paymentMapper = paymentMapper;
        this.followupMapper = followupMapper;
        this.receivableSyncMapper = receivableSyncMapper;
        this.receiptSyncMapper = receiptSyncMapper;
        this.allocationSyncMapper = allocationSyncMapper;
        this.customerMapper = customerMapper;
        this.companyContext = companyContext;
        this.dataScopeSupport = dataScopeSupport;
        this.employeeValidator = employeeValidator;
        this.numberService = numberService;
    }

    // ==================== 应收计划 ====================

    @Override
    public IPage<CrmReceivablePlanVO> pagePlans(Page<CrmReceivablePlan> page, CrmReceivableDtos.PlanQuery query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivableDtos.PlanQuery effective = query == null ? new CrmReceivableDtos.PlanQuery() : query;
        dataScopeSupport.applyListScope(effective, "p", PERMISSION_READ);
        IPage<CrmReceivablePlan> result = planMapper.selectPlanPage(page, effective, companyId);
        List<CrmReceivablePlan> records = recordsOf(result);
        Map<Long, String> customerNames = loadCustomerNames(
                records.stream().map(CrmReceivablePlan::getCustomerId).toList());
        Map<Long, CrmReceivableContractRefVO> contracts = loadContracts(
                records.stream().map(CrmReceivablePlan::getContractId).toList(), companyId);
        LocalDate today = LocalDate.now();
        Page<CrmReceivablePlanVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records.stream()
                .map(plan -> CrmReceivablePlanVO.from(plan, customerNames.get(plan.getCustomerId()),
                        contracts.get(plan.getContractId()), today))
                .toList());
        return voPage;
    }

    @Override
    public CrmReceivablePlanVO getPlan(Long id)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivablePlan plan = requireAccessiblePlan(id, companyId, PERMISSION_READ);
        return buildPlanVO(plan, companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmReceivablePlanVO createPlan(CrmReceivableDtos.PlanSaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("应收计划参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmReceivableContractRefVO contract = requireContract(request.contractId(), companyId);
        CrmCustomer customer = requireCustomer(request.customerId(), companyId);
        if (!Objects.equals(customer.getId(), contract.getCustomerId()))
        {
            throw new ServiceException("客户与合同所属客户不一致");
        }
        dataScopeSupport.assertAccessible(companyId, contract.getDeptId(), contract.getOwnerEmployeeId(),
                PERMISSION_ADJUST);
        CrmReceivablePlan plan = new CrmReceivablePlan();
        plan.setId(IdWorker.getId());
        plan.setCompanyId(companyId);
        plan.setPlanStatus(PLAN_STATUS_DRAFT);
        plan.setErpReceivableId(null);
        plan.setErpReceivableCode(null);
        applyPlanFields(plan, request, contract, customer.getId(), null);
        LocalDateTime now = LocalDateTime.now();
        prepareInsertAudit(plan, operatorId, now);
        plan.setVersion(1);
        plan.setPlanNo(numberService.next(RULE_RECEIVABLE_PLAN, plan.getId()));
        planMapper.insert(plan);
        return buildPlanVO(plan, companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmReceivablePlanVO updatePlan(Long id, CrmReceivableDtos.PlanSaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("应收计划参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmReceivablePlan existing = requireAccessiblePlan(id, companyId, PERMISSION_ADJUST);
        if (CrmReceivablePlanVO.isErpSynced(existing))
        {
            throw new ServiceException("应收计划已同步 ERP，不允许直接修改");
        }
        if (!PLAN_STATUS_DRAFT.equals(existing.getPlanStatus()) && !PLAN_STATUS_ACTIVE.equals(existing.getPlanStatus()))
        {
            throw new ServiceException("已完成或已取消的应收计划不允许修改");
        }
        OptimisticLockUtils.requireVersion(request.version(), "应收计划");
        if (!Objects.equals(existing.getVersion(), request.version()))
        {
            throw new ServiceException("应收计划已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
        if (!Objects.equals(existing.getContractId(), request.contractId())
                || !Objects.equals(existing.getCustomerId(), request.customerId()))
        {
            throw new ServiceException("不能修改应收计划所属合同或客户");
        }
        CrmReceivableContractRefVO contract = requireContract(existing.getContractId(), companyId);
        applyPlanFields(existing, request, contract, existing.getCustomerId(), existing.getId());
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(LocalDateTime.now());
        existing.setVersion(request.version());
        int rows = planMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "应收计划");
        return buildPlanVO(planMapper.selectById(id), companyId);
    }

    // ==================== 应收计划调整 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmReceivableAdjustmentVO createAdjustment(Long planId, CrmReceivableDtos.AdjustmentCreateRequest request,
            Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("应收计划调整参数不能为空");
        }
        if (planId == null)
        {
            throw new ServiceException("应收计划不存在");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmReceivablePlan plan = planMapper.selectForUpdate(planId, companyId);
        if (plan == null || !companyId.equals(plan.getCompanyId()))
        {
            throw new ServiceException("应收计划不存在");
        }
        CrmReceivableContractRefVO contract = requireContract(plan.getContractId(), companyId);
        dataScopeSupport.assertAccessible(companyId, contract.getDeptId(), contract.getOwnerEmployeeId(),
                PERMISSION_ADJUST);
        if (CrmReceivablePlanVO.isErpSynced(plan))
        {
            throw new ServiceException("应收计划已同步 ERP，不允许创建调整申请");
        }
        assertPlanAdjustable(plan);
        BigDecimal afterAmount = request.afterAmount();
        if (afterAmount == null || afterAmount.compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("调整后计划金额必须大于0");
        }
        LocalDate afterDate = request.afterDate();
        if (afterDate == null)
        {
            throw new ServiceException("调整后计划日期不能为空");
        }
        String adjustReason = CrmCodeValidator.requireText(request.adjustReason(), "调整原因");
        if (adjustReason.length() > 1000)
        {
            throw new ServiceException("调整原因不能超过1000个字符");
        }
        BigDecimal beforeAmount = plan.getPlanAmount();
        LocalDate beforeDate = plan.getPlanDate();
        if (beforeDate != null && beforeAmount != null && beforeAmount.compareTo(afterAmount) == 0
                && beforeDate.equals(afterDate))
        {
            throw new ServiceException("调整后金额与计划日期均未变化，无需调整");
        }
        CrmReceivablePlanAdjustment adjustment = new CrmReceivablePlanAdjustment();
        adjustment.setId(IdWorker.getId());
        adjustment.setCompanyId(companyId);
        adjustment.setReceivablePlanId(plan.getId());
        adjustment.setContractId(plan.getContractId());
        adjustment.setContractChangeId(request.contractChangeId());
        adjustment.setBeforeAmount(beforeAmount);
        adjustment.setAfterAmount(afterAmount);
        adjustment.setBeforeDate(beforeDate);
        adjustment.setAfterDate(afterDate);
        adjustment.setAdjustReason(adjustReason);
        adjustment.setAdjustStatus(ADJUST_STATUS_PENDING_APPROVAL);
        adjustment.setApprovedBy(null);
        adjustment.setApprovedAt(null);
        adjustment.setAppliedBy(null);
        adjustment.setAppliedAt(null);
        LocalDateTime now = LocalDateTime.now();
        prepareInsertAudit(adjustment, operatorId, now);
        adjustment.setVersion(1);
        adjustment.setAdjustmentNo(numberService.next(RULE_RECEIVABLE_ADJUSTMENT, adjustment.getId()));
        adjustmentMapper.insert(adjustment);
        return buildAdjustmentVO(adjustment, companyId);
    }

    @Override
    public IPage<CrmReceivableAdjustmentVO> pageAdjustments(Page<CrmReceivablePlanAdjustment> page,
            CrmReceivableDtos.AdjustmentQuery query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivableDtos.AdjustmentQuery effective = query == null ? new CrmReceivableDtos.AdjustmentQuery() : query;
        dataScopeSupport.applyListScope(effective, "a", PERMISSION_READ);
        IPage<CrmReceivablePlanAdjustment> result = adjustmentMapper.selectAdjustmentPage(page, effective, companyId);
        List<CrmReceivablePlanAdjustment> records = recordsOf(result);
        Map<Long, CrmReceivablePlan> plans = loadPlans(
                records.stream().map(CrmReceivablePlanAdjustment::getReceivablePlanId).toList());
        Map<Long, CrmReceivableContractRefVO> contracts = loadContracts(
                records.stream().map(CrmReceivablePlanAdjustment::getContractId).toList(), companyId);
        Map<Long, String> customerNames = loadCustomerNames(records.stream()
                .map(adjustment -> resolveAdjustmentCustomerId(adjustment, plans, contracts)).toList());
        Page<CrmReceivableAdjustmentVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records.stream()
                .map(adjustment -> CrmReceivableAdjustmentVO.from(adjustment,
                        plans.get(adjustment.getReceivablePlanId()), contracts.get(adjustment.getContractId()),
                        customerNames.get(resolveAdjustmentCustomerId(adjustment, plans, contracts))))
                .toList());
        return voPage;
    }

    @Override
    public CrmReceivableAdjustmentVO getAdjustment(Long id)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivablePlanAdjustment adjustment = requireAccessibleAdjustment(id, companyId, PERMISSION_READ);
        return buildAdjustmentVO(adjustment, companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmReceivableAdjustmentVO approveAdjustment(Long id, CrmReceivableDtos.AdjustmentApproveRequest request,
            Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivablePlanAdjustment existing = requireAccessibleAdjustment(id, companyId, PERMISSION_ADJUST);
        CrmReceivablePlan plan = lockPlan(existing.getReceivablePlanId(), companyId);
        CrmReceivablePlanAdjustment adjustment = adjustmentMapper.selectForUpdate(id, companyId);
        if (adjustment == null || !companyId.equals(adjustment.getCompanyId()))
        {
            throw new ServiceException("应收计划调整单不存在");
        }
        assertPendingApproval(adjustment);
        if (CrmReceivablePlanVO.isErpSynced(plan))
        {
            throw new ServiceException("应收计划已同步 ERP，不允许审批调整");
        }
        if (!isPlanAdjustable(plan))
        {
            throw new ServiceException("已完成或已取消的应收计划不允许审批调整");
        }
        Integer requestVersion = request == null ? null : request.version();
        if (requestVersion != null && !Objects.equals(adjustment.getVersion(), requestVersion))
        {
            throw new ServiceException("应收计划调整单已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
        boolean approved = request == null || request.approved() == null || Boolean.TRUE.equals(request.approved());
        LocalDateTime now = LocalDateTime.now();
        adjustment.setAdjustStatus(approved ? ADJUST_STATUS_APPROVED : ADJUST_STATUS_REJECTED);
        adjustment.setApprovedBy(operatorId);
        adjustment.setApprovedAt(now);
        adjustment.setUpdateBy(operatorId);
        adjustment.setUpdateTime(now);
        if (requestVersion != null)
        {
            adjustment.setVersion(requestVersion);
        }
        int rows = adjustmentMapper.updateById(adjustment);
        OptimisticLockUtils.checkUpdated(rows, "应收计划调整单");
        return buildAdjustmentVO(adjustmentMapper.selectById(id), companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmReceivableAdjustmentVO applyAdjustment(Long id, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivablePlanAdjustment existing = requireAccessibleAdjustment(id, companyId, PERMISSION_ADJUST);
        CrmReceivablePlan plan = lockPlan(existing.getReceivablePlanId(), companyId);
        CrmReceivablePlanAdjustment adjustment = adjustmentMapper.selectForUpdate(id, companyId);
        if (adjustment == null || !companyId.equals(adjustment.getCompanyId()))
        {
            throw new ServiceException("应收计划调整单不存在");
        }
        if (ADJUST_STATUS_APPLIED.equals(adjustment.getAdjustStatus()))
        {
            throw new ServiceException("调整单已应用，不允许重复应用");
        }
        if (!ADJUST_STATUS_APPROVED.equals(adjustment.getAdjustStatus()))
        {
            throw new ServiceException("仅已审批的调整单允许应用");
        }
        if (CrmReceivablePlanVO.isErpSynced(plan))
        {
            throw new ServiceException("应收计划已同步 ERP，禁止覆盖调整");
        }
        if (!isPlanAdjustable(plan))
        {
            throw new ServiceException("已完成或已取消的应收计划不允许应用调整");
        }
        if (!sameAmount(plan.getPlanAmount(), adjustment.getBeforeAmount())
                || !Objects.equals(plan.getPlanDate(), adjustment.getBeforeDate()))
        {
            throw new ServiceException("应收计划已发生变化，调整单不可应用，请重新发起调整", HttpStatus.CONFLICT);
        }
        LocalDateTime now = LocalDateTime.now();
        plan.setPlanAmount(adjustment.getAfterAmount());
        plan.setPlanDate(adjustment.getAfterDate());
        plan.setUpdateBy(operatorId);
        plan.setUpdateTime(now);
        int planRows = planMapper.updateById(plan);
        OptimisticLockUtils.checkUpdated(planRows, "应收计划");
        adjustment.setAdjustStatus(ADJUST_STATUS_APPLIED);
        adjustment.setAppliedBy(operatorId);
        adjustment.setAppliedAt(now);
        adjustment.setUpdateBy(operatorId);
        adjustment.setUpdateTime(now);
        int adjustmentRows = adjustmentMapper.updateById(adjustment);
        OptimisticLockUtils.checkUpdated(adjustmentRows, "应收计划调整单");
        return buildAdjustmentVO(adjustmentMapper.selectById(id), companyId);
    }

    // ==================== 客户付款申报 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmPaymentRecordVO createPayment(CrmReceivableDtos.PaymentRecordRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("付款申报参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmCustomer customer = requireAccessibleCustomer(request.customerId(), companyId);
        CrmReceivableContractRefVO contract = requireContract(request.contractId(), companyId);
        if (!Objects.equals(customer.getId(), contract.getCustomerId()))
        {
            throw new ServiceException("客户与合同所属客户不一致");
        }
        CrmReceivablePlan plan = null;
        if (request.receivablePlanId() != null)
        {
            plan = requirePlanForBusiness(request.receivablePlanId(), companyId);
            assertPlanMatchesContractAndCustomer(plan, contract.getId(), customer.getId());
            if (PLAN_STATUS_COMPLETED.equals(plan.getPlanStatus())
                    || PLAN_STATUS_CANCELLED.equals(plan.getPlanStatus()))
            {
                throw new ServiceException("已完成或已取消的应收计划不允许申报付款");
            }
        }
        if (request.paymentAmount() == null || request.paymentAmount().compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("付款金额必须大于0");
        }
        if (request.paymentDate() == null)
        {
            throw new ServiceException("付款日期不能为空");
        }
        String currencyCode = CrmCodeValidator.requireText(request.currencyCode(), "付款币种");
        validateMaxLength(currencyCode, 12, "付款币种");
        String payerName = validateMaxLength(CrmCodeValidator.trimToNull(request.payerName()), 200, "付款方名称");
        String paymentReference = validateMaxLength(CrmCodeValidator.trimToNull(request.paymentReference()), 100,
                "付款参考号");
        String paymentMethod = CrmCodeValidator.optionalAllowed(request.paymentMethod(),
                ReceivableConstants.PAYMENT_METHOD, "付款方式");
        String remarks = validateMaxLength(CrmCodeValidator.trimToNull(request.remarks()), 1000, "备注");

        CrmPaymentRecord record = new CrmPaymentRecord();
        record.setId(IdWorker.getId());
        record.setCompanyId(companyId);
        record.setCustomerId(customer.getId());
        record.setContractId(contract.getId());
        record.setReceivablePlanId(plan == null ? null : plan.getId());
        record.setPaymentDate(request.paymentDate());
        record.setPaymentAmount(request.paymentAmount());
        record.setCurrencyCode(currencyCode);
        record.setPayerName(payerName);
        record.setPaymentReference(paymentReference);
        record.setPaymentMethod(paymentMethod);
        record.setPaymentStatus(ReceivableConstants.PAYMENT_STATUS_DRAFT);
        record.setErpReceiptId(null);
        record.setVerificationRemark(null);
        record.setSubmittedBy(null);
        record.setSubmittedAt(null);
        record.setVerifiedBy(null);
        record.setVerifiedAt(null);
        record.setRemarks(remarks);
        LocalDateTime now = LocalDateTime.now();
        prepareInsertAudit(record, operatorId, now);
        record.setVersion(1);
        record.setPaymentNo(numberService.next(RULE_PAYMENT, record.getId()));
        paymentMapper.insert(record);
        return buildPaymentVO(record, companyId);
    }

    @Override
    public IPage<CrmPaymentRecordVO> pagePayments(Page<CrmPaymentRecord> page, CrmReceivableDtos.PaymentQuery query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivableDtos.PaymentQuery effective = query == null ? new CrmReceivableDtos.PaymentQuery() : query;
        dataScopeSupport.applyListScope(effective, "pay", PERMISSION_READ);
        IPage<CrmPaymentRecord> result = paymentMapper.selectPaymentPage(page, effective, companyId);
        List<CrmPaymentRecord> records = recordsOf(result);
        Map<Long, String> customerNames = loadCustomerNames(
                records.stream().map(CrmPaymentRecord::getCustomerId).toList());
        Map<Long, CrmReceivableContractRefVO> contracts = loadContracts(
                records.stream().map(CrmPaymentRecord::getContractId).toList(), companyId);
        Map<Long, CrmReceivablePlan> plans = loadPlans(
                records.stream().map(CrmPaymentRecord::getReceivablePlanId).toList());
        Page<CrmPaymentRecordVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records.stream()
                .map(record -> {
                    CrmReceivablePlan plan = record.getReceivablePlanId() == null ? null
                            : plans.get(record.getReceivablePlanId());
                    return CrmPaymentRecordVO.from(record, customerNames.get(record.getCustomerId()),
                            contracts.get(record.getContractId()), plan == null ? null : plan.getPlanNo());
                })
                .toList());
        return voPage;
    }

    // ==================== 应收催收跟进 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCollectionFollowupVO createCollectionFollowup(
            CrmReceivableDtos.CollectionFollowupCreateRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("催收跟进参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmCustomer customer = requireAccessibleCustomer(request.customerId(), companyId);
        if (request.ownerEmployeeId() == null)
        {
            throw new ServiceException("跟进负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(request.ownerEmployeeId(), "跟进负责人");
        CrmReceivableContractRefVO contract = requireContract(request.contractId(), companyId);
        if (!Objects.equals(customer.getId(), contract.getCustomerId()))
        {
            throw new ServiceException("客户与合同所属客户不一致");
        }
        CrmReceivablePlan plan = null;
        if (request.receivablePlanId() != null)
        {
            plan = requirePlanForBusiness(request.receivablePlanId(), companyId);
            assertPlanMatchesContractAndCustomer(plan, contract.getId(), customer.getId());
        }
        String followupType = CrmCodeValidator.requireAllowed(request.followupType(),
                ReceivableConstants.FOLLOWUP_TYPE, "跟进方式");
        if (request.followupAt() == null)
        {
            throw new ServiceException("跟进时间不能为空");
        }
        if (request.nextFollowupAt() != null && request.nextFollowupAt().isBefore(request.followupAt()))
        {
            throw new ServiceException("下次跟进时间不能早于本次跟进时间");
        }
        String followupResult = CrmCodeValidator.requireText(request.followupResult(), "跟进结果");
        validateMaxLength(followupResult, 2000, "跟进结果");
        String contactPerson = validateMaxLength(CrmCodeValidator.trimToNull(request.contactPerson()), 100, "联系人");
        String remarks = validateMaxLength(CrmCodeValidator.trimToNull(request.remarks()), 1000, "备注");

        CrmCollectionFollowup followup = new CrmCollectionFollowup();
        followup.setId(IdWorker.getId());
        followup.setCompanyId(companyId);
        followup.setCustomerId(customer.getId());
        followup.setContractId(contract.getId());
        followup.setReceivablePlanId(plan == null ? null : plan.getId());
        followup.setErpReceivableId(plan == null ? null : CrmCodeValidator.trimToNull(plan.getErpReceivableId()));
        followup.setOwnerEmployeeId(request.ownerEmployeeId());
        followup.setFollowupType(followupType);
        followup.setFollowupAt(request.followupAt());
        followup.setContactPerson(contactPerson);
        followup.setFollowupResult(followupResult);
        followup.setNextFollowupAt(request.nextFollowupAt());
        followup.setFollowupStatus(ReceivableConstants.FOLLOWUP_STATUS_COMPLETED);
        followup.setRemarks(remarks);
        LocalDateTime now = LocalDateTime.now();
        prepareInsertAudit(followup, operatorId, now);
        followup.setVersion(1);
        followup.setFollowupNo(numberService.next(RULE_COLLECTION_FOLLOWUP, followup.getId()));
        followupMapper.insert(followup);
        return buildFollowupVO(followup, companyId);
    }

    @Override
    public IPage<CrmCollectionFollowupVO> pageCollectionFollowups(Page<CrmCollectionFollowup> page,
            CrmReceivableDtos.CollectionFollowupQuery query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivableDtos.CollectionFollowupQuery effective = query == null
                ? new CrmReceivableDtos.CollectionFollowupQuery() : query;
        dataScopeSupport.applyListScope(effective, "f", PERMISSION_READ);
        IPage<CrmCollectionFollowup> result = followupMapper.selectFollowupPage(page, effective, companyId);
        List<CrmCollectionFollowup> records = recordsOf(result);
        Map<Long, String> customerNames = loadCustomerNames(
                records.stream().map(CrmCollectionFollowup::getCustomerId).toList());
        Map<Long, CrmReceivableContractRefVO> contracts = loadContracts(
                records.stream().map(CrmCollectionFollowup::getContractId).toList(), companyId);
        Map<Long, CrmReceivablePlan> plans = loadPlans(
                records.stream().map(CrmCollectionFollowup::getReceivablePlanId).toList());
        Page<CrmCollectionFollowupVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records.stream()
                .map(followup -> {
                    CrmReceivablePlan plan = followup.getReceivablePlanId() == null ? null
                            : plans.get(followup.getReceivablePlanId());
                    return CrmCollectionFollowupVO.from(followup, customerNames.get(followup.getCustomerId()),
                            contracts.get(followup.getContractId()), plan == null ? null : plan.getPlanNo());
                })
                .toList());
        return voPage;
    }

    // ==================== 逾期应收 ====================

    @Override
    public IPage<CrmOverdueReceivableVO> pageOverdue(Page<CrmReceivablePlan> page,
            CrmReceivableDtos.OverdueQuery query)
    {
        return pageOverdue(page, query, LocalDate.now());
    }

    IPage<CrmOverdueReceivableVO> pageOverdue(Page<CrmReceivablePlan> page, CrmReceivableDtos.OverdueQuery query,
            LocalDate today)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivableDtos.OverdueQuery effective = query == null ? new CrmReceivableDtos.OverdueQuery() : query;
        dataScopeSupport.applyListScope(effective, "p", PERMISSION_READ);
        LocalDate effectiveToday = today == null ? LocalDate.now() : today;
        IPage<CrmReceivablePlan> result = planMapper.selectOverduePage(page, effective, companyId, effectiveToday);
        List<CrmReceivablePlan> records = recordsOf(result);
        Map<Long, String> customerNames = loadCustomerNames(
                records.stream().map(CrmReceivablePlan::getCustomerId).toList());
        Map<Long, CrmReceivableContractRefVO> contracts = loadContracts(
                records.stream().map(CrmReceivablePlan::getContractId).toList(), companyId);
        Page<CrmOverdueReceivableVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records.stream()
                .map(plan -> CrmOverdueReceivableVO.from(plan, customerNames.get(plan.getCustomerId()),
                        contracts.get(plan.getContractId()), effectiveToday))
                .toList());
        return voPage;
    }

    // ==================== ERP 同步快照（只读） ====================

    @Override
    public IPage<CrmReceivableSyncVO> pageReceivables(Page<CrmReceivableSync> page,
            CrmReceivableDtos.ReceivableSyncQuery query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivableDtos.ReceivableSyncQuery effective = query == null
                ? new CrmReceivableDtos.ReceivableSyncQuery() : query;
        dataScopeSupport.applyListScope(effective, "s", PERMISSION_READ);
        IPage<CrmReceivableSync> result = receivableSyncMapper.selectSyncPage(page, effective, companyId);
        List<CrmReceivableSync> records = recordsOf(result);
        Map<Long, String> customerNames = loadCustomerNames(
                records.stream().map(CrmReceivableSync::getCustomerId).toList());
        Map<Long, CrmReceivableContractRefVO> contracts = loadContracts(
                records.stream().map(CrmReceivableSync::getContractId).toList(), companyId);
        Page<CrmReceivableSyncVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records.stream()
                .map(sync -> CrmReceivableSyncVO.from(sync, customerNames.get(sync.getCustomerId()),
                        contracts.get(sync.getContractId())))
                .toList());
        return voPage;
    }

    @Override
    public IPage<CrmReceiptSyncVO> pageReceipts(Page<CrmReceiptSync> page,
            CrmReceivableDtos.ReceiptSyncQuery query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivableDtos.ReceiptSyncQuery effective = query == null ? new CrmReceivableDtos.ReceiptSyncQuery() : query;
        dataScopeSupport.applyListScope(effective, "s", PERMISSION_READ);
        IPage<CrmReceiptSync> result = receiptSyncMapper.selectReceiptPage(page, effective, companyId);
        List<CrmReceiptSync> records = recordsOf(result);
        Map<Long, String> customerNames = loadCustomerNames(
                records.stream().map(CrmReceiptSync::getCustomerId).toList());
        Map<Long, CrmReceivableContractRefVO> contracts = loadContracts(
                records.stream().map(CrmReceiptSync::getContractId).toList(), companyId);
        Page<CrmReceiptSyncVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records.stream()
                .map(sync -> CrmReceiptSyncVO.from(sync, customerNames.get(sync.getCustomerId()),
                        contracts.get(sync.getContractId())))
                .toList());
        return voPage;
    }

    @Override
    public IPage<CrmReceiptAllocationSyncVO> pageAllocations(Page<CrmReceiptAllocationSync> page,
            CrmReceivableDtos.ReceiptAllocationSyncQuery query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmReceivableDtos.ReceiptAllocationSyncQuery effective = query == null
                ? new CrmReceivableDtos.ReceiptAllocationSyncQuery() : query;
        dataScopeSupport.applyListScope(effective, "s", PERMISSION_READ);
        IPage<CrmReceiptAllocationSync> result = allocationSyncMapper.selectAllocationPage(page, effective, companyId);
        List<CrmReceiptAllocationSync> records = recordsOf(result);
        Map<Long, String> customerNames = loadCustomerNames(
                records.stream().map(CrmReceiptAllocationSync::getCustomerId).toList());
        Page<CrmReceiptAllocationSyncVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records.stream()
                .map(sync -> CrmReceiptAllocationSyncVO.from(sync, customerNames.get(sync.getCustomerId())))
                .toList());
        return voPage;
    }

    // ==================== 内部校验 ====================

    private CrmReceivablePlan requireAccessiblePlan(Long id, Long companyId, String permission)
    {
        if (id == null)
        {
            throw new ServiceException("应收计划不存在");
        }
        CrmReceivablePlan plan = planMapper.selectById(id);
        if (plan == null || !companyId.equals(plan.getCompanyId()))
        {
            throw new ServiceException("应收计划不存在");
        }
        CrmReceivableContractRefVO contract = requireContract(plan.getContractId(), companyId);
        dataScopeSupport.assertAccessible(companyId, contract.getDeptId(), contract.getOwnerEmployeeId(), permission);
        return plan;
    }

    private CrmReceivablePlan lockPlan(Long planId, Long companyId)
    {
        if (planId == null)
        {
            throw new ServiceException("应收计划不存在");
        }
        CrmReceivablePlan plan = planMapper.selectForUpdate(planId, companyId);
        if (plan == null || !companyId.equals(plan.getCompanyId()))
        {
            throw new ServiceException("应收计划不存在");
        }
        return plan;
    }

    private CrmReceivablePlan requirePlanForBusiness(Long planId, Long companyId)
    {
        if (planId == null)
        {
            throw new ServiceException("应收计划不存在");
        }
        CrmReceivablePlan plan = planMapper.selectById(planId);
        if (plan == null || !companyId.equals(plan.getCompanyId()))
        {
            throw new ServiceException("应收计划不存在");
        }
        return plan;
    }

    private CrmReceivablePlanAdjustment requireAccessibleAdjustment(Long id, Long companyId, String permission)
    {
        if (id == null)
        {
            throw new ServiceException("应收计划调整单不存在");
        }
        CrmReceivablePlanAdjustment adjustment = adjustmentMapper.selectById(id);
        if (adjustment == null || !companyId.equals(adjustment.getCompanyId()))
        {
            throw new ServiceException("应收计划调整单不存在");
        }
        CrmReceivableContractRefVO contract = requireContract(adjustment.getContractId(), companyId);
        dataScopeSupport.assertAccessible(companyId, contract.getDeptId(), contract.getOwnerEmployeeId(), permission);
        return adjustment;
    }

    private CrmCustomer requireCustomer(Long customerId, Long companyId)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户不能为空");
        }
        CrmCustomer customer = customerMapper.selectById(customerId);
        if (customer == null || !companyId.equals(customer.getCompanyId()))
        {
            throw new ServiceException("客户不存在或不属于当前公司");
        }
        return customer;
    }

    private CrmCustomer requireAccessibleCustomer(Long customerId, Long companyId)
    {
        CrmCustomer customer = requireCustomer(customerId, companyId);
        dataScopeSupport.assertAccessible(companyId, customer.getDeptId(), customer.getOwnerEmployeeId(),
                PERMISSION_READ);
        return customer;
    }

    private CrmReceivableContractRefVO requireContract(Long contractId, Long companyId)
    {
        if (contractId == null)
        {
            throw new ServiceException("合同不存在或不属于当前公司");
        }
        CrmReceivableContractRefVO contract = planMapper.selectContract(contractId, companyId);
        if (contract == null || !companyId.equals(contract.getCompanyId()))
        {
            throw new ServiceException("合同不存在或不属于当前公司");
        }
        return contract;
    }

    private void assertPlanMatchesContractAndCustomer(CrmReceivablePlan plan, Long contractId, Long customerId)
    {
        if (!Objects.equals(plan.getContractId(), contractId) || !Objects.equals(plan.getCustomerId(), customerId))
        {
            throw new ServiceException("应收计划与合同或客户不一致");
        }
    }

    private boolean isPlanAdjustable(CrmReceivablePlan plan)
    {
        return PLAN_STATUS_DRAFT.equals(plan.getPlanStatus()) || PLAN_STATUS_ACTIVE.equals(plan.getPlanStatus());
    }

    private void assertPlanAdjustable(CrmReceivablePlan plan)
    {
        if (!isPlanAdjustable(plan))
        {
            throw new ServiceException("已完成或已取消的应收计划不允许调整");
        }
    }

    private void assertPendingApproval(CrmReceivablePlanAdjustment adjustment)
    {
        String status = adjustment.getAdjustStatus();
        if (ADJUST_STATUS_PENDING_APPROVAL.equals(status))
        {
            return;
        }
        if (ADJUST_STATUS_APPROVED.equals(status))
        {
            throw new ServiceException("调整单已审批，不允许重复审批");
        }
        if (ADJUST_STATUS_REJECTED.equals(status))
        {
            throw new ServiceException("调整单已驳回，不允许再次审批");
        }
        if (ADJUST_STATUS_APPLIED.equals(status))
        {
            throw new ServiceException("调整单已应用，不允许再审批");
        }
        if (ADJUST_STATUS_CANCELLED.equals(status))
        {
            throw new ServiceException("调整单已取消，不允许审批");
        }
        throw new ServiceException("当前调整单状态不允许审批");
    }

    private boolean sameAmount(BigDecimal left, BigDecimal right)
    {
        if (left == null || right == null)
        {
            return left == right;
        }
        return left.compareTo(right) == 0;
    }

    private void applyPlanFields(CrmReceivablePlan plan, CrmReceivableDtos.PlanSaveRequest request,
            CrmReceivableContractRefVO contract, Long customerId, Long excludeId)
    {
        Integer installmentNo = request.installmentNo();
        if (installmentNo == null || installmentNo < 1)
        {
            throw new ServiceException("分期期次必须大于0");
        }
        String installmentName = CrmCodeValidator.requireText(request.installmentName(), "分期名称");
        validateMaxLength(installmentName, 100, "分期名称");
        String paymentCondition = validateMaxLength(CrmCodeValidator.trimToNull(request.paymentCondition()), 500,
                "付款条件");
        BigDecimal planRatio = request.planRatio();
        if (planRatio != null && (planRatio.compareTo(BigDecimal.ZERO) <= 0
                || planRatio.compareTo(BigDecimal.ONE) > 0))
        {
            throw new ServiceException("计划付款比例必须大于0且不超过1");
        }
        String currencyCode = CrmCodeValidator.requireText(request.currencyCode(), "币种");
        validateMaxLength(currencyCode, 12, "币种");
        BigDecimal planAmount = request.planAmount();
        if (planAmount == null || planAmount.compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("计划应收金额必须大于0");
        }
        if (request.planDate() == null)
        {
            throw new ServiceException("计划应收日期不能为空");
        }
        String remarks = validateMaxLength(CrmCodeValidator.trimToNull(request.remarks()), 1000, "备注");
        if (planMapper.countByContractInstallment(contract.getId(), installmentNo, excludeId) > 0)
        {
            throw new ServiceException("该合同期次已存在");
        }
        plan.setCustomerId(customerId);
        plan.setContractId(contract.getId());
        plan.setContractChangeId(request.contractChangeId());
        plan.setInstallmentNo(installmentNo);
        plan.setInstallmentName(installmentName);
        plan.setPaymentCondition(paymentCondition);
        plan.setPlanRatio(planRatio);
        plan.setCurrencyCode(currencyCode);
        plan.setPlanAmount(planAmount);
        plan.setPlanDate(request.planDate());
        plan.setRemarks(remarks);
    }

    private String validateMaxLength(String value, int maxLength, String label)
    {
        if (value != null && value.length() > maxLength)
        {
            throw new ServiceException(label + "不能超过" + maxLength + "个字符");
        }
        return value;
    }

    private void prepareInsertAudit(CrmAuditEntity entity, Long operatorId, LocalDateTime now)
    {
        entity.setCreateBy(operatorId);
        entity.setCreateTime(now);
        entity.setUpdateBy(operatorId);
        entity.setUpdateTime(now);
        entity.setDelFlag(DEL_FLAG_NORMAL);
    }

    // ==================== 回填与转换 ====================

    private <T> List<T> recordsOf(IPage<T> page)
    {
        List<T> records = page == null ? null : page.getRecords();
        return records == null ? List.of() : records;
    }

    private String loadCustomerName(Long customerId)
    {
        if (customerId == null)
        {
            return null;
        }
        CrmCustomer customer = customerMapper.selectById(customerId);
        return customer == null ? null : customer.getCustomerName();
    }

    private Map<Long, String> loadCustomerNames(Collection<Long> customerIds)
    {
        Map<Long, String> names = new HashMap<>();
        Set<Long> distinct = customerIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (distinct.isEmpty())
        {
            return names;
        }
        List<CrmCustomer> customers = customerMapper.selectBatchIds(distinct);
        if (customers != null)
        {
            for (CrmCustomer customer : customers)
            {
                names.put(customer.getId(), customer.getCustomerName());
            }
        }
        return names;
    }

    private Map<Long, CrmReceivableContractRefVO> loadContracts(Collection<Long> contractIds, Long companyId)
    {
        Map<Long, CrmReceivableContractRefVO> contracts = new HashMap<>();
        Set<Long> distinct = contractIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (distinct.isEmpty())
        {
            return contracts;
        }
        List<CrmReceivableContractRefVO> rows = planMapper.selectContractsByIds(distinct, companyId);
        if (rows != null)
        {
            for (CrmReceivableContractRefVO row : rows)
            {
                contracts.put(row.getId(), row);
            }
        }
        return contracts;
    }

    private Map<Long, CrmReceivablePlan> loadPlans(Collection<Long> planIds)
    {
        Map<Long, CrmReceivablePlan> plans = new HashMap<>();
        Set<Long> distinct = planIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (distinct.isEmpty())
        {
            return plans;
        }
        List<CrmReceivablePlan> rows = planMapper.selectBatchIds(distinct);
        if (rows != null)
        {
            for (CrmReceivablePlan row : rows)
            {
                plans.put(row.getId(), row);
            }
        }
        return plans;
    }

    private Long resolveAdjustmentCustomerId(CrmReceivablePlanAdjustment adjustment,
            Map<Long, CrmReceivablePlan> plans, Map<Long, CrmReceivableContractRefVO> contracts)
    {
        CrmReceivablePlan plan = adjustment.getReceivablePlanId() == null ? null
                : plans.get(adjustment.getReceivablePlanId());
        if (plan != null && plan.getCustomerId() != null)
        {
            return plan.getCustomerId();
        }
        CrmReceivableContractRefVO contract = adjustment.getContractId() == null ? null
                : contracts.get(adjustment.getContractId());
        return contract == null ? null : contract.getCustomerId();
    }

    private CrmReceivablePlanVO buildPlanVO(CrmReceivablePlan plan, Long companyId)
    {
        if (plan == null)
        {
            return null;
        }
        String customerName = loadCustomerName(plan.getCustomerId());
        CrmReceivableContractRefVO contract = plan.getContractId() == null ? null
                : planMapper.selectContract(plan.getContractId(), companyId);
        return CrmReceivablePlanVO.from(plan, customerName, contract);
    }

    private CrmReceivableAdjustmentVO buildAdjustmentVO(CrmReceivablePlanAdjustment adjustment, Long companyId)
    {
        if (adjustment == null)
        {
            return null;
        }
        CrmReceivablePlan plan = adjustment.getReceivablePlanId() == null ? null
                : planMapper.selectById(adjustment.getReceivablePlanId());
        CrmReceivableContractRefVO contract = adjustment.getContractId() == null ? null
                : planMapper.selectContract(adjustment.getContractId(), companyId);
        Long customerId = plan != null ? plan.getCustomerId()
                : (contract != null ? contract.getCustomerId() : null);
        String customerName = loadCustomerName(customerId);
        return CrmReceivableAdjustmentVO.from(adjustment, plan, contract, customerName);
    }

    private CrmPaymentRecordVO buildPaymentVO(CrmPaymentRecord record, Long companyId)
    {
        if (record == null)
        {
            return null;
        }
        String customerName = loadCustomerName(record.getCustomerId());
        CrmReceivableContractRefVO contract = record.getContractId() == null ? null
                : planMapper.selectContract(record.getContractId(), companyId);
        String planNo = null;
        if (record.getReceivablePlanId() != null)
        {
            CrmReceivablePlan plan = planMapper.selectById(record.getReceivablePlanId());
            planNo = plan == null ? null : plan.getPlanNo();
        }
        return CrmPaymentRecordVO.from(record, customerName, contract, planNo);
    }

    private CrmCollectionFollowupVO buildFollowupVO(CrmCollectionFollowup followup, Long companyId)
    {
        if (followup == null)
        {
            return null;
        }
        String customerName = loadCustomerName(followup.getCustomerId());
        CrmReceivableContractRefVO contract = followup.getContractId() == null ? null
                : planMapper.selectContract(followup.getContractId(), companyId);
        String planNo = null;
        if (followup.getReceivablePlanId() != null)
        {
            CrmReceivablePlan plan = planMapper.selectById(followup.getReceivablePlanId());
            planNo = plan == null ? null : plan.getPlanNo();
        }
        return CrmCollectionFollowupVO.from(followup, customerName, contract, planNo);
    }
}
