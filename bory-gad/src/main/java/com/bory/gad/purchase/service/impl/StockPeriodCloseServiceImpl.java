package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockPeriodClose;
import com.bory.gad.purchase.domain.StockPeriodSnapshot;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.dto.StockPeriodCloseActionRequest;
import com.bory.gad.purchase.dto.StockPeriodCloseGenerateRequest;
import com.bory.gad.purchase.dto.StockPeriodCloseQuery;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockPeriodCloseMapper;
import com.bory.gad.purchase.mapper.StockPeriodSnapshotMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import com.bory.gad.purchase.service.StockPeriodCloseService;
import com.bory.gad.purchase.vo.StockPeriodCloseVO;
import com.bory.gad.purchase.vo.StockPeriodSnapshotVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 库存月结编排（GAD-02.2.7）。
 *
 * <p>月结按期间聚合库存流水（入库/退货/出库/调拨/报废/调整）并以当前余额倒推期初；
 * 状态机：OPEN → CHECKING → CLOSED → REOPENED（仅已重开的期间允许再次生成新版本）。
 */
@Service
public class StockPeriodCloseServiceImpl implements StockPeriodCloseService {

    private static final String BIZ = StockPeriodCloseTxService.BIZ;

    private final StockPeriodCloseMapper closeMapper;

    private final StockPeriodSnapshotMapper snapshotMapper;

    private final StockBalanceMapper balanceMapper;

    private final StockTransactionMapper transactionMapper;

    private final ItemMapper itemMapper;

    private final StockPeriodCloseTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public StockPeriodCloseServiceImpl(StockPeriodCloseMapper closeMapper, StockPeriodSnapshotMapper snapshotMapper,
                                       StockBalanceMapper balanceMapper, StockTransactionMapper transactionMapper,
                                       ItemMapper itemMapper, StockPeriodCloseTxService txService,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.closeMapper = closeMapper;
        this.snapshotMapper = snapshotMapper;
        this.balanceMapper = balanceMapper;
        this.transactionMapper = transactionMapper;
        this.itemMapper = itemMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<StockPeriodCloseVO> page(StockPeriodCloseQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<StockPeriodClose> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<StockPeriodClose>lambdaQuery()
                .eq(StockPeriodClose::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getPeriodCode()), StockPeriodClose::getPeriodCode, trim(query.getPeriodCode()))
                .eq(StringUtils.hasText(query.getStatus()), StockPeriodClose::getStatus, trim(query.getStatus()))
                .orderByDesc(StockPeriodClose::getPeriodCode)
                .orderByDesc(StockPeriodClose::getCloseVersion)
                .orderByDesc(StockPeriodClose::getId);
        IPage<StockPeriodClose> source = closeMapper.selectPage(page, wrapper);
        Page<StockPeriodCloseVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        OperatorContext operator = OperatorContext.current();
        result.setRecords(source.getRecords().stream()
                .map(close -> toVO(close, null, null, operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public StockPeriodCloseVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockPeriodClose close = require(company, id);
        List<StockPeriodSnapshot> snapshots = snapshotMapper.selectList(Wrappers.<StockPeriodSnapshot>lambdaQuery()
                .eq(StockPeriodSnapshot::getCloseId, close.getId())
                .orderByAsc(StockPeriodSnapshot::getId));
        return toVO(close, snapshots, loadItems(snapshots), OperatorContext.current());
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockPeriodClose close = require(company, id);
        return actionsOf(close);
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String generate(StockPeriodCloseGenerateRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String periodCode = requirePeriodCode(request.getPeriodCode());
        YearMonth ym = YearMonth.parse(periodCode);
        String remark = trimToNull(request.getRemark(), 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "GENERATE", str(companyId),
                periodCode, remark == null ? "" : remark));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime periodStart = ym.atDay(1).atStartOfDay();
        LocalDateTime periodEnd = ym.plusMonths(1).atDay(1).atStartOfDay();
        if (now.isBefore(periodStart)) {
            throw new ServiceException("不能生成未来期间的月结：" + periodCode);
        }
        LocalDateTime cutoff = now.isBefore(periodEnd) ? now : periodEnd;
        StockPeriodClose latest = closeMapper.selectOne(Wrappers.<StockPeriodClose>lambdaQuery()
                .eq(StockPeriodClose::getCompanyId, companyId)
                .eq(StockPeriodClose::getPeriodCode, periodCode)
                .orderByDesc(StockPeriodClose::getCloseVersion)
                .last("LIMIT 1"));
        if (latest != null && !StockPeriodClose.STATUS_REOPENED.equals(latest.getStatus())) {
            throw new ServiceException("该期间已存在月结记录（版本 v" + latest.getCloseVersion()
                    + "），仅已重开的期间可再次生成");
        }
        int newVersion = latest == null ? 1 : (latest.getCloseVersion() == null ? 1 : latest.getCloseVersion() + 1);

        List<StockBalance> balances = balanceMapper.selectList(Wrappers.<StockBalance>lambdaQuery()
                .eq(StockBalance::getCompanyId, companyId)
                .isNotNull(StockBalance::getLocationId));
        if (balances.isEmpty()) {
            throw new ServiceException("当前没有可快照的库存余额，无法生成月结");
        }
        List<StockTransaction> txns = transactionMapper.selectList(Wrappers.<StockTransaction>lambdaQuery()
                .eq(StockTransaction::getCompanyId, companyId)
                .ge(StockTransaction::getTransactionAt, periodStart)
                .lt(StockTransaction::getTransactionAt, cutoff));
        Map<String, Flow> flows = new HashMap<>();
        for (StockTransaction txn : txns) {
            if (txn.getItemId() == null || txn.getLocationId() == null) {
                continue;
            }
            Flow flow = flows.computeIfAbsent(key(txn.getItemId(), txn.getLocationId(), txn.getLotNo()), k -> new Flow());
            BigDecimal qty = nz(txn.getQuantity());
            boolean in = StockTransaction.DIRECTION_IN.equals(txn.getDirection());
            boolean out = StockTransaction.DIRECTION_OUT.equals(txn.getDirection());
            String type = txn.getTransactionType();
            if (StockTransaction.TYPE_INBOUND.equals(type)) {
                flow.inbound = flow.inbound.add(in ? qty : qty.negate());
            } else if (StockTransaction.TYPE_RETURN.equals(type)) {
                flow.returnQty = flow.returnQty.add(in ? qty : qty.negate());
            } else if (StockTransaction.TYPE_TRANSFER_IN.equals(type)) {
                flow.transferIn = flow.transferIn.add(in ? qty : qty.negate());
            } else if (StockTransaction.TYPE_ISSUE.equals(type)) {
                flow.issue = flow.issue.add(out ? qty : qty.negate());
            } else if (StockTransaction.TYPE_TRANSFER_OUT.equals(type)) {
                flow.transferOut = flow.transferOut.add(out ? qty : qty.negate());
            } else if (StockTransaction.TYPE_SCRAP.equals(type)) {
                flow.scrap = flow.scrap.add(out ? qty : qty.negate());
            } else if (StockTransaction.TYPE_COUNT_GAIN.equals(type) || StockTransaction.TYPE_COUNT_LOSS.equals(type)
                    || StockTransaction.TYPE_ADJUSTMENT.equals(type) || StockTransaction.TYPE_REVERSAL.equals(type)) {
                flow.adjustment = flow.adjustment.add(in ? qty : qty.negate());
            }
        }

        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        Set<Long> itemIds = new HashSet<>();
        List<StockPeriodSnapshot> snapshots = new ArrayList<>(balances.size());
        for (StockBalance balance : balances) {
            Flow flow = flows.get(key(balance.getItemId(), balance.getLocationId(), balance.getLotNo()));
            if (flow == null) {
                flow = new Flow();
            }
            BigDecimal closing = nz(balance.getOnHandQty());
            BigDecimal unitCost = balance.getAverageUnitCost();
            BigDecimal closingAmount = balance.getInventoryAmount();
            if (closingAmount == null) {
                closingAmount = nz(unitCost).multiply(closing).setScale(2, RoundingMode.HALF_UP);
            }
            BigDecimal opening = closing.subtract(flow.inbound).subtract(flow.returnQty)
                    .add(flow.issue).add(flow.transferOut).add(flow.scrap)
                    .subtract(flow.transferIn).subtract(flow.adjustment);
            StockPeriodSnapshot snapshot = new StockPeriodSnapshot();
            snapshot.setItemId(balance.getItemId());
            snapshot.setLocationId(balance.getLocationId());
            snapshot.setLotNo(balance.getLotNo() == null ? "" : balance.getLotNo());
            snapshot.setUnitCode(balance.getUnitCode());
            snapshot.setOpeningQty(opening);
            snapshot.setInboundQty(flow.inbound);
            snapshot.setReturnQty(flow.returnQty);
            snapshot.setIssueQty(flow.issue);
            snapshot.setTransferInQty(flow.transferIn);
            snapshot.setTransferOutQty(flow.transferOut);
            snapshot.setScrapQty(flow.scrap);
            snapshot.setAdjustmentQty(flow.adjustment);
            snapshot.setClosingQty(closing);
            snapshot.setUnitCost(unitCost);
            snapshot.setClosingAmount(closingAmount);
            snapshots.add(snapshot);
            itemIds.add(balance.getItemId());
            totalQty = totalQty.add(closing);
            totalAmount = totalAmount.add(closingAmount);
        }

        StockPeriodClose close = new StockPeriodClose();
        close.setCompanyId(companyId);
        close.setPeriodCode(periodCode);
        close.setCloseVersion(newVersion);
        close.setStatus(StockPeriodClose.STATUS_OPEN);
        close.setTotalItemCount(itemIds.size());
        close.setTotalStockQty(totalQty);
        close.setTotalStockAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        close.setTransactionCutoff(cutoff);
        close.setCheckResult("{\"balanceCount\":" + balances.size() + ",\"transactionCount\":" + txns.size()
                + ",\"cutoff\":\"" + cutoff + "\"}");
        close.setRemark(remark);
        return String.valueOf(txService.generate(close, snapshots, operator, key, fingerprint));
    }

    @Override
    public void startCheck(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockPeriodClose current = require(companyId, id);
        if (!StockPeriodClose.STATUS_OPEN.equals(current.getStatus())) {
            throw new ServiceException("仅待核对的月结记录可开始核对，当前状态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CHECK", str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockPeriodClose patch = new StockPeriodClose();
        patch.setStatus(StockPeriodClose.STATUS_CHECKING);
        txService.transition(companyId, id, StockPeriodClose.STATUS_OPEN, patch, SupplyActions.CHECK,
                null, operator, key, fingerprint);
    }

    @Override
    public void closePeriod(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockPeriodClose current = require(companyId, id);
        if (!StockPeriodClose.STATUS_OPEN.equals(current.getStatus())
                && !StockPeriodClose.STATUS_CHECKING.equals(current.getStatus())) {
            throw new ServiceException("仅待核对或核对中的月结记录可关闭，当前状态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CLOSE", str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockPeriodClose patch = new StockPeriodClose();
        patch.setStatus(StockPeriodClose.STATUS_CLOSED);
        patch.setClosedBy(operator.getOperatorId());
        patch.setClosedAt(LocalDateTime.now());
        txService.transition(companyId, id, current.getStatus(), patch, SupplyActions.CLOSE,
                null, operator, key, fingerprint);
    }

    @Override
    public void reopen(Long companyIdRaw, Long id, StockPeriodCloseActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockPeriodClose current = require(companyId, id);
        if (!StockPeriodClose.STATUS_CLOSED.equals(current.getStatus())) {
            throw new ServiceException("仅已关闭的月结记录可重开，当前状态：" + current.getStatus());
        }
        String reason = requireText(request == null ? null : request.getReason(), "重开原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REOPEN", str(companyId), str(id), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockPeriodClose patch = new StockPeriodClose();
        patch.setStatus(StockPeriodClose.STATUS_REOPENED);
        patch.setReopenedBy(operator.getOperatorId());
        patch.setReopenedAt(LocalDateTime.now());
        patch.setReopenReason(reason);
        txService.transition(companyId, id, StockPeriodClose.STATUS_CLOSED, patch, SupplyActions.REOPEN,
                reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private List<String> actionsOf(StockPeriodClose close) {
        List<String> actions = new ArrayList<>();
        String status = close.getStatus();
        if (StockPeriodClose.STATUS_OPEN.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.CHECK, SupplyActions.CLOSE));
        } else if (StockPeriodClose.STATUS_CHECKING.equals(status)) {
            actions.add(SupplyActions.CLOSE);
        } else if (StockPeriodClose.STATUS_CLOSED.equals(status)) {
            actions.add(SupplyActions.REOPEN);
        } else {
            actions.add(SupplyActions.VIEW);
        }
        return actions;
    }

    private StockPeriodCloseVO toVO(StockPeriodClose close, List<StockPeriodSnapshot> snapshots,
                                    Map<Long, Item> items, OperatorContext operator) {
        StockPeriodCloseVO vo = new StockPeriodCloseVO();
        vo.setId(String.valueOf(close.getId()));
        vo.setCompanyId(String.valueOf(close.getCompanyId()));
        vo.setPeriodCode(close.getPeriodCode());
        vo.setCloseVersion(close.getCloseVersion());
        vo.setStatus(close.getStatus());
        vo.setTotalItemCount(close.getTotalItemCount());
        vo.setTotalStockQty(decimal(close.getTotalStockQty()));
        vo.setTotalStockAmount(decimal(close.getTotalStockAmount()));
        vo.setTransactionCutoff(dateTime(close.getTransactionCutoff()));
        vo.setClosedBy(id(close.getClosedBy()));
        vo.setClosedAt(dateTime(close.getClosedAt()));
        vo.setReopenedBy(id(close.getReopenedBy()));
        vo.setReopenedAt(dateTime(close.getReopenedAt()));
        vo.setReopenReason(close.getReopenReason());
        vo.setCheckResult(close.getCheckResult());
        vo.setRemark(close.getRemark());
        vo.setCreatedAt(dateTime(close.getCreatedAt()));
        vo.setAvailableActions(actionsOf(close));
        if (snapshots != null) {
            vo.setSnapshots(snapshots.stream()
                    .map(snapshot -> toSnapshotVO(snapshot,
                            items == null ? null : items.get(snapshot.getItemId())))
                    .collect(Collectors.toList()));
        }
        return vo;
    }

    private StockPeriodSnapshotVO toSnapshotVO(StockPeriodSnapshot snapshot, Item item) {
        StockPeriodSnapshotVO vo = new StockPeriodSnapshotVO();
        vo.setId(String.valueOf(snapshot.getId()));
        vo.setCloseId(id(snapshot.getCloseId()));
        vo.setPeriodCode(snapshot.getPeriodCode());
        vo.setItemId(id(snapshot.getItemId()));
        if (item != null) {
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
        }
        vo.setLocationId(id(snapshot.getLocationId()));
        vo.setLotNo(snapshot.getLotNo());
        vo.setUnitCode(snapshot.getUnitCode());
        vo.setOpeningQty(decimal(snapshot.getOpeningQty()));
        vo.setInboundQty(decimal(snapshot.getInboundQty()));
        vo.setReturnQty(decimal(snapshot.getReturnQty()));
        vo.setIssueQty(decimal(snapshot.getIssueQty()));
        vo.setTransferInQty(decimal(snapshot.getTransferInQty()));
        vo.setTransferOutQty(decimal(snapshot.getTransferOutQty()));
        vo.setScrapQty(decimal(snapshot.getScrapQty()));
        vo.setAdjustmentQty(decimal(snapshot.getAdjustmentQty()));
        vo.setClosingQty(decimal(snapshot.getClosingQty()));
        vo.setUnitCost(decimal(snapshot.getUnitCost()));
        vo.setClosingAmount(decimal(snapshot.getClosingAmount()));
        return vo;
    }

    private StockPeriodClose require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少月结记录ID");
        }
        StockPeriodClose current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("月结记录不存在或无权访问");
        }
        return current;
    }

    private Map<Long, Item> loadItems(List<StockPeriodSnapshot> snapshots) {
        Map<Long, Item> items = new HashMap<>();
        if (snapshots == null || snapshots.isEmpty()) {
            return items;
        }
        List<Long> ids = snapshots.stream().map(StockPeriodSnapshot::getItemId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
        if (!ids.isEmpty()) {
            for (Item item : itemMapper.selectBatchIds(ids)) {
                items.put(item.getId(), item);
            }
        }
        return items;
    }

    private static String key(Long itemId, Long locationId, String lotNo) {
        return itemId + "|" + locationId + "|" + (lotNo == null ? "" : lotNo);
    }

    private static String requirePeriodCode(String periodCode) {
        if (!StringUtils.hasText(periodCode)) {
            throw new ServiceException("缺少期间编码");
        }
        String trimmed = periodCode.trim();
        if (!trimmed.matches("\\d{4}-\\d{2}")) {
            throw new ServiceException("期间编码格式应为 YYYY-MM");
        }
        try {
            YearMonth.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new ServiceException("期间编码无效：" + trimmed);
        }
        return trimmed;
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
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

    private static final class Flow {
        private BigDecimal inbound = BigDecimal.ZERO;
        private BigDecimal returnQty = BigDecimal.ZERO;
        private BigDecimal issue = BigDecimal.ZERO;
        private BigDecimal transferIn = BigDecimal.ZERO;
        private BigDecimal transferOut = BigDecimal.ZERO;
        private BigDecimal scrap = BigDecimal.ZERO;
        private BigDecimal adjustment = BigDecimal.ZERO;
    }
}
