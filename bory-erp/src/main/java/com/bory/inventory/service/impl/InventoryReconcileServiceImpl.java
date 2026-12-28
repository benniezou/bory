package com.bory.inventory.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.dto.ReconcileDiffItem;
import com.bory.inventory.domain.dto.ReconcileReport;
import com.bory.inventory.domain.dto.WarehouseReconcileError;
import com.bory.inventory.mapper.InventoryReconcileMapper;
import com.bory.inventory.service.IInventoryReconcileService;
import com.bory.inventory.service.ReconcileAlertNotifier;

/**
 * 库存台账对账实现（只读 inv_transaction / inv_balance / gad_site / gad_site_usage，不写业务库）。
 * <p>
 * 按启用仓库逐仓串行分片查询三类差异：余额与最新流水不一致或流水前后数量不守恒、红冲配对异常、重复流水；
 * 单仓异常记录失败仓库并继续下一仓，报告仅在无错误且无差异时视为账实相符。另以兜底查询捕获窗口内无仓、
 * 无效仓或未归属启用仓库的脏流水。每日调度由 {@link com.bory.inventory.task.InventoryReconcileScheduler}
 * 负责进程内互斥与审计防重，本服务仅提供只读窗口对账、单仓复核与红冲后即时对账。
 * </p>
 *
 * @author bory
 */
@Service
public class InventoryReconcileServiceImpl implements IInventoryReconcileService
{
    private static final Logger log = LoggerFactory.getLogger(InventoryReconcileServiceImpl.class);

    private static final ZoneId RECONCILE_ZONE = ZoneId.of("Asia/Shanghai");

    private static final String BATCH_ID_PREFIX = "REC-";

    private static final Duration REVERSAL_LOOKBACK = Duration.ofMinutes(15);

    private static final Duration REVERSAL_GRACE = Duration.ofMinutes(1);

    private final InventoryReconcileMapper reconcileMapper;

    private final ReconcileAlertNotifier alertNotifier;

    private final Clock clock;

    @Autowired
    public InventoryReconcileServiceImpl(InventoryReconcileMapper reconcileMapper,
            ReconcileAlertNotifier alertNotifier)
    {
        this(reconcileMapper, alertNotifier, Clock.system(RECONCILE_ZONE));
    }

    InventoryReconcileServiceImpl(InventoryReconcileMapper reconcileMapper,
            ReconcileAlertNotifier alertNotifier, Clock clock)
    {
        this.reconcileMapper = reconcileMapper;
        this.alertNotifier = alertNotifier;
        this.clock = clock;
    }

    @Override
    public ReconcileReport reconcileWindow(Instant startTime, Instant endTime)
    {
        validateWindow(startTime, endTime);
        Instant executedAt = clock.instant();
        String batchId = BATCH_ID_PREFIX + UUID.randomUUID().toString().replace("-", "").substring(0, 8);

        List<Long> warehouseIds = normalizeWarehouseIds(reconcileMapper.listWarehouseIds());
        List<ReconcileDiffItem> items = new ArrayList<>();
        List<WarehouseReconcileError> errors = new ArrayList<>();
        int succeededWarehouseCount = 0;
        long balanceDiffCount = 0;
        long reversalDiffCount = 0;
        long duplicateDiffCount = 0;

        for (Long warehouseId : warehouseIds)
        {
            try
            {
                List<ReconcileDiffItem> diffs = reconcileSingleWarehouse(warehouseId, startTime, endTime);
                items.addAll(diffs);
                succeededWarehouseCount++;
                balanceDiffCount += countDiffType(diffs, "BALANCE_MISMATCH");
                reversalDiffCount += countDiffType(diffs, "REVERSAL_UNBALANCED");
                duplicateDiffCount += countDiffType(diffs, "DUPLICATE_LEDGER");
            }
            catch (Exception e)
            {
                String errorMessage = describeError(e);
                errors.add(new WarehouseReconcileError(warehouseId, errorMessage));
                log.error("单仓对账失败，继续下一仓: batchId={}, warehouseId={}, errorMessage={}",
                        batchId, warehouseId, errorMessage, e);
            }
        }

        List<ReconcileDiffItem> warehouseAnomalies = safeList(
                reconcileMapper.findWarehouseAnomalies(startTime, endTime));
        items.addAll(warehouseAnomalies);

        List<ReconcileDiffItem> immutableItems = List.copyOf(items);
        List<WarehouseReconcileError> immutableErrors = List.copyOf(errors);
        boolean completedWithoutErrors = immutableErrors.isEmpty();
        boolean matched = completedWithoutErrors && immutableItems.isEmpty();
        ReconcileReport report = new ReconcileReport(batchId, startTime, endTime, executedAt,
                warehouseIds.size(), succeededWarehouseCount, immutableItems.size(),
                completedWithoutErrors, matched, immutableItems, immutableErrors);
        log.info("库存台账对账完成: batchId={}, window=[{}, {}), executedAt={}, totalWarehouses={}, "
                        + "succeededWarehouses={}, totalDiffCount={}, completedWithoutErrors={}, matched={}, "
                        + "errorCount={}, balanceDiffCount={}, reversalDiffCount={}, duplicateDiffCount={}, "
                        + "warehouseAnomalyCount={}",
                batchId, startTime, endTime, executedAt, report.totalWarehouses(),
                report.succeededWarehouses(), report.totalDiffCount(), report.completedWithoutErrors(),
                report.matched(), report.errors().size(), balanceDiffCount, reversalDiffCount,
                duplicateDiffCount, warehouseAnomalies.size());
        return report;
    }

    @Override
    public List<ReconcileDiffItem> reconcileSingleWarehouse(Long warehouseId, Instant startTime, Instant endTime)
    {
        if (warehouseId == null)
        {
            throw new ServiceException("仓库ID不能为空");
        }
        validateWindow(startTime, endTime);
        List<ReconcileDiffItem> diffs = new ArrayList<>();
        diffs.addAll(safeList(
                reconcileMapper.findBalanceDiffsByWarehouse(warehouseId, startTime, endTime)));
        diffs.addAll(safeList(
                reconcileMapper.findUnbalancedReversalsByWarehouse(warehouseId, startTime, endTime)));
        diffs.addAll(safeList(
                reconcileMapper.findDuplicateLedgerEntriesByWarehouse(warehouseId, startTime, endTime)));
        return List.copyOf(diffs);
    }

    @Override
    public List<ReconcileDiffItem> reconcileWarehouseAfterReversal(Long warehouseId, Instant eventTime)
    {
        Instant baseTime = eventTime == null ? clock.instant() : eventTime;
        return reconcileSingleWarehouse(warehouseId, baseTime.minus(REVERSAL_LOOKBACK),
                baseTime.plus(REVERSAL_GRACE));
    }

    @Override
    public ReconcileReport reconcileAfterReversal(Instant eventTime)
    {
        if (eventTime == null)
        {
            throw new ServiceException("红冲事件时间不能为空");
        }
        ReconcileReport report = reconcileWindow(eventTime.minus(REVERSAL_LOOKBACK),
                eventTime.plus(REVERSAL_GRACE));
        notifyIfDiff(report);
        return report;
    }

    private void notifyIfDiff(ReconcileReport report)
    {
        if (report == null || report.matched())
        {
            return;
        }
        try
        {
            alertNotifier.notifyDiff(report);
        }
        catch (Exception e)
        {
            log.error("库存台账对账告警发送失败: batchId={}, totalDiffCount={}, errorCount={}",
                    report.batchId(), report.totalDiffCount(), report.errors().size(), e);
        }
    }

    private static void validateWindow(Instant startTime, Instant endTime)
    {
        if (startTime == null || endTime == null)
        {
            throw new ServiceException("对账窗口起止时间不能为空");
        }
        if (!endTime.isAfter(startTime))
        {
            throw new ServiceException("对账结束时间必须晚于开始时间");
        }
    }

    private static String describeError(Exception e)
    {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    private static long countDiffType(List<ReconcileDiffItem> diffs, String diffType)
    {
        return diffs.stream().filter(item -> diffType.equals(item.diffType())).count();
    }

    private static List<ReconcileDiffItem> safeList(List<ReconcileDiffItem> items)
    {
        return items == null ? List.of() : items;
    }

    private static List<Long> normalizeWarehouseIds(List<Long> rawWarehouseIds)
    {
        if (rawWarehouseIds == null || rawWarehouseIds.isEmpty())
        {
            return List.of();
        }
        LinkedHashSet<Long> uniqueIds = new LinkedHashSet<>();
        for (Long warehouseId : rawWarehouseIds)
        {
            if (warehouseId != null && warehouseId > 0)
            {
                uniqueIds.add(warehouseId);
            }
        }
        return List.copyOf(uniqueIds);
    }
}
