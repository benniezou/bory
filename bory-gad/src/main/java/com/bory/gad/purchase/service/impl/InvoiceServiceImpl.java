package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.domain.InvoiceRegister;
import com.bory.gad.purchase.domain.MonthClose;
import com.bory.gad.purchase.domain.PurchaseExecution;
import com.bory.gad.purchase.domain.Requisition;
import com.bory.gad.purchase.dto.InvoiceQuery;
import com.bory.gad.purchase.dto.InvoiceUpsertRequest;
import com.bory.gad.purchase.mapper.InvoiceRegisterMapper;
import com.bory.gad.purchase.mapper.MonthCloseMapper;
import com.bory.gad.purchase.mapper.PurchaseExecutionMapper;
import com.bory.gad.purchase.mapper.RequisitionMapper;
import com.bory.gad.purchase.mapper.SupplyUserMapper;
import com.bory.gad.purchase.service.InvoiceService;
import com.bory.gad.purchase.support.LedgerRules;
import com.bory.gad.purchase.vo.InvoiceRegisterVO;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 发票登记实现（GAD-02.1.8 §7 / M8）。
 *
 * <p>去重键 (supplier_id, invoice_no, invoice_date)：精确命中拒绝并提示已有发票；
 * 同票号不同开票日允许登记但置 {@code is_duplicate} 指向原记录，交人工确认（AC8-E05 不覆盖）。
 * 与台账口径冲突（执行单未确认、供应商/币种不一致、超开、期间已结账）一律拒绝；
 * 更正/作废同事务写状态日志与审核留痕。金额全程 BigDecimal，出参字符串小数。
 */
@Service
public class InvoiceServiceImpl implements InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceServiceImpl.class);

    private static final String BIZ = LedgerRules.BIZ_INVOICE;

    private static final String LABEL = "发票登记";

    /** 发票登记的业务态（表无 status 列，日志用固定态名，保证前后值可读）。 */
    private static final String STATE_REGISTERED = "REGISTERED";

    private static final String STATE_CORRECTED = "CORRECTED";

    private static final String STATE_DELETED = "DELETED";

    private static final int PAGE_MAX_SIZE = 200;

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private final InvoiceRegisterMapper invoiceMapper;

    private final PurchaseExecutionMapper executionMapper;

    private final RequisitionMapper requisitionMapper;

    private final MonthCloseMapper monthCloseMapper;

    private final SupplyUserMapper userMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final AuditTrail auditTrail;

    public InvoiceServiceImpl(InvoiceRegisterMapper invoiceMapper, PurchaseExecutionMapper executionMapper,
                              RequisitionMapper requisitionMapper, MonthCloseMapper monthCloseMapper,
                              SupplyUserMapper userMapper, CompanyScopeResolver companyScopeResolver,
                              IdempotencyGuard idempotencyGuard, AuditTrail auditTrail) {
        this.invoiceMapper = invoiceMapper;
        this.executionMapper = executionMapper;
        this.requisitionMapper = requisitionMapper;
        this.monthCloseMapper = monthCloseMapper;
        this.userMapper = userMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.auditTrail = auditTrail;
    }
    // ------------------------------------------------------------ 查询

    @Override
    public com.baomidou.mybatisplus.core.metadata.IPage<InvoiceRegisterVO> page(InvoiceQuery query) {
        if (query == null || query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        assertReadable(query.getCompanyId());
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LocalDate start = null;
        LocalDate end = null;
        if (StringUtils.hasText(query.getPeriodKey())) {
            String period = LedgerRules.requirePeriodKey(query.getPeriodKey().trim());
            start = LocalDate.of(Integer.parseInt(period.substring(0, 4)),
                    Integer.parseInt(period.substring(4)), 1);
            end = start.plusMonths(1).minusDays(1);
        } else {
            start = parseDate(query.getStartDate(), "起始日期");
            end = parseDate(query.getEndDate(), "结束日期");
            if (start != null && end != null && start.isAfter(end)) {
                throw new ServiceException("起始日期不能晚于结束日期");
            }
        }
        LambdaQueryWrapper<InvoiceRegister> wrapper = Wrappers.<InvoiceRegister>lambdaQuery()
                .eq(InvoiceRegister::getCompanyId, query.getCompanyId())
                .eq(query.getSupplierId() != null, InvoiceRegister::getSupplierId, query.getSupplierId())
                .ge(start != null, InvoiceRegister::getInvoiceDate, start)
                .le(end != null, InvoiceRegister::getInvoiceDate, end)
                .eq(StringUtils.hasText(query.getRegisterChannel()),
                        InvoiceRegister::getRegisterChannel, trim(query.getRegisterChannel()))
                .eq(Integer.valueOf(1).equals(query.getDuplicateOnly()),
                        InvoiceRegister::getIsDuplicate, 1);
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(InvoiceRegister::getInvoiceNo, keyword)
                    .or().like(InvoiceRegister::getSupplierNameSnapshot, keyword));
        }
        wrapper.orderByDesc(InvoiceRegister::getInvoiceDate).orderByDesc(InvoiceRegister::getId);
        com.baomidou.mybatisplus.core.metadata.IPage<InvoiceRegister> source =
                invoiceMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Set<String> settled = new HashSet<>(monthCloseMapper.selectSettledPeriods(query.getCompanyId()));
        com.baomidou.mybatisplus.core.metadata.IPage<InvoiceRegisterVO> result =
                source.convert(entity -> toVO(entity, settled));
        fillAux(result.getRecords());
        return result;
    }

    @Override
    public InvoiceRegisterVO detail(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或发票ID");
        }
        assertReadable(companyId);
        InvoiceRegisterVO vo = toVO(require(companyId, id),
                new HashSet<>(monthCloseMapper.selectSettledPeriods(companyId)));
        fillAux(Collections.singletonList(vo));
        return vo;
    }

    // ------------------------------------------------------------ 写侧

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String register(InvoiceUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        InvoiceRegister draft = validateAndBuild(request, companyId, null);
        String fingerprint = fingerprint("REGISTER", companyId, null, draft, request.getVersion());
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        assertPeriodOpen(companyId, draft.getInvoiceDate(), null);
        assertNoExactDuplicate(companyId, draft, null);
        flagSuspectedDuplicate(draft, companyId, null);
        linkAndAmountGuard(draft, companyId, null);
        LocalDateTime now = LocalDateTime.now();
        draft.setRegisterChannel(LedgerRules.CHANNEL_MANUAL);
        draft.setVersionNo(0);
        draft.setDelFlag("0");
        draft.setIsDuplicate(draft.getIsDuplicate() == null ? 0 : draft.getIsDuplicate());
        draft.setCreatedBy(operator.getOperatorId());
        draft.setCreatedAt(now);
        draft.setUpdatedBy(operator.getOperatorId());
        draft.setUpdatedAt(now);
        Long id;
        try {
            invoiceMapper.insert(draft);
            id = draft.getId();
        } catch (DuplicateKeyException ex) {
            InvoiceRegister winner = invoiceMapper.selectByDedupeKey(companyId, draft.getSupplierId(),
                    draft.getInvoiceNo(), draft.getInvoiceDate());
            throw new ServiceException("该发票已登记" + (winner == null ? "（唯一约束冲突，请刷新后核对）"
                    : "：发票号 " + winner.getInvoiceNo() + "，开票日期 " + DATE.format(winner.getInvoiceDate())
                            + "，登记人 ID " + winner.getCreatedBy() + "，请勿重复登记"));
        }
        auditTrail.logStatus(companyId, LedgerRules.LOG_INVOICE, id, StatusLog.DIM_BUSINESS,
                null, STATE_REGISTERED, LedgerRules.ACTION_REGISTER, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, id, companyId, operator.getOperatorId());
        return String.valueOf(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(InvoiceUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        InvoiceRegister current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        if (!LedgerRules.CHANNEL_MANUAL.equals(current.getRegisterChannel())) {
            throw new ServiceException("财务同步渠道（FMS_SYNC）的发票由财务侧维护，GAD 不直接更正；"
                    + "如金额有误请登记对账差异处理（02.1.8 §6）");
        }
        InvoiceRegister draft = validateAndBuild(request, companyId, current);
        String fingerprint = fingerprint("UPDATE", companyId, current.getId(), draft, request.getVersion());
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        boolean noChanged = !Objects.equals(current.getInvoiceNo(), draft.getInvoiceNo());
        boolean dateChanged = !Objects.equals(current.getInvoiceDate(), draft.getInvoiceDate());
        // 票号/开票日是发票身份字段：更正必须写明原因（接口注释冻结口径）
        if ((noChanged || dateChanged) && !StringUtils.hasText(request.getRemark())) {
            throw new ServiceException("修改发票号或开票日期必须填写更正说明");
        }
        assertPeriodOpen(companyId, current.getInvoiceDate(), draft.getInvoiceDate());
        assertNoExactDuplicate(companyId, draft, current.getId());
        flagSuspectedDuplicate(draft, companyId, current.getId());
        linkAndAmountGuard(draft, companyId, current);
        LocalDateTime now = LocalDateTime.now();
        // 显式列集 UPDATE：更正允许清空税额/引用/附件，且必须带 company_id + version CAS 谓词
        int rows = invoiceMapper.update(null, Wrappers.<InvoiceRegister>lambdaUpdate()
                .eq(InvoiceRegister::getId, current.getId())
                .eq(InvoiceRegister::getCompanyId, companyId)
                .eq(InvoiceRegister::getVersionNo, request.getVersion())
                .set(InvoiceRegister::getSupplierId, draft.getSupplierId())
                .set(InvoiceRegister::getSupplierNameSnapshot, draft.getSupplierNameSnapshot())
                .set(InvoiceRegister::getInvoiceNo, draft.getInvoiceNo())
                .set(InvoiceRegister::getInvoiceCode, draft.getInvoiceCode())
                .set(InvoiceRegister::getInvoiceDate, draft.getInvoiceDate())
                .set(InvoiceRegister::getInvoiceType, draft.getInvoiceType())
                .set(InvoiceRegister::getAmount, draft.getAmount())
                .set(InvoiceRegister::getTaxAmount, draft.getTaxAmount())
                .set(InvoiceRegister::getTaxRate, draft.getTaxRate())
                .set(InvoiceRegister::getCurrencyCode, draft.getCurrencyCode())
                .set(InvoiceRegister::getExecutionRefs, draft.getExecutionRefs())
                .set(InvoiceRegister::getRequestRefs, draft.getRequestRefs())
                .set(InvoiceRegister::getAttachmentRefs, draft.getAttachmentRefs())
                .set(InvoiceRegister::getIsDuplicate, draft.getIsDuplicate())
                .set(InvoiceRegister::getDuplicateOfId, draft.getDuplicateOfId())
                .set(InvoiceRegister::getRemark, draft.getRemark())
                .set(InvoiceRegister::getVersionNo, ValueFormats.nextVersion(request.getVersion()))
                .set(InvoiceRegister::getUpdatedBy, operator.getOperatorId())
                .set(InvoiceRegister::getUpdatedAt, now));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (noChanged || dateChanged) {
            auditTrail.logStatus(companyId, LedgerRules.LOG_INVOICE, current.getId(), StatusLog.DIM_BUSINESS,
                    invoiceKey(current), invoiceKey(draft), STATE_CORRECTED, operator, draft.getRemark());
        }
        auditTrail.logReview(companyId, LedgerRules.LOG_INVOICE, current.getId(), draft.getInvoiceNo(),
                STATE_CORRECTED, invoiceKey(current), invoiceKey(draft), operator,
                requireTextOptional(draft.getRemark()), changeTypes(current, draft));
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(), companyId, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long companyId, Long id, Integer version, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        InvoiceRegister current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        String fingerprint = RequestFingerprint.of(java.util.Arrays.asList(BIZ, "REMOVE", str(companyId),
                str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (!LedgerRules.CHANNEL_MANUAL.equals(current.getRegisterChannel())) {
            throw new ServiceException("仅手工登记的发票可作废；财务同步进来的发票请走财务侧红冲");
        }
        assertPeriodOpen(companyId, current.getInvoiceDate(), null);
        // 逻辑删除走 @TableLogic（del_flag=2），唯一键含 del_flag，作废后同票可重新登记
        int rows = invoiceMapper.deleteById(current.getId());
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, LedgerRules.LOG_INVOICE, id, StatusLog.DIM_BUSINESS,
                STATE_REGISTERED, STATE_DELETED, LedgerRules.ACTION_REMOVE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, id, companyId, operator.getOperatorId());
    }
    // ------------------------------------------------------------ 校验与装配

    /** 校验入参并装配成实体草稿（不落库）；current 非空表示更正场景。 */
    private InvoiceRegister validateAndBuild(InvoiceUpsertRequest request, Long companyId,
                                             InvoiceRegister current) {
        if (request.getSupplierId() == null) {
            throw new ServiceException("请选择开票供应商");
        }
        String supplierName = executionMapper.selectSupplierName(request.getSupplierId());
        if (!StringUtils.hasText(supplierName)) {
            throw new ServiceException("供应商不存在或已删除，无法登记发票");
        }
        InvoiceRegister draft = new InvoiceRegister();
        draft.setSupplierId(request.getSupplierId());
        draft.setSupplierNameSnapshot(cut(supplierName, 200));
        draft.setInvoiceNo(ValueFormats.requireText(request.getInvoiceNo(), "发票号码", 64));
        draft.setInvoiceCode(ValueFormats.trimToNull(request.getInvoiceCode(), 64, "发票代码"));
        if (request.getInvoiceDate() == null) {
            throw new ServiceException("开票日期不能为空");
        }
        draft.setInvoiceDate(request.getInvoiceDate());
        String type = StringUtils.hasText(request.getInvoiceType())
                ? request.getInvoiceType().trim() : "VAT_SPECIAL";
        if (!LedgerRules.INVOICE_TYPES.contains(type)) {
            throw new ServiceException("发票类型仅支持 VAT_SPECIAL/VAT_COMMON/OTHER");
        }
        draft.setInvoiceType(type);
        draft.setAmount(ValueFormats.requirePositive(request.getAmount(), "价税合计"));
        draft.setTaxAmount(ValueFormats.requireNotNegative(request.getTaxAmount(), "税额"));
        draft.setTaxRate(ValueFormats.requireNotNegative(request.getTaxRate(), "税率"));
        if (draft.getTaxRate() != null && draft.getTaxRate().compareTo(new BigDecimal("100")) > 0) {
            throw new ServiceException("税率按百分比填写，取值范围 0~100");
        }
        String currency = StringUtils.hasText(request.getCurrencyCode())
                ? request.getCurrencyCode().trim().toUpperCase() : "CNY";
        if (currency.length() != 3) {
            throw new ServiceException("币种需为 3 位 ISO 代码");
        }
        draft.setCurrencyCode(currency);
        draft.setExecutionRefs(toJson(request.getExecutionIds()));
        draft.setRequestRefs(toJson(request.getRequestIds()));
        draft.setAttachmentRefs(toJsonStrings(request.getAttachmentRefs()));
        draft.setRemark(ValueFormats.trimToNull(request.getRemark(), 500, "备注"));
        if (current == null) {
            draft.setCompanyId(companyId);
        }
        return draft;
    }

    /** 期间闸：已结账期间（PROVISIONAL/FINAL 批次存在）禁止登记/更正/作废（AC8-E04）。 */
    private void assertPeriodOpen(Long companyId, LocalDate oldDate, LocalDate newDate) {
        checkPeriodOpen(companyId, oldDate);
        checkPeriodOpen(companyId, newDate);
    }

    private void checkPeriodOpen(Long companyId, LocalDate date) {
        if (date == null) {
            return;
        }
        String period = String.format("%04d%02d", date.getYear(), date.getMonthValue());
        MonthClose batch = monthCloseMapper.selectActiveBatch(companyId, period);
        if (batch != null) {
            throw new ServiceException("开票日期所属期间 " + period + " 已结账（批次 " + batch.getCloseNo()
                    + "），不允许新增、更正或作废发票；请在后续期间处理或走月结差异流程");
        }
    }

    /** 去重键精确命中：拒绝并给可读提示（接口冻结口径，覆盖文档「标重不拒」写法）。 */
    private void assertNoExactDuplicate(Long companyId, InvoiceRegister draft, Long excludeId) {
        InvoiceRegister hit = invoiceMapper.selectByDedupeKey(companyId, draft.getSupplierId(),
                draft.getInvoiceNo(), draft.getInvoiceDate());
        if (hit != null && !hit.getId().equals(excludeId)) {
            throw new ServiceException("该供应商同票号同开票日期的发票已登记（记录 ID " + hit.getId()
                    + "，票号 " + hit.getInvoiceNo() + "，金额 " + dec(hit.getAmount())
                    + " " + hit.getCurrencyCode() + "），请勿重复登记；如需改内容请对原记录做更正");
        }
    }

    /** 同票号不同开票日：允许登记，置 is_duplicate 指向原记录，交人工确认（M8 / AC8-E05）。 */
    private void flagSuspectedDuplicate(InvoiceRegister draft, Long companyId, Long excludeId) {
        List<InvoiceRegister> candidates = invoiceMapper.selectSameInvoiceNo(companyId, draft.getSupplierId(),
                draft.getInvoiceNo(), draft.getInvoiceDate());
        InvoiceRegister original = null;
        for (InvoiceRegister candidate : candidates) {
            if (!candidate.getId().equals(excludeId)) {
                original = candidate;
                break;
            }
        }
        if (original == null) {
            draft.setIsDuplicate(0);
            draft.setDuplicateOfId(null);
            return;
        }
        draft.setIsDuplicate(1);
        draft.setDuplicateOfId(original.getId());
    }

    /**
     * 与台账（v_gad_purchase_ledger 底表口径）的关联校验：
     * 执行单必须存在且已确认、供应商与币种一致、累计票额不得超过执行净额（超开即口径冲突）。
     */
    private void linkAndAmountGuard(InvoiceRegister draft, Long companyId, InvoiceRegister current) {
        List<Long> requestIds = LedgerQueryServiceImpl.parseIds(draft.getRequestRefs());
        for (Long requestId : requestIds) {
            long exists = requisitionMapper.selectCount(Wrappers.<Requisition>lambdaQuery()
                    .eq(Requisition::getId, requestId)
                    .eq(Requisition::getCompanyId, companyId));
            if (exists <= 0L) {
                throw new ServiceException("关联请购单不存在或无权访问：" + requestId);
            }
        }
        List<Long> executionIds = LedgerQueryServiceImpl.parseIds(draft.getExecutionRefs());
        if (executionIds.isEmpty()) {
            return;
        }
        Map<Long, PurchaseExecution> executions = new HashMap<>();
        for (PurchaseExecution execution : executionMapper.selectList(Wrappers.<PurchaseExecution>lambdaQuery()
                .eq(PurchaseExecution::getCompanyId, companyId)
                .in(PurchaseExecution::getId, executionIds))) {
            executions.put(execution.getId(), execution);
        }
        List<Long> oldLinked = current == null ? Collections.emptyList()
                : LedgerQueryServiceImpl.parseIds(current.getExecutionRefs());
        boolean oldSameCurrency = current != null && Objects.equals(current.getCurrencyCode(),
                draft.getCurrencyCode());
        for (Long executionId : executionIds) {
            PurchaseExecution execution = executions.get(executionId);
            if (execution == null) {
                throw new ServiceException("关联执行单不存在或无权访问：" + executionId);
            }
            if (!"CONFIRMED".equals(execution.getStatus()) && !"REVERSED".equals(execution.getStatus())) {
                throw new ServiceException("执行单 " + execution.getExecutionNo() + " 当前状态 "
                        + execution.getStatus() + "，发票只能关联已确认（含红冲）的执行单");
            }
            if (!Objects.equals(execution.getSupplierId(), draft.getSupplierId())) {
                throw new ServiceException("执行单 " + execution.getExecutionNo()
                        + " 的供应商与发票供应商不一致，禁止跨供应商挂票");
            }
            if (StringUtils.hasText(execution.getCurrencyCode())
                    && !execution.getCurrencyCode().equals(draft.getCurrencyCode())) {
                throw new ServiceException("执行单 " + execution.getExecutionNo() + " 币种为 "
                        + execution.getCurrencyCode() + "，与发票币种 " + draft.getCurrencyCode()
                        + " 不一致（跨币种不相加）");
            }
            BigDecimal net = executionMapper.sumNetAmountCoveringReversals(companyId, executionId);
            if (net == null || net.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("执行单 " + execution.getExecutionNo()
                        + " 净额已冲销完（≤0），不能再关联发票");
            }
            BigDecimal invoiced = invoiceMapper.sumAmountByExecution(companyId, executionId);
            invoiced = invoiced == null ? BigDecimal.ZERO : invoiced;
            if (current != null && oldLinked.contains(executionId) && oldSameCurrency
                    && current.getAmount() != null) {
                invoiced = invoiced.subtract(current.getAmount());
            }
            if (invoiced.add(draft.getAmount()).compareTo(net) > 0) {
                throw new ServiceException("发票超开：执行单 " + execution.getExecutionNo()
                        + " 确认净额 " + dec(net) + "，已登记票额 " + dec(invoiced)
                        + "，本张 " + dec(draft.getAmount()) + " 会使累计超出执行口径；差异请走对账差异流程");
            }
        }
    }

    private String fingerprint(String action, Long companyId, Long id, InvoiceRegister draft, Integer version) {
        return RequestFingerprint.of(java.util.Arrays.asList(BIZ, action, str(companyId), str(id),
                str(version), str(draft.getSupplierId()), draft.getInvoiceNo(), draft.getInvoiceCode(),
                draft.getInvoiceDate() == null ? "" : DATE.format(draft.getInvoiceDate()),
                draft.getInvoiceType(), dec(draft.getAmount()), dec(draft.getTaxAmount()),
                dec(draft.getTaxRate()), draft.getCurrencyCode(), draft.getExecutionRefs(),
                draft.getRequestRefs(), draft.getAttachmentRefs(), draft.getRemark()));
    }
    // ------------------------------------------------------------ 装载与出参

    private InvoiceRegister require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或发票ID");
        }
        InvoiceRegister current = invoiceMapper.selectOne(Wrappers.<InvoiceRegister>lambdaQuery()
                .eq(InvoiceRegister::getId, id)
                .eq(InvoiceRegister::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (current == null) {
            throw new ServiceException("发票登记不存在或无权访问");
        }
        return current;
    }

    /** 服务端收窄：请求公司不在数据权限内就拒，绝不用前端值放大范围。 */
    private void assertReadable(Long companyId) {
        OperatorContext operator = OperatorContext.current();
        if (!companyScopeResolver.readScope(operator.getOperatorId()).contains(companyId)) {
            throw new ServiceException("无权访问该公司的发票登记台账");
        }
    }

    private InvoiceRegisterVO toVO(InvoiceRegister entity, Set<String> settledPeriods) {
        InvoiceRegisterVO vo = new InvoiceRegisterVO();
        vo.setId(str(entity.getId()));
        vo.setCompanyId(str(entity.getCompanyId()));
        vo.setSupplierId(str(entity.getSupplierId()));
        vo.setSupplierName(entity.getSupplierNameSnapshot());
        vo.setInvoiceNo(entity.getInvoiceNo());
        vo.setInvoiceCode(entity.getInvoiceCode());
        vo.setInvoiceDate(entity.getInvoiceDate() == null ? null : DATE.format(entity.getInvoiceDate()));
        vo.setInvoiceType(entity.getInvoiceType());
        vo.setAmount(dec(entity.getAmount()));
        vo.setTaxAmount(dec(entity.getTaxAmount()));
        vo.setTaxRate(dec(entity.getTaxRate()));
        vo.setCurrencyCode(entity.getCurrencyCode());
        vo.setExecutionIds(stringify(LedgerQueryServiceImpl.parseIds(entity.getExecutionRefs())));
        vo.setRequestIds(stringify(LedgerQueryServiceImpl.parseIds(entity.getRequestRefs())));
        vo.setAttachmentRefs(readJsonStrings(entity.getAttachmentRefs()));
        vo.setIsDuplicate(entity.getIsDuplicate());
        vo.setDuplicateOfId(str(entity.getDuplicateOfId()));
        vo.setRegisterChannel(entity.getRegisterChannel());
        vo.setSyncBatchNo(entity.getSyncBatchNo());
        vo.setRemark(entity.getRemark());
        vo.setCreatedBy(str(entity.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        vo.setUpdatedBy(str(entity.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(entity.getUpdatedAt()));
        vo.setVersion(entity.getVersionNo());
        vo.setAvailableActions(resolveActions(entity, settledPeriods));
        return vo;
    }

    /** 状态决定「能做什么」，权限与渠道决定「你能不能做」，都由服务端算。 */
    private List<String> resolveActions(InvoiceRegister entity, Set<String> settledPeriods) {
        List<String> actions = new ArrayList<>();
        actions.add(SupplyActions.VIEW);
        boolean manual = LedgerRules.CHANNEL_MANUAL.equals(entity.getRegisterChannel());
        String period = entity.getInvoiceDate() == null ? null
                : String.format("%04d%02d", entity.getInvoiceDate().getYear(),
                        entity.getInvoiceDate().getMonthValue());
        boolean closed = period != null && settledPeriods.contains(period);
        boolean writable = manual && !closed && can(SupplyPermissions.LEDGER_INVOICE);
        if (writable) {
            actions.add(SupplyActions.EDIT);
            actions.add(SupplyActions.REMOVE);
        }
        if (can(SupplyPermissions.LEDGER_SYNC)) {
            actions.add(LedgerRules.ACTION_SYNC);
        }
        return actions;
    }

    /** 一次批量补齐操作人姓名、疑似重复原票号与已结账期间判定缓存。 */
    private void fillAux(List<InvoiceRegisterVO> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> userIds = new LinkedHashSet<>();
        Set<Long> duplicateIds = new LinkedHashSet<>();
        for (InvoiceRegisterVO row : rows) {
            addId(userIds, row.getCreatedBy());
            addId(userIds, row.getUpdatedBy());
            addId(duplicateIds, row.getDuplicateOfId());
        }
        Map<Long, String> names = loadNames(userIds);
        for (InvoiceRegisterVO row : rows) {
            row.setCreatedByName(names.get(parseLong(row.getCreatedBy())));
            row.setUpdatedByName(names.get(parseLong(row.getUpdatedBy())));
        }
        if (duplicateIds.isEmpty()) {
            return;
        }
        Map<Long, String> invoiceNos = new HashMap<>();
        for (InvoiceRegister hit : invoiceMapper.selectList(Wrappers.<InvoiceRegister>lambdaQuery()
                .select(InvoiceRegister::getId, InvoiceRegister::getInvoiceNo)
                .in(InvoiceRegister::getId, duplicateIds))) {
            invoiceNos.put(hit.getId(), hit.getInvoiceNo());
        }
        for (InvoiceRegisterVO row : rows) {
            row.setDuplicateOfInvoiceNo(invoiceNos.get(parseLong(row.getDuplicateOfId())));
        }
    }

    private Map<Long, String> loadNames(Set<Long> ids) {
        Map<Long, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        for (Map<String, Object> row : userMapper.selectDisplayNames(ids)) {
            Object userId = row.get("userId");
            if (userId == null) {
                continue;
            }
            Object nick = row.get("nickName");
            Object login = row.get("userName");
            names.put(Long.valueOf(userId.toString()),
                    nick == null ? (login == null ? null : login.toString()) : nick.toString());
        }
        return names;
    }

    private static String invoiceKey(InvoiceRegister entity) {
        return entity.getInvoiceNo() + "@" + (entity.getInvoiceDate() == null
                ? "" : DATE.format(entity.getInvoiceDate()));
    }

    /** 更正涉及的字段清单，进审核留痕 changeType（票号/开票日变更必须显形）。 */
    private static String changeTypes(InvoiceRegister current, InvoiceRegister draft) {
        List<String> changed = new ArrayList<>();
        if (!Objects.equals(current.getInvoiceNo(), draft.getInvoiceNo())) {
            changed.add("INVOICE_NO");
        }
        if (!Objects.equals(current.getInvoiceDate(), draft.getInvoiceDate())) {
            changed.add("INVOICE_DATE");
        }
        if (!Objects.equals(current.getInvoiceCode(), draft.getInvoiceCode())) {
            changed.add("INVOICE_CODE");
        }
        if (!Objects.equals(current.getInvoiceType(), draft.getInvoiceType())) {
            changed.add("INVOICE_TYPE");
        }
        if (current.getAmount() == null || draft.getAmount() == null
                || current.getAmount().compareTo(draft.getAmount()) != 0) {
            changed.add("AMOUNT");
        }
        if (current.getTaxAmount() == null || draft.getTaxAmount() == null
                ? current.getTaxAmount() != draft.getTaxAmount()
                : current.getTaxAmount().compareTo(draft.getTaxAmount()) != 0) {
            changed.add("TAX_AMOUNT");
        }
        if (!Objects.equals(str(current.getSupplierId()), str(draft.getSupplierId()))) {
            changed.add("SUPPLIER");
        }
        if (!Objects.equals(current.getCurrencyCode(), draft.getCurrencyCode())) {
            changed.add("CURRENCY");
        }
        if (!Objects.equals(normalizeRefs(current.getExecutionRefs()),
                normalizeRefs(draft.getExecutionRefs()))) {
            changed.add("EXECUTION_REFS");
        }
        if (!Objects.equals(normalizeRefs(current.getRequestRefs()),
                normalizeRefs(draft.getRequestRefs()))) {
            changed.add("REQUEST_REFS");
        }
        return String.join(",", changed);
    }

    private static String normalizeRefs(String refs) {
        List<String> ids = stringify(LedgerQueryServiceImpl.parseIds(refs));
        Collections.sort(ids);
        return String.join(",", ids);
    }

    private static String requireTextOptional(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
    // ------------------------------------------------------------ 小工具

    private static String toJson(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        try {
            return JSON.writeValueAsString(ids);
        } catch (Exception ex) {
            throw new ServiceException("关联单据引用格式异常");
        }
    }

    private static String toJsonStrings(List<String> refs) {
        if (refs == null || refs.isEmpty()) {
            return null;
        }
        List<String> cleaned = new ArrayList<>();
        for (String ref : refs) {
            if (StringUtils.hasText(ref)) {
                cleaned.add(ref.trim());
            }
        }
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            return JSON.writeValueAsString(cleaned);
        } catch (Exception ex) {
            throw new ServiceException("附件引用格式异常");
        }
    }

    private static List<String> readJsonStrings(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            List<String> raw = JSON.readValue(json, new TypeReference<List<String>>() {
            });
            List<String> result = new ArrayList<>();
            for (String item : raw) {
                if (item != null) {
                    result.add(item);
                }
            }
            return result;
        } catch (Exception ex) {
            // 非 JSON 历史脏数据按逗号串兜底解析，出参不因脏数据整页报错
            log.warn("发票附件引用非合法 JSON，按逗号串兜底解析: jsonLength={}", json.length(), ex);
            List<String> result = new ArrayList<>();
            for (String part : json.split(",")) {
                if (!part.trim().isEmpty()) {
                    result.add(part.trim());
                }
            }
            return result;
        }
    }

    private static List<String> stringify(List<Long> ids) {
        List<String> result = new ArrayList<>();
        for (Long id : ids) {
            result.add(String.valueOf(id));
        }
        return result;
    }

    private static LocalDate parseDate(String value, String label) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (Exception ex) {
            throw new ServiceException(label + "格式应为 yyyy-MM-dd");
        }
    }

    private static void addId(Set<Long> ids, String value) {
        Long parsed = parseLong(value);
        if (parsed != null) {
            ids.add(parsed);
        }
    }

    private static Long parseLong(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static boolean can(String permission) {
        try {
            return com.bory.common.utils.SecurityUtils.hasPermi(permission);
        } catch (Exception ex) {
            log.warn("发票权限校验异常，按无权限处理: permission={}", permission, ex);
            return false;
        }
    }

    private static String cut(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private static String dec(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
