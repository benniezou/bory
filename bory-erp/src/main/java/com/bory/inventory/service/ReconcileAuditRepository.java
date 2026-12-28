package com.bory.inventory.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonCodec;
import com.bory.inventory.domain.ReconcileAudit;
import com.bory.inventory.domain.dto.ReconcileAuditDetail;
import com.bory.inventory.domain.dto.ReconcileReport;
import com.bory.inventory.domain.dto.WarehouseReconcileError;
import com.bory.inventory.mapper.ReconcileAuditMapper;

/**
 * 对账审计仓储：以唯一键 (reconcile_date, window_type) 和状态条件更新保证单机重启后不重复跑批/告警。
 *
 * @author bory
 */
@Component
public class ReconcileAuditRepository
{
    private static final Logger log = LoggerFactory.getLogger(ReconcileAuditRepository.class);

    public static final String WINDOW_TYPE_DAILY = "DAILY";

    public static final String STATUS_RUNNING = "RUNNING";

    public static final String STATUS_SUCCESS = "SUCCESS";

    public static final String STATUS_PARTIAL_FAILED = "PARTIAL_FAILED";

    public static final String STATUS_FAILED = "FAILED";

    private static final ZoneId RECONCILE_ZONE = ZoneId.of("Asia/Shanghai");

    private static final int MAX_ERROR_LENGTH = 1000;

    private static final BoryJsonCodec JSON_CODEC = BoryJson.codec();

    private final ReconcileAuditMapper auditMapper;

    private final Clock clock;

    @Autowired
    public ReconcileAuditRepository(ReconcileAuditMapper auditMapper)
    {
        this(auditMapper, Clock.system(RECONCILE_ZONE));
    }

    ReconcileAuditRepository(ReconcileAuditMapper auditMapper, Clock clock)
    {
        this.auditMapper = auditMapper;
        this.clock = clock;
    }

    public boolean existsSuccess(LocalDate reconcileDate, String windowType)
    {
        return auditMapper.countSuccess(reconcileDate, windowType) > 0;
    }

    public ReconcileAuditDetail findLatest(String windowType)
    {
        return toDetail(auditMapper.selectLatest(windowType));
    }

    public ReconcileAuditDetail findByDate(LocalDate reconcileDate, String windowType)
    {
        return toDetail(auditMapper.selectByDateAndType(reconcileDate, windowType));
    }

    private static ReconcileAuditDetail toDetail(ReconcileAudit audit)
    {
        if (audit == null)
        {
            return null;
        }
        return new ReconcileAuditDetail(
                audit.getId(),
                audit.getReconcileDate(),
                audit.getWindowType(),
                toInstant(audit.getWindowStart()),
                toInstant(audit.getWindowEnd()),
                audit.getStatus(),
                audit.getBatchId(),
                audit.getDiffCount(),
                audit.getMatched(),
                audit.getErrorMessage(),
                toInstant(audit.getStartedAt()),
                toInstant(audit.getFinishedAt()),
                parseReport(audit));
    }

    private static ReconcileReport parseReport(ReconcileAudit audit)
    {
        String json = audit.getReportJson();
        if (json == null || json.isBlank())
        {
            return null;
        }
        try
        {
            return JSON_CODEC.fromJson(json, ReconcileReport.class);
        }
        catch (RuntimeException e)
        {
            log.warn("对账审计报告快照反序列化失败: auditId={}, reconcileDate={}, windowType={}",
                    audit.getId(), audit.getReconcileDate(), audit.getWindowType(), e);
            return null;
        }
    }

    /**
     * 抢占 RUNNING 状态：已有非 FAILED 记录返回 false；FAILED 行经条件更新重启；不存在则插入并捕获唯一键竞争。
     */
    public boolean claimRunning(LocalDate reconcileDate, String windowType, Instant windowStart, Instant windowEnd)
    {
        LocalDateTime startedAt = nowLocal();
        ReconcileAudit existing = auditMapper.selectByDateAndType(reconcileDate, windowType);
        if (existing != null)
        {
            if (!STATUS_FAILED.equals(existing.getStatus()))
            {
                return false;
            }
            return auditMapper.restartFailed(existing.getId(), toLocalDateTime(windowStart), toLocalDateTime(windowEnd),
                    startedAt) == 1;
        }

        ReconcileAudit audit = new ReconcileAudit();
        audit.setId(IdWorker.getId());
        audit.setReconcileDate(reconcileDate);
        audit.setWindowType(windowType);
        audit.setWindowStart(toLocalDateTime(windowStart));
        audit.setWindowEnd(toLocalDateTime(windowEnd));
        audit.setStatus(STATUS_RUNNING);
        audit.setStartedAt(startedAt);
        audit.setCreateTime(startedAt);
        audit.setUpdateTime(startedAt);
        try
        {
            return auditMapper.insert(audit) == 1;
        }
        catch (DuplicateKeyException e)
        {
            return false;
        }
    }

    public void saveReport(LocalDate reconcileDate, String windowType, ReconcileReport report)
    {
        String reportJson = JSON_CODEC.toJson(report);
        LocalDateTime finishedAt = nowLocal();
        int updated;
        if (report.completedWithoutErrors() && report.errors().isEmpty())
        {
            updated = auditMapper.markSuccess(reconcileDate, windowType, report.batchId(),
                    report.totalDiffCount(), report.matched(), reportJson, finishedAt);
        }
        else
        {
            updated = auditMapper.markPartialFailed(reconcileDate, windowType, report.batchId(),
                    report.totalDiffCount(), report.matched(), reportJson, summarizeErrors(report.errors()),
                    finishedAt);
        }
        if (updated != 1)
        {
            throw new IllegalStateException("未找到可完成的对账审计记录（需为 RUNNING）: date=" + reconcileDate
                    + ", windowType=" + windowType);
        }
    }

    public void markFailed(LocalDate reconcileDate, String windowType, String errorMessage)
    {
        String message = errorMessage == null ? "未知错误" : errorMessage;
        auditMapper.markFailed(reconcileDate, windowType, truncate(message), nowLocal());
    }

    private static String summarizeErrors(List<WarehouseReconcileError> errors)
    {
        if (errors == null || errors.isEmpty())
        {
            return "存在单仓对账错误";
        }
        String summary = errors.stream()
                .map(error -> "warehouseId=" + error.warehouseId() + ": " + error.errorMessage())
                .collect(Collectors.joining("; "));
        return truncate(summary);
    }

    private static String truncate(String message)
    {
        return message.length() > MAX_ERROR_LENGTH ? message.substring(0, MAX_ERROR_LENGTH) : message;
    }

    private LocalDateTime nowLocal()
    {
        return LocalDateTime.ofInstant(clock.instant(), RECONCILE_ZONE);
    }

    private static LocalDateTime toLocalDateTime(Instant instant)
    {
        return LocalDateTime.ofInstant(instant, RECONCILE_ZONE);
    }

    private static Instant toInstant(LocalDateTime localDateTime)
    {
        return localDateTime == null ? null : localDateTime.atZone(RECONCILE_ZONE).toInstant();
    }
}
