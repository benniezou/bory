package com.bory.gad.purchase.service.impl;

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
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockWarning;
import com.bory.gad.purchase.dto.StockWarningActionRequest;
import com.bory.gad.purchase.dto.StockWarningQuery;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockWarningMapper;
import com.bory.gad.purchase.service.StockWarningService;
import com.bory.gad.purchase.vo.StockWarningVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 安全库存与补货预警（GAD-02.2.7）。
 *
 * <p>评估规则按物品阈值优先级：min 触发缺货/低库存（CRITICAL/HIGH），safety 触发低库存（MEDIUM），
 * max 触发超储（LOW）；同一物品同一类型已有未关闭预警时只刷新数值不重复建单。
 */
@Service
public class StockWarningServiceImpl implements StockWarningService {

    static final String BIZ = "GAD_STOCK_WARNING";

    private static final String NUMBER_BIZ = BIZ;

    private static final String LABEL = "库存预警";

    private static final List<String> ACTIVE_STATUSES = Arrays.asList(
            StockWarning.STATUS_OPEN, StockWarning.STATUS_ACKNOWLEDGED, StockWarning.STATUS_PROCESSING);

    private final StockWarningMapper warningMapper;

    private final ItemMapper itemMapper;

    private final StockBalanceMapper balanceMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    public StockWarningServiceImpl(StockWarningMapper warningMapper, ItemMapper itemMapper,
                                   StockBalanceMapper balanceMapper, IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver,
                                   BusinessNumberGenerator numberGenerator, AuditTrail auditTrail) {
        this.warningMapper = warningMapper;
        this.itemMapper = itemMapper;
        this.balanceMapper = balanceMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<StockWarningVO> page(StockWarningQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<StockWarning> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<StockWarning>lambdaQuery()
                .eq(StockWarning::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), StockWarning::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getWarningType()), StockWarning::getWarningType, trim(query.getWarningType()))
                .eq(StringUtils.hasText(query.getWarningLevel()), StockWarning::getWarningLevel, trim(query.getWarningLevel()))
                .eq(query.getItemId() != null, StockWarning::getItemId, query.getItemId())
                .orderByDesc(StockWarning::getTriggeredAt)
                .orderByDesc(StockWarning::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(StockWarning::getWarningNo, kw).or().like(StockWarning::getHandlingResult, kw));
        }
        IPage<StockWarning> source = warningMapper.selectPage(page, wrapper);
        Page<StockWarningVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        Map<Long, Item> items = loadItems(source.getRecords());
        OperatorContext operator = OperatorContext.current();
        result.setRecords(source.getRecords().stream()
                .map(warning -> toVO(warning, items.get(warning.getItemId()), operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public StockWarningVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockWarning warning = require(company, id);
        return toVO(warning, findItem(warning.getItemId()), OperatorContext.current());
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockWarning warning = require(company, id);
        return actionsOf(warning);
    }

    // ------------------------------------------------------------ 写动作

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int evaluate(Long companyIdRaw, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "EVALUATE", str(companyId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return 0;
        }
        List<Item> items = itemMapper.selectList(Wrappers.<Item>lambdaQuery()
                .eq(Item::getCompanyId, companyId));
        List<StockBalance> balances = balanceMapper.selectList(Wrappers.<StockBalance>lambdaQuery()
                .eq(StockBalance::getCompanyId, companyId));
        Map<Long, BigDecimal[]> totals = new HashMap<>();
        for (StockBalance balance : balances) {
            if (balance.getItemId() == null) {
                continue;
            }
            BigDecimal[] acc = totals.computeIfAbsent(balance.getItemId(),
                    k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            acc[0] = acc[0].add(nz(balance.getOnHandQty()));
            acc[1] = acc[1].add(nz(balance.getAvailableQty()));
        }
        LocalDateTime now = LocalDateTime.now();
        int touched = 0;
        for (Item item : items) {
            if (!ItemRules.STATUS_ACTIVE.equals(item.getStatus())) {
                continue;
            }
            if (!Integer.valueOf(1).equals(item.getInventoryControl())) {
                continue;
            }
            Candidate candidate = judge(item, totals.get(item.getId()));
            if (candidate == null) {
                continue;
            }
            touched++;
            StockWarning existing = warningMapper.selectOne(Wrappers.<StockWarning>lambdaQuery()
                    .eq(StockWarning::getCompanyId, companyId)
                    .eq(StockWarning::getItemId, item.getId())
                    .eq(StockWarning::getWarningType, candidate.type)
                    .in(StockWarning::getStatus, ACTIVE_STATUSES)
                    .orderByDesc(StockWarning::getId)
                    .last("LIMIT 1"));
            if (existing != null) {
                StockWarning patch = new StockWarning();
                patch.setId(existing.getId());
                patch.setWarningLevel(candidate.level);
                patch.setCurrentQty(candidate.currentQty);
                patch.setThresholdQty(candidate.thresholdQty);
                patch.setSuggestedQty(candidate.suggestedQty);
                patch.setTriggeredAt(now);
                warningMapper.updateById(patch);
            } else {
                StockWarning warning = new StockWarning();
                warning.setCompanyId(companyId);
                warning.setWarningNo(numberGenerator.next(NUMBER_BIZ, null));
                warning.setItemId(item.getId());
                warning.setLocationId(null);
                warning.setWarningType(candidate.type);
                warning.setWarningLevel(candidate.level);
                warning.setCurrentQty(candidate.currentQty);
                warning.setThresholdQty(candidate.thresholdQty);
                warning.setSuggestedQty(candidate.suggestedQty);
                warning.setStatus(StockWarning.STATUS_OPEN);
                warning.setTriggeredAt(now);
                warning.setCreatedAt(now);
                warningMapper.insert(warning);
                auditTrail.logStatus(companyId, BIZ, warning.getId(), StatusLog.DIM_BUSINESS,
                        null, StockWarning.STATUS_OPEN, SupplyActions.EVALUATE, operator, null);
            }
        }
        idempotencyGuard.record(BIZ, key, fingerprint, (long) touched, companyId, operator.getOperatorId());
        return touched;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void acknowledge(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockWarning current = require(companyId, id);
        if (!StockWarning.STATUS_OPEN.equals(current.getStatus())) {
            throw new ServiceException("仅待确认的预警可确认，当前状态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "ACKNOWLEDGE", str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        StockWarning patch = new StockWarning();
        patch.setStatus(StockWarning.STATUS_ACKNOWLEDGED);
        patch.setAcknowledgedBy(operator.getOperatorId());
        patch.setAcknowledgedAt(now);
        casTransition(companyId, current, patch, SupplyActions.ACKNOWLEDGE, null,
                operator, key, fingerprint, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void process(Long companyIdRaw, Long id, StockWarningActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockWarning current = require(companyId, id);
        if (!StockWarning.STATUS_OPEN.equals(current.getStatus())
                && !StockWarning.STATUS_ACKNOWLEDGED.equals(current.getStatus())) {
            throw new ServiceException("仅待确认或已确认的预警可开始处理，当前状态：" + current.getStatus());
        }
        String result = request == null ? null : trimToNull(request.getHandlingResult(), 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "PROCESS", str(companyId), str(id),
                result == null ? "" : result, request == null ? "" : str(request.getRelatedRequestId())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        StockWarning patch = new StockWarning();
        patch.setStatus(StockWarning.STATUS_PROCESSING);
        patch.setHandledBy(operator.getOperatorId());
        patch.setHandledAt(now);
        if (result != null) {
            patch.setHandlingResult(result);
        }
        if (request != null && request.getRelatedRequestId() != null) {
            patch.setRelatedRequestId(request.getRelatedRequestId());
        }
        casTransition(companyId, current, patch, SupplyActions.PROCESS, result,
                operator, key, fingerprint, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long companyIdRaw, Long id, StockWarningActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockWarning current = require(companyId, id);
        if (!ACTIVE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("仅未关闭的预警可关闭，当前状态：" + current.getStatus());
        }
        String result = requireText(request == null ? null : request.getHandlingResult(), "处理结果", 500);
        Long relatedRequestId = request.getRelatedRequestId();
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CLOSE", str(companyId), str(id),
                result, str(relatedRequestId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        StockWarning patch = new StockWarning();
        patch.setStatus(StockWarning.STATUS_CLOSED);
        patch.setHandledBy(operator.getOperatorId());
        patch.setHandledAt(now);
        patch.setHandlingResult(result);
        if (relatedRequestId != null) {
            patch.setRelatedRequestId(relatedRequestId);
        }
        patch.setClosedAt(now);
        casTransition(companyId, current, patch, SupplyActions.CLOSE, result,
                operator, key, fingerprint, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ignore(Long companyIdRaw, Long id, StockWarningActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockWarning current = require(companyId, id);
        if (!StockWarning.STATUS_OPEN.equals(current.getStatus())
                && !StockWarning.STATUS_ACKNOWLEDGED.equals(current.getStatus())) {
            throw new ServiceException("仅待确认或已确认的预警可忽略，当前状态：" + current.getStatus());
        }
        String reason = requireText(request == null ? null : request.getReason(), "忽略原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "IGNORE", str(companyId), str(id), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        StockWarning patch = new StockWarning();
        patch.setStatus(StockWarning.STATUS_IGNORED);
        patch.setHandledBy(operator.getOperatorId());
        patch.setHandledAt(now);
        patch.setHandlingResult(reason);
        patch.setClosedAt(now);
        casTransition(companyId, current, patch, SupplyActions.IGNORE, reason,
                operator, key, fingerprint, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reopen(Long companyIdRaw, Long id, StockWarningActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockWarning current = require(companyId, id);
        if (!StockWarning.STATUS_CLOSED.equals(current.getStatus())
                && !StockWarning.STATUS_IGNORED.equals(current.getStatus())) {
            throw new ServiceException("仅已关闭或已忽略的预警可重新打开，当前状态：" + current.getStatus());
        }
        String reason = request == null ? null : trimToNull(request.getReason(), 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REOPEN", str(companyId), str(id),
                reason == null ? "" : reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockWarning patch = new StockWarning();
        patch.setStatus(StockWarning.STATUS_OPEN);
        patch.setTriggeredAt(LocalDateTime.now());
        casTransition(companyId, current, patch, SupplyActions.REOPEN, reason,
                operator, key, fingerprint, true);
    }

    // ------------------------------------------------------------ 内部

    private void casTransition(Long companyId, StockWarning current, StockWarning patch, String action,
                               String reason, OperatorContext operator, String key, String fingerprint,
                               boolean clearClosedAt) {
        var wrapper = Wrappers.<StockWarning>lambdaUpdate()
                .eq(StockWarning::getId, current.getId())
                .eq(StockWarning::getCompanyId, companyId)
                .eq(StockWarning::getStatus, current.getStatus());
        if (clearClosedAt) {
            wrapper.set(StockWarning::getClosedAt, null);
        }
        int rows = warningMapper.update(patch, wrapper);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), patch.getStatus(), action, operator, reason);
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    private Candidate judge(Item item, BigDecimal[] total) {
        BigDecimal onHand = total == null ? BigDecimal.ZERO : total[0];
        BigDecimal available = total == null ? BigDecimal.ZERO : total[1];
        BigDecimal min = item.getMinStockQty();
        BigDecimal safety = item.getSafetyStockQty();
        BigDecimal max = item.getMaxStockQty();
        boolean hasMin = min != null && min.compareTo(BigDecimal.ZERO) > 0;
        boolean hasSafety = safety != null && safety.compareTo(BigDecimal.ZERO) > 0;
        boolean hasMax = max != null && max.compareTo(BigDecimal.ZERO) > 0;
        BigDecimal target = maxOf(min, safety);
        if (hasMin && available.compareTo(BigDecimal.ZERO) <= 0) {
            return new Candidate(StockWarning.TYPE_OUT_OF_STOCK, StockWarning.LEVEL_CRITICAL,
                    available, min, nonNegative(target.subtract(available)));
        }
        if (hasMin && available.compareTo(min) < 0) {
            return new Candidate(StockWarning.TYPE_LOW_STOCK, StockWarning.LEVEL_HIGH,
                    available, min, nonNegative(target.subtract(available)));
        }
        if (hasSafety && available.compareTo(safety) < 0) {
            return new Candidate(StockWarning.TYPE_LOW_STOCK, StockWarning.LEVEL_MEDIUM,
                    available, safety, nonNegative(target.subtract(available)));
        }
        if (hasMax && onHand.compareTo(max) > 0) {
            return new Candidate(StockWarning.TYPE_OVER_STOCK, StockWarning.LEVEL_LOW,
                    onHand, max, BigDecimal.ZERO);
        }
        return null;
    }

    private List<String> actionsOf(StockWarning warning) {
        List<String> actions = new ArrayList<>();
        String status = warning.getStatus();
        if (StockWarning.STATUS_OPEN.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.ACKNOWLEDGE, SupplyActions.PROCESS,
                    SupplyActions.CLOSE, SupplyActions.IGNORE));
        } else if (StockWarning.STATUS_ACKNOWLEDGED.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.PROCESS, SupplyActions.CLOSE, SupplyActions.IGNORE));
        } else if (StockWarning.STATUS_PROCESSING.equals(status)) {
            actions.add(SupplyActions.CLOSE);
        } else if (StockWarning.STATUS_CLOSED.equals(status) || StockWarning.STATUS_IGNORED.equals(status)) {
            actions.add(SupplyActions.REOPEN);
        } else {
            actions.add(SupplyActions.VIEW);
        }
        return actions;
    }

    private StockWarningVO toVO(StockWarning warning, Item item, OperatorContext operator) {
        StockWarningVO vo = new StockWarningVO();
        vo.setId(String.valueOf(warning.getId()));
        vo.setCompanyId(String.valueOf(warning.getCompanyId()));
        vo.setWarningNo(warning.getWarningNo());
        vo.setItemId(id(warning.getItemId()));
        if (item != null) {
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
        }
        vo.setLocationId(id(warning.getLocationId()));
        vo.setWarningType(warning.getWarningType());
        vo.setWarningLevel(warning.getWarningLevel());
        vo.setCurrentQty(decimal(warning.getCurrentQty()));
        vo.setThresholdQty(decimal(warning.getThresholdQty()));
        vo.setSuggestedQty(decimal(warning.getSuggestedQty()));
        vo.setStatus(warning.getStatus());
        vo.setTriggeredAt(dateTime(warning.getTriggeredAt()));
        vo.setAcknowledgedBy(id(warning.getAcknowledgedBy()));
        vo.setAcknowledgedAt(dateTime(warning.getAcknowledgedAt()));
        vo.setHandledBy(id(warning.getHandledBy()));
        vo.setHandledAt(dateTime(warning.getHandledAt()));
        vo.setHandlingResult(warning.getHandlingResult());
        vo.setRelatedRequestId(id(warning.getRelatedRequestId()));
        vo.setClosedAt(dateTime(warning.getClosedAt()));
        vo.setCreatedAt(dateTime(warning.getCreatedAt()));
        vo.setAvailableActions(actionsOf(warning));
        return vo;
    }

    private StockWarning require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少预警ID");
        }
        StockWarning current = warningMapper.selectOne(Wrappers.<StockWarning>lambdaQuery()
                .eq(StockWarning::getId, id)
                .eq(StockWarning::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (current == null) {
            throw new ServiceException("预警记录不存在或无权访问");
        }
        return current;
    }

    private Item findItem(Long itemId) {
        if (itemId == null) {
            return null;
        }
        return itemMapper.selectOne(Wrappers.<Item>lambdaQuery()
                .eq(Item::getId, itemId)
                .last("LIMIT 1"));
    }

    private Map<Long, Item> loadItems(List<StockWarning> records) {
        Map<Long, Item> items = new HashMap<>();
        if (records == null || records.isEmpty()) {
            return items;
        }
        List<Long> ids = records.stream().map(StockWarning::getItemId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
        if (!ids.isEmpty()) {
            for (Item item : itemMapper.selectBatchIds(ids)) {
                items.put(item.getId(), item);
            }
        }
        return items;
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal maxOf(BigDecimal a, BigDecimal b) {
        return nz(a).max(nz(b));
    }

    private static BigDecimal nonNegative(BigDecimal value) {
        return value.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : value;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String id(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String dateTime(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException("内容超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    private static String requireText(String value, String label, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(label + "不能为空");
        }
        return trimToNull(value, maxLength);
    }

    private record Candidate(String type, String level, BigDecimal currentQty,
                             BigDecimal thresholdQty, BigDecimal suggestedQty) {
    }
}
