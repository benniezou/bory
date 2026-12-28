package com.bory.web.controller.inv.stock;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.LimitType;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.dto.ReconcileAuditDetail;
import com.bory.inventory.domain.dto.ReconcileDiffItem;
import com.bory.inventory.domain.dto.WarehouseRecheckResult;
import com.bory.inventory.service.IInventoryReconcileService;
import com.bory.inventory.service.ReconcileAuditRepository;

/**
 * 库存台账对账复核Controller（只读：审计详情查询与单仓重算，不写业务库、不触发告警）。
 *
 * @author bory
 */
@RestController
@RequestMapping("/inv/reconcile")
public class InventoryReconcileController extends BaseController
{
    @Autowired
    private ReconcileAuditRepository auditRepository;

    @Autowired
    private IInventoryReconcileService reconcileService;

    /**
     * 最新一期日对账审计详情（含报告快照）
     */
    @PreAuthorize("@ss.hasPermi('inventory:reconcile:view')")
    @RateLimiter(time = 60, count = 60, limitType = LimitType.IP)
    @GetMapping("/latest")
    public AjaxResult latest()
    {
        return success(auditRepository.findLatest(ReconcileAuditRepository.WINDOW_TYPE_DAILY));
    }

    /**
     * 指定日期的日对账审计详情（无记录时返回空数据）
     */
    @PreAuthorize("@ss.hasPermi('inventory:reconcile:view')")
    @RateLimiter(time = 60, count = 60, limitType = LimitType.IP)
    @GetMapping("/audit")
    public AjaxResult auditByDate(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate reconcileDate)
    {
        return success(auditRepository.findByDate(reconcileDate, ReconcileAuditRepository.WINDOW_TYPE_DAILY));
    }

    /**
     * 按指定日期审计记录的对账窗口重算单仓差异
     */
    @PreAuthorize("@ss.hasPermi('inventory:reconcile:view')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/recheck")
    public AjaxResult recheckWarehouse(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate reconcileDate,
            @RequestParam Long warehouseId)
    {
        if (warehouseId == null || warehouseId <= 0)
        {
            throw new ServiceException("仓库ID无效");
        }
        ReconcileAuditDetail detail = auditRepository.findByDate(reconcileDate,
                ReconcileAuditRepository.WINDOW_TYPE_DAILY);
        if (detail == null)
        {
            throw new ServiceException("未找到指定日期的对账审计记录");
        }
        if (detail.windowStart() == null || detail.windowEnd() == null)
        {
            throw new ServiceException("对账审计记录缺少对账窗口");
        }
        List<ReconcileDiffItem> items = reconcileService.reconcileSingleWarehouse(
                warehouseId, detail.windowStart(), detail.windowEnd());
        return success(new WarehouseRecheckResult(reconcileDate, warehouseId,
                detail.windowStart(), detail.windowEnd(), items.size(), items.isEmpty(), items));
    }
}
