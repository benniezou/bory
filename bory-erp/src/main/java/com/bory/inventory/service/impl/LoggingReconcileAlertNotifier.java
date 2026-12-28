package com.bory.inventory.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.bory.inventory.domain.dto.ReconcileDiffItem;
import com.bory.inventory.domain.dto.ReconcileReport;
import com.bory.inventory.domain.dto.WarehouseReconcileError;
import com.bory.inventory.service.ReconcileAlertNotifier;

/**
 * 默认库存对账告警出口：输出报告摘要与前 20 条明细到错误日志。
 *
 * @author bory
 */
@Component
public class LoggingReconcileAlertNotifier implements ReconcileAlertNotifier
{
    private static final Logger log = LoggerFactory.getLogger(LoggingReconcileAlertNotifier.class);

    private static final int DETAIL_LIMIT = 20;

    @Override
    public void notifyDiff(ReconcileReport report)
    {
        if (report == null)
        {
            return;
        }
        log.error("库存台账对账差异告警: batchId={}, window=[{}, {}), executedAt={}, totalWarehouses={}, "
                        + "succeededWarehouses={}, totalDiffCount={}, completedWithoutErrors={}, matched={}, "
                        + "errorCount={}",
                report.batchId(), report.windowStart(), report.windowEnd(), report.executedAt(),
                report.totalWarehouses(), report.succeededWarehouses(), report.totalDiffCount(),
                report.completedWithoutErrors(), report.matched(), report.errors().size());
        int limit = Math.min(DETAIL_LIMIT, report.items().size());
        for (int i = 0; i < limit; i++)
        {
            ReconcileDiffItem item = report.items().get(i);
            log.error("库存台账对账差异明细[{}/{}]: diffType={}, sourceDocType={}, sourceDocId={}, "
                            + "materialId={}, warehouseId={}, expectedQty={}, actualQty={}, diffQty={}, detail={}",
                    i + 1, report.items().size(), item.diffType(), item.sourceDocType(), item.sourceDocId(),
                    item.materialId(), item.warehouseId(), item.expectedQty(), item.actualQty(),
                    item.diffQty(), item.detail());
        }
        if (report.items().size() > limit)
        {
            log.error("库存台账对账差异明细: 其余 {} 条未展开", report.items().size() - limit);
        }
        int errorLimit = Math.min(DETAIL_LIMIT, report.errors().size());
        for (int i = 0; i < errorLimit; i++)
        {
            WarehouseReconcileError error = report.errors().get(i);
            log.error("库存台账对账失败仓库[{}/{}]: warehouseId={}, errorMessage={}",
                    i + 1, report.errors().size(), error.warehouseId(), error.errorMessage());
        }
        if (report.errors().size() > errorLimit)
        {
            log.error("库存台账对账失败仓库: 其余 {} 条未展开", report.errors().size() - errorLimit);
        }
    }
}
