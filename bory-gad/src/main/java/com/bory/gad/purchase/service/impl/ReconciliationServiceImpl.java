package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.domain.BusinessExceptionOrder;
import com.bory.gad.purchase.domain.ReconciliationDiff;
import com.bory.gad.purchase.dto.ReconciliationDiffUpsertRequest;
import com.bory.gad.purchase.mapper.BusinessExceptionMapper;
import com.bory.gad.purchase.mapper.ReconciliationDiffMapper;
import com.bory.gad.purchase.mapper.SupplyUserMapper;
import com.bory.gad.purchase.service.ReconciliationService;
import com.bory.gad.purchase.support.LedgerRules;
import com.bory.gad.purchase.vo.ReconciliationDiffVO;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 对账差异实现（GAD-02.1.8 §11、02.1.10 §5.1）。
 *
 * <p>差异有身份：编号、首次期间、当前滚动期间、已滚动期数。带差异结账不销账——
 * 只有 CLOSED 才从清单消失且必填关闭说明（AC8-E08），未关闭的按期结转（不消失）。
 *
 * <p>滚动超过 3 期升级：{@code status=ESCALATED} 并自动生成一张 EX-07 异常工单
 * （同源防重，人工不得为同一差异重复开单）。结转由月结编排触发，没有定时任务翻状态。
 */
@Service
public class ReconciliationServiceImpl implements ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationServiceImpl.class);

    private static final String LABEL = "对账差异";

    private static final String BIZ = LedgerRules.BIZ_DIFF;

    /** 差异升级生成的异常类型：账务月结异常（02.1.10 §5.1）。 */
    private static final String EXCEPTION_TYPE = "EX-07";

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final Map<String, String> DIFF_TYPE_NAMES = diffTypeNames();

    private final ReconciliationDiffMapper diffMapper;

    private final BusinessExceptionMapper exceptionMapper;

    private final SupplyUserMapper userMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public ReconciliationServiceImpl(ReconciliationDiffMapper diffMapper, BusinessExceptionMapper exceptionMapper,
                                    SupplyUserMapper userMapper, AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver,
                                    BusinessNumberGenerator numberGenerator) {
        this.diffMapper = diffMapper;
        this.exceptionMapper = exceptionMapper;
        this.userMapper = userMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 读侧

    @Override
    public IPage<ReconciliationDiffVO> page(Long companyId, String periodKey, String currentPeriodKey,
                                            String status, String diffType, Integer overdueOnly,
                                            long pageNum, long pageSize) {
        assertReadable(companyId);
        long page = pageNum <= 0L ? 1L : pageNum;
        long size = pageSize <= 0L ? 10L : Math.min(pageSize, 200L);
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ReconciliationDiff> wrapper =
                Wrappers.<ReconciliationDiff>lambdaQuery()
                        .eq(ReconciliationDiff::getCompanyId, companyId)
                        .eq(StringUtils.hasText(periodKey), ReconciliationDiff::getPeriodKey, trim(periodKey))
                        .eq(StringUtils.hasText(currentPeriodKey), ReconciliationDiff::getCurrentPeriodKey,
                                trim(currentPeriodKey))
                        .eq(StringUtils.hasText(status), ReconciliationDiff::getStatus, trim(status))
                        .eq(StringUtils.hasText(diffType), ReconciliationDiff::getDiffType, trim(diffType))
                        .orderByDesc(ReconciliationDiff::getCarryPeriods)
                        .orderByDesc(ReconciliationDiff::getCurrentPeriodKey)
                        .orderByDesc(ReconciliationDiff::getId);
        if (Integer.valueOf(1).equals(overdueOnly)) {
            wrapper.ge(ReconciliationDiff::getCarryPeriods, LedgerRules.DIFF_ESCALATE_PERIODS);
        }
        IPage<ReconciliationDiff> source = diffMapper.selectPage(new Page<>(page, size), wrapper);
        List<Long> operators = new ArrayList<>();
        for (ReconciliationDiff diff : source.getRecords()) {
            collectOperators(operators, diff);
        }
        Map<Long, String> names = loadNames(operators);
        return source.convert(diff -> toVO(diff, names, null));
    }

    @Override
    public ReconciliationDiffVO detail(Long companyId, Long id) {
        assertReadable(companyId);
        ReconciliationDiff diff = require(companyId, id);
        List<Long> operators = new ArrayList<>();
        collectOperators(operators, diff);
        return toVO(diff, loadNames(operators), findOpenException(companyId, diff.getId()));
    }

    @Override
    public List<ReconciliationDiffVO> carryList(Long companyId, String periodKey) {
        assertReadable(companyId);
        String period = LedgerRules.requirePeriodKey(
                StringUtils.hasText(periodKey) ? periodKey.trim() : currentPeriod());
        List<ReconciliationDiff> rows = diffMapper.selectOpenBefore(companyId, period);
        List<Long> operators = new ArrayList<>();
        for (ReconciliationDiff diff : rows) {
            collectOperators(operators, diff);
        }
        Map<Long, String> names = loadNames(operators);
        List<ReconciliationDiffVO> result = new ArrayList<>();
        for (ReconciliationDiff diff : rows) {
            result.add(toVO(diff, names, null));
        }
        return result;
    }

    // ------------------------------------------------------------ 写侧（下一节实现）

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String register(ReconciliationDiffUpsertRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        String period = LedgerRules.requirePeriodKey(ValueFormats.requireText(request.getPeriodKey(), "差异归属期间", 16));
        String diffType = requireDiffType(request.getDiffType());
        String currency = requireCurrency(request.getCurrencyCode());
        if (request.getLeftAmount() == null) {
            throw new ServiceException("缺少 GAD 侧金额，差异必须有左侧口径");
        }
        BigDecimal left = request.getLeftAmount();
        BigDecimal right = request.getRightAmount();
        String dimension = normalizeDimension(request.getDimensionJson());
        String sourceType = trim(request.getSourceBusinessType());
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, LedgerRules.ACTION_REGISTER, str(companyId),
                period, diffType, currency, str(request.getSourceBusinessId()), sourceType,
                left.toPlainString(), right == null ? null : right.toPlainString(), str(request.getHandlerId()),
                dimension, trim(request.getRemark())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        if (sourceType != null) {
            ReconciliationDiff open = diffMapper.selectOpenSameSource(companyId, diffType, sourceType,
                    request.getSourceBusinessId());
            if (open != null) {
                throw new ServiceException("同源差异已存在：" + open.getDiffNo()
                        + "，请更正该差异而不是重复登记");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        ReconciliationDiff diff = new ReconciliationDiff();
        diff.setCompanyId(companyId);
        diff.setDiffNo(numberGenerator.next(LedgerRules.NUMBER_DIFF, null));
        diff.setPeriodKey(period);
        diff.setCurrentPeriodKey(period);
        diff.setDiffType(diffType);
        diff.setDimensionJson(dimension);
        diff.setSourceBusinessType(sourceType);
        diff.setSourceBusinessId(request.getSourceBusinessId());
        diff.setLeftAmount(left);
        // 财务侧未回传就留 NULL：缺失 ≠ 无差异，也 ≠ 金额为 0（裁决 7）
        diff.setRightAmount(right);
        diff.setDiffAmount(diffAmount(left, right));
        diff.setCurrencyCode(currency);
        diff.setStatus(LedgerRules.DIFF_STATUS_OPEN);
        diff.setCarryPeriods(0);
        diff.setHandlerId(request.getHandlerId());
        diff.setCreatedBy(operator.getOperatorId());
        diff.setCreatedAt(now);
        diff.setUpdatedBy(operator.getOperatorId());
        diff.setUpdatedAt(now);
        diff.setVersionNo(0);
        diff.setDelFlag("0");
        diffMapper.insert(diff);
        auditTrail.logStatus(companyId, LedgerRules.LOG_DIFF, diff.getId(), StatusLog.DIM_BUSINESS,
                null, LedgerRules.DIFF_STATUS_OPEN, LedgerRules.ACTION_REGISTER, operator, trim(request.getRemark()));
        idempotencyGuard.record(BIZ, key, fingerprint, diff.getId(), companyId, operator.getOperatorId());
        return String.valueOf(diff.getId());
    }

    /** 更正左右口径 / 维度 / 责任人：差异身份（编号、首次期间、类型）与状态轨不可在这里改。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ReconciliationDiffUpsertRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        ReconciliationDiff current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        if (LedgerRules.DIFF_STATUS_CLOSED.equals(current.getStatus())) {
            throw new ServiceException("已关闭的差异不可修改，需重开请登记新差异并注明关联");
        }
        String dimension = normalizeDimension(request.getDimensionJson());
        BigDecimal left = request.getLeftAmount() == null ? current.getLeftAmount() : request.getLeftAmount();
        BigDecimal right = request.getRightAmount() == null ? current.getRightAmount() : request.getRightAmount();
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, LedgerRules.ACTION_UPDATE, str(companyId),
                str(current.getId()), str(request.getVersion()), text(left), text(right),
                str(request.getHandlerId()), dimension));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        ReconciliationDiff patch = new ReconciliationDiff();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(request.getVersion());
        patch.setLeftAmount(left);
        patch.setRightAmount(right);
        patch.setDiffAmount(diffAmount(left, right));
        patch.setDimensionJson(dimension);
        patch.setHandlerId(request.getHandlerId() == null ? current.getHandlerId() : request.getHandlerId());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        int rows = diffMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, LedgerRules.LOG_DIFF, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), LedgerRules.ACTION_UPDATE, operator,
                trim(request.getRemark()));
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(), companyId, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void startProcess(ReconciliationDiffUpsertRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        ReconciliationDiff current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        LedgerRules.assertDiffTransition(current.getStatus(), LedgerRules.DIFF_STATUS_PROCESSING);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, LedgerRules.ACTION_PROCESS, str(companyId),
                str(current.getId()), str(request.getVersion()), str(request.getHandlerId()),
                trim(request.getRemark())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        ReconciliationDiff patch = new ReconciliationDiff();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(request.getVersion());
        patch.setStatus(LedgerRules.DIFF_STATUS_PROCESSING);
        patch.setHandlerId(request.getHandlerId() == null ? operator.getOperatorId() : request.getHandlerId());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        int rows = diffMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, LedgerRules.LOG_DIFF, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), LedgerRules.DIFF_STATUS_PROCESSING, LedgerRules.ACTION_PROCESS, operator,
                trim(request.getRemark()));
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(), companyId, operator.getOperatorId());
    }

    /** 关闭：只有 CLOSED 才从差异清单消失，关闭结论必填（AC8-E08），不允许拿关闭当销账手段。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(ReconciliationDiffUpsertRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        ReconciliationDiff current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        String reason = ValueFormats.requireText(request.getCloseReason(), "差异处理结论", 1000);
        LedgerRules.assertDiffTransition(current.getStatus(), LedgerRules.DIFF_STATUS_CLOSED);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SupplyActions.CLOSE, str(companyId),
                str(current.getId()), str(request.getVersion()), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        ReconciliationDiff patch = new ReconciliationDiff();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(request.getVersion());
        patch.setStatus(LedgerRules.DIFF_STATUS_CLOSED);
        patch.setCloseReason(reason);
        patch.setClosedBy(operator.getOperatorId());
        patch.setClosedAt(now);
        patch.setHandlerId(current.getHandlerId() == null ? operator.getOperatorId() : current.getHandlerId());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        int rows = diffMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, LedgerRules.LOG_DIFF, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), LedgerRules.DIFF_STATUS_CLOSED, SupplyActions.CLOSE, operator, reason);
        auditTrail.logReview(companyId, LedgerRules.LOG_DIFF, current.getId(), current.getDiffNo(),
                SupplyActions.CLOSE, current.getStatus(), LedgerRules.DIFF_STATUS_CLOSED, operator, reason,
                current.getDiffType());
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(), companyId, operator.getOperatorId());
    }

    /**
     * 期间结转（月结编排内调用，跟随调用方事务）：本期及以前仍未结的差异整体推进到下一期。
     *
     * <p>每条 carry_periods + 1；滚动到第 3 期触发升级并生成 EX-07 工单（同源已有单就不重复建）。
     * 已升级的差异只推进期间与期数，状态不再回摆，看板按 carry_periods 计数。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int rollForward(Long companyId, String periodKey) {
        ValueFormats.requireId(companyId, "公司ID");
        String period = LedgerRules.requirePeriodKey(ValueFormats.requireText(periodKey, "结转期间", 16));
        String target = LedgerRules.nextPeriodKey(period);
        List<ReconciliationDiff> open = diffMapper.selectOpenBefore(companyId, target);
        if (open.isEmpty()) {
            return 0;
        }
        OperatorContext operator = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        int rolled = 0;
        for (ReconciliationDiff diff : open) {
            int carried = diff.getCarryPeriods() == null ? 0 : diff.getCarryPeriods();
            int next = carried + 1;
            boolean escalate = next >= LedgerRules.DIFF_ESCALATE_PERIODS;
            String from = diff.getStatus();
            String to = LedgerRules.DIFF_STATUS_ESCALATED.equals(from)
                    ? LedgerRules.DIFF_STATUS_ESCALATED
                    : (escalate ? LedgerRules.DIFF_STATUS_ESCALATED : LedgerRules.DIFF_STATUS_CARRY);
            if (!to.equals(from)) {
                LedgerRules.assertDiffTransition(from, to);
            }
            ReconciliationDiff patch = new ReconciliationDiff();
            patch.setId(diff.getId());
            patch.setCompanyId(companyId);
            patch.setVersionNo(diff.getVersionNo());
            patch.setCurrentPeriodKey(target);
            patch.setCarryPeriods(next);
            patch.setStatus(to);
            patch.setUpdatedBy(operator.getOperatorId());
            patch.setUpdatedAt(now);
            if (LedgerRules.DIFF_STATUS_ESCALATED.equals(to) && diff.getEscalatedAt() == null) {
                patch.setEscalatedAt(now);
            }
            int rows = diffMapper.updateById(patch);
            OptimisticLockUtils.checkUpdated(rows, LABEL);
            auditTrail.logStatus(companyId, LedgerRules.LOG_DIFF, diff.getId(), StatusLog.DIM_BUSINESS,
                    from, to, LedgerRules.ACTION_ROLL, operator,
                    "期间 " + period + " 结账结转至 " + target + "，累计滚动 " + next + " 期");
            if (LedgerRules.DIFF_STATUS_ESCALATED.equals(to)) {
                ensureExceptionOrder(companyId, diff, next, operator, now);
            }
            rolled++;
        }
        return rolled;
    }

    // ------------------------------------------------------------ 内部工具

    /** 升级自动生成 EX-07 工单（02.1.10 §5.1）：同源已有未关闭单就复用，人工不得重复开单。 */
    private void ensureExceptionOrder(Long companyId, ReconciliationDiff diff, int carried,
                                      OperatorContext operator, LocalDateTime now) {
        BusinessExceptionOrder existing = exceptionMapper.selectOpenBySource(companyId, EXCEPTION_TYPE,
                LedgerRules.SOURCE_TYPE_DIFF, diff.getId());
        if (existing != null) {
            return;
        }
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("diffNo", diff.getDiffNo());
        evidence.put("diffType", diff.getDiffType());
        evidence.put("periodKey", diff.getPeriodKey());
        evidence.put("currentPeriodKey", diff.getCurrentPeriodKey());
        evidence.put("carryPeriods", carried);
        evidence.put("currencyCode", diff.getCurrencyCode());
        evidence.put("leftAmount", text(diff.getLeftAmount()));
        evidence.put("rightAmount", text(diff.getRightAmount()));
        evidence.put("diffAmount", text(diff.getDiffAmount()));
        BusinessExceptionOrder order = new BusinessExceptionOrder();
        order.setCompanyId(companyId);
        order.setExceptionNo(numberGenerator.next(LedgerRules.NUMBER_EXCEPTION, null));
        order.setDomainCode("GAD-02");
        order.setExceptionType(EXCEPTION_TYPE);
        order.setSeverity(carried > LedgerRules.DIFF_ESCALATE_PERIODS ? "CRITICAL" : "HIGH");
        order.setSourceId(diff.getId());
        order.setEvidenceSnapshot(writeJson(evidence));
        order.setDueDate(LocalDate.now().plusDays(15));
        order.setOverdueDays(0);
        order.setEscalationLevel(1);
        order.setEscalatedAt(now);
        order.setReopenCount(0);
        order.setVersionNo(0);
        order.setDelFlag("0");
        order.setCreatedBy(operator.getOperatorId());
        order.setCreatedAt(now);
        order.setUpdatedBy(operator.getOperatorId());
        order.setUpdatedAt(now);
        if (diff.getHandlerId() != null) {
            order.setSourceType(LedgerRules.SOURCE_TYPE_DIFF);
            order.setExceptionTitle("对账差异超期未结（累计 " + carried + " 期）：" + diff.getDiffNo());
            order.setExceptionDetail("差异 " + diff.getDiffNo() + " 已连续滚动 " + carried
                    + " 期未关闭，按 GAD-02.1.8 §11.2 升级至责任人处理。");
            order.setStatus(LedgerRules.EX_ASSIGNED);
            order.setAssignedTo(diff.getHandlerId());
            order.setAssignedAt(now);
            exceptionMapper.insert(order);
            auditTrail.logStatus(companyId, LedgerRules.LOG_EXCEPTION, order.getId(), StatusLog.DIM_BUSINESS,
                    null, LedgerRules.EX_ASSIGNED, LedgerRules.ACTION_ASSIGN, operator,
                    "对账差异升级自动开单：" + diff.getDiffNo());
            return;
        }
        order.setSourceType(LedgerRules.SOURCE_TYPE_DIFF);
        order.setExceptionTitle("对账差异超期未结（累计 " + carried + " 期）：" + diff.getDiffNo());
        order.setExceptionDetail("差异 " + diff.getDiffNo() + " 已连续滚动 " + carried
                + " 期未关闭且无责任人，按 GAD-02.1.8 §11.2 升级进异常池待分派。");
        order.setStatus(LedgerRules.EX_OPEN);
        exceptionMapper.insert(order);
        auditTrail.logStatus(companyId, LedgerRules.LOG_EXCEPTION, order.getId(), StatusLog.DIM_BUSINESS,
                null, LedgerRules.EX_OPEN, LedgerRules.ACTION_ESCALATE, operator,
                "对账差异升级自动开单：" + diff.getDiffNo());
    }

    private static String requireDiffType(String diffType) {
        String value = ValueFormats.requireText(diffType, "差异类型", 32);
        if (!LedgerRules.DIFF_TYPES.contains(value)) {
            throw new ServiceException("差异类型不在白名单内：" + value);
        }
        return value;
    }

    private static String requireCurrency(String currencyCode) {
        String value = trim(currencyCode);
        if (value == null) {
            return "CNY";
        }
        if (!value.matches("^[A-Z]{3}$")) {
            throw new ServiceException("币种应为 ISO 三字母代码：" + value);
        }
        return value;
    }

    /** 维度 JSON 只接受对象；空值不落库（服务端不猜维度）。 */
    private static String normalizeDimension(String dimensionJson) {
        String value = trim(dimensionJson);
        if (value == null) {
            return null;
        }
        parseDimension(value);
        return value;
    }

    /**
     * 差异金额取绝对值口径（列注释：绝对值口径由 diff_type 决定）。
     *
     * <p>财务侧缺失时按「GAD 侧全额待核」计，因为右侧为 0 会把缺失误读成无差异。
     */
    private static BigDecimal diffAmount(BigDecimal left, BigDecimal right) {
        if (right == null) {
            return left.abs();
        }
        return left.subtract(right).abs();
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String writeJson(Map<String, Object> payload) {
        try {
            return JSON.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new ServiceException("差异证据快照序列化失败");
        }
    }

    ReconciliationDiff require(Long companyId, Long id) {
        ReconciliationDiff diff = diffMapper.selectOne(Wrappers.<ReconciliationDiff>lambdaQuery()
                .eq(ReconciliationDiff::getId, ValueFormats.requireId(id, "差异ID"))
                .eq(ReconciliationDiff::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (diff == null) {
            throw new ServiceException("对账差异不存在或无权访问");
        }
        return diff;
    }

    private void assertReadable(Long companyId) {
        ValueFormats.requireId(companyId, "公司ID");
        OperatorContext operator = OperatorContext.current();
        if (!companyScopeResolver.readScope(operator.getOperatorId()).contains(companyId)) {
            throw new ServiceException("无权访问该公司的对账差异");
        }
    }

    /** 关联异常工单是单向的：工单 source_type=RECONCILIATION_DIFF 指回差异，差异表没有工单列。 */
    private BusinessExceptionOrder findOpenException(Long companyId, Long diffId) {
        return exceptionMapper.selectOpenBySource(companyId, EXCEPTION_TYPE, LedgerRules.SOURCE_TYPE_DIFF, diffId);
    }

    private ReconciliationDiffVO toVO(ReconciliationDiff diff, Map<Long, String> names,
                                      BusinessExceptionOrder exception) {
        ReconciliationDiffVO vo = new ReconciliationDiffVO();
        vo.setId(ValueFormats.id(diff.getId()));
        vo.setCompanyId(ValueFormats.id(diff.getCompanyId()));
        vo.setDiffNo(diff.getDiffNo());
        vo.setPeriodKey(diff.getPeriodKey());
        vo.setCurrentPeriodKey(diff.getCurrentPeriodKey());
        vo.setDiffType(diff.getDiffType());
        vo.setDiffTypeName(DIFF_TYPE_NAMES.get(diff.getDiffType()));
        vo.setDimension(parseDimension(diff.getDimensionJson()));
        vo.setSourceBusinessType(diff.getSourceBusinessType());
        vo.setSourceBusinessId(ValueFormats.id(diff.getSourceBusinessId()));
        vo.setLeftAmount(ValueFormats.decimal(diff.getLeftAmount()));
        vo.setRightAmount(ValueFormats.decimal(diff.getRightAmount()));
        vo.setDiffAmount(ValueFormats.decimal(diff.getDiffAmount()));
        vo.setCurrencyCode(diff.getCurrencyCode());
        vo.setStatus(diff.getStatus());
        int carried = diff.getCarryPeriods() == null ? 0 : diff.getCarryPeriods();
        vo.setCarryPeriods(carried);
        vo.setEscalateWarning(!LedgerRules.DIFF_STATUS_CLOSED.equals(diff.getStatus())
                && !LedgerRules.DIFF_STATUS_ESCALATED.equals(diff.getStatus())
                && carried >= LedgerRules.DIFF_ESCALATE_PERIODS - 1);
        vo.setHandlerId(ValueFormats.id(diff.getHandlerId()));
        vo.setHandlerName(names.get(diff.getHandlerId()));
        vo.setEscalatedAt(ValueFormats.dateTime(diff.getEscalatedAt()));
        vo.setCloseReason(diff.getCloseReason());
        vo.setClosedBy(ValueFormats.id(diff.getClosedBy()));
        vo.setClosedByName(names.get(diff.getClosedBy()));
        vo.setClosedAt(ValueFormats.dateTime(diff.getClosedAt()));
        vo.setCreatedBy(ValueFormats.id(diff.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(diff.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(diff.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(diff.getUpdatedAt()));
        vo.setVersion(diff.getVersionNo());
        if (exception != null) {
            vo.setExceptionId(ValueFormats.id(exception.getId()));
            vo.setExceptionNo(exception.getExceptionNo());
            vo.setExceptionStatus(exception.getStatus());
        }
        vo.setAvailableActions(availableActions(diff));
        return vo;
    }

    private static List<String> availableActions(ReconciliationDiff diff) {
        List<String> actions = new ArrayList<>();
        actions.add(SupplyActions.VIEW);
        String status = diff.getStatus();
        if (LedgerRules.DIFF_STATUS_CLOSED.equals(status)) {
            return actions;
        }
        if (can(SupplyPermissions.LEDGER_RECONCILE)) {
            actions.add(SupplyActions.EDIT);
            // SupplyActions 没有 PROCESS 动作码，取 LedgerRules.ACTION_PROCESS（已在报告列出）
            if (!LedgerRules.DIFF_STATUS_PROCESSING.equals(status)) {
                actions.add(LedgerRules.ACTION_PROCESS);
            }
        }
        if (can(SupplyPermissions.LEDGER_DIFF_CLOSE)) {
            actions.add(SupplyActions.CLOSE);
        }
        return actions;
    }

    private void collectOperators(List<Long> operators, ReconciliationDiff diff) {
        addId(operators, diff.getHandlerId());
        addId(operators, diff.getClosedBy());
        addId(operators, diff.getCreatedBy());
        addId(operators, diff.getUpdatedBy());
    }

    private Map<Long, String> loadNames(List<Long> ids) {
        Set<Long> distinct = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null) {
                distinct.add(id);
            }
        }
        Map<Long, String> names = new HashMap<>();
        if (distinct.isEmpty()) {
            return names;
        }
        for (Map<String, Object> row : userMapper.selectDisplayNames(distinct)) {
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

    private static void addId(List<Long> ids, Long value) {
        if (value != null) {
            ids.add(value);
        }
    }

    private static Map<String, Object> parseDimension(String json) {
        if (!StringUtils.hasText(json)) {
            return new LinkedHashMap<>();
        }
        try {
            return JSON.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ex) {
            throw new ServiceException("差异维度格式异常，请联系管理员核对差异记录");
        }
    }

    private static String trim(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static String str(Long value) {
        return value == null ? null : value.toString();
    }

    private static String str(Integer value) {
        return value == null ? null : value.toString();
    }

    private static boolean can(String permission) {
        try {
            return com.bory.common.utils.SecurityUtils.hasPermi(permission);
        } catch (Exception ex) {
            log.warn("对账差异权限校验异常，按无权限处理: permission={}", permission, ex);
            return false;
        }
    }

    private static String currentPeriod() {
        LocalDate now = LocalDate.now();
        return String.format("%04d%02d", now.getYear(), now.getMonthValue());
    }

    private static Map<String, String> diffTypeNames() {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("PROCUREMENT_VS_ACCEPTANCE", "采购与验收差异");
        names.put("ACCEPTANCE_VS_INVOICE", "验收与发票差异");
        names.put("INVOICE_VS_PAYMENT", "发票与付款差异");
        names.put("EXECUTION_MISSING", "执行记录缺失");
        return Collections.unmodifiableMap(names);
    }
}
