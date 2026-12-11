package com.bory.inventory.service;

import java.time.LocalDate;
import com.bory.inventory.domain.dto.StockMovementReport;

/**
 * 存货收发存报表服务（只读，不建快照表）。
 *
 * @author bory
 * @date 2026-12-11
 */
public interface IStockMovementReportService
{
    /**
     * 按物料汇总的收发存：期初（窗口前流水净额）+ 收入/发出（窗口内，剔除库内
     * 状态转换）+ 结存（=期初+收−发）。六列全零的物料不出现。
     *
     * @param beginDate       起始日期（含），必填
     * @param endDate         结束日期（含），必填且不早于起始日期
     * @param warehouseSiteId 仓库过滤（site.id，可空）
     * @param materialCode    物料编码模糊过滤（可空）
     */
    StockMovementReport stockMovement(LocalDate beginDate, LocalDate endDate,
            Long warehouseSiteId, String materialCode);
}
