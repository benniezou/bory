package com.bory.inventory.service;

import java.time.Instant;
import java.util.List;

import com.bory.inventory.domain.dto.ReconcileDiffItem;
import com.bory.inventory.domain.dto.ReconcileReport;

/**
 * 库存台账对账服务。
 *
 * @author bory
 */
public interface IInventoryReconcileService
{
    /** 对账窗口 [start, end)，按仓库串行分片只读查询并返回不可变报告，不触发告警 */
    ReconcileReport reconcileWindow(Instant start, Instant end);

    /** 单仓顺序只读查询三类差异，供人工复核或红冲后即时复核，不触发告警 */
    List<ReconcileDiffItem> reconcileSingleWarehouse(Long warehouseId, Instant start, Instant end);

    /** 红冲后单仓即时复核：以 eventTime（为空时取当前时间）为基准，回看 [base - 15min, base + 1min) */
    List<ReconcileDiffItem> reconcileWarehouseAfterReversal(Long warehouseId, Instant eventTime);

    /** 红冲后全量即时对账：回看 [eventTime - 15min, eventTime + 1min)，有差异或错误时触发告警 */
    ReconcileReport reconcileAfterReversal(Instant eventTime);
}
