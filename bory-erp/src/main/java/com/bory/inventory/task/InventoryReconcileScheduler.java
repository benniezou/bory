package com.bory.inventory.task;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.bory.inventory.domain.dto.ReconcileReport;
import com.bory.inventory.service.IInventoryReconcileService;
import com.bory.inventory.service.ReconcileAlertNotifier;
import com.bory.inventory.service.ReconcileAuditRepository;

/**
 * 库存台账每日对账定时任务（每天 01:10，Asia/Shanghai）。
 * <p>
 * 单机防重：进程内 {@link AtomicBoolean} 防同节点重叠执行，审计表唯一键 + 状态条件更新防同日重复跑批/告警；
 * 受 bory.scheduler.enabled 控制，任务失败只记日志，不向调度器抛出。
 * </p>
 *
 * @author bory
 */
@Component
public class InventoryReconcileScheduler
{
    private static final Logger log = LoggerFactory.getLogger(InventoryReconcileScheduler.class);

    private static final ZoneId RECONCILE_ZONE = ZoneId.of("Asia/Shanghai");

    private final AtomicBoolean running = new AtomicBoolean(false);

    private final IInventoryReconcileService reconcileService;

    private final ReconcileAuditRepository auditRepository;

    private final ReconcileAlertNotifier alertNotifier;

    private final Clock clock;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled = true;

    @Autowired
    public InventoryReconcileScheduler(IInventoryReconcileService reconcileService,
            ReconcileAuditRepository auditRepository, ReconcileAlertNotifier alertNotifier)
    {
        this(reconcileService, auditRepository, alertNotifier, Clock.system(RECONCILE_ZONE));
    }

    InventoryReconcileScheduler(IInventoryReconcileService reconcileService,
            ReconcileAuditRepository auditRepository, ReconcileAlertNotifier alertNotifier, Clock clock)
    {
        this.reconcileService = reconcileService;
        this.auditRepository = auditRepository;
        this.alertNotifier = alertNotifier;
        this.clock = clock;
    }

    @Scheduled(cron = "${bory.inventory.reconcile-cron:0 10 1 * * ?}", zone = "Asia/Shanghai")
    public void dailyReconcile()
    {
        if (!schedulerEnabled)
        {
            return;
        }
        if (!running.compareAndSet(false, true))
        {
            log.warn("上一轮库存对账仍在执行，跳过本次触发（trigger=SCHEDULED）");
            return;
        }
        try
        {
            LocalDate targetDate = LocalDate.ofInstant(clock.instant(), RECONCILE_ZONE).minusDays(1);
            if (auditRepository.existsSuccess(targetDate, ReconcileAuditRepository.WINDOW_TYPE_DAILY))
            {
                return;
            }
            Instant start = targetDate.atStartOfDay(RECONCILE_ZONE).toInstant();
            Instant end = targetDate.plusDays(1).atStartOfDay(RECONCILE_ZONE).toInstant();
            if (!auditRepository.claimRunning(targetDate, ReconcileAuditRepository.WINDOW_TYPE_DAILY, start, end))
            {
                log.info("库存台账每日对账跳过：审计记录已占用或已完成, date={}", targetDate);
                return;
            }
            try
            {
                ReconcileReport report = reconcileService.reconcileWindow(start, end);
                auditRepository.saveReport(targetDate, ReconcileAuditRepository.WINDOW_TYPE_DAILY, report);
                if (!report.matched() || !report.completedWithoutErrors())
                {
                    notifyDiffSafely(report);
                }
            }
            catch (Exception e)
            {
                markFailedSafely(targetDate, e.getMessage());
                throw e;
            }
        }
        catch (Exception e)
        {
            log.warn("库存台账每日对账任务未完成（trigger=SCHEDULED）", e);
        }
        finally
        {
            running.set(false);
        }
    }

    private void notifyDiffSafely(ReconcileReport report)
    {
        try
        {
            alertNotifier.notifyDiff(report);
        }
        catch (Exception e)
        {
            log.error("库存台账对账告警发送失败: batchId={}, totalDiffCount={}",
                    report.batchId(), report.totalDiffCount(), e);
        }
    }

    private void markFailedSafely(LocalDate targetDate, String errorMessage)
    {
        try
        {
            auditRepository.markFailed(targetDate, ReconcileAuditRepository.WINDOW_TYPE_DAILY, errorMessage);
        }
        catch (Exception e)
        {
            log.error("库存台账对账失败状态回写失败: date={}", targetDate, e);
        }
    }
}
