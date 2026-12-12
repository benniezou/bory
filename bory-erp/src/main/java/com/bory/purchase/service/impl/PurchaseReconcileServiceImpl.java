package com.bory.purchase.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.dto.PurchaseReconcileLine;
import com.bory.purchase.domain.dto.PurchaseReconcileReport;
import com.bory.purchase.mapper.PurchaseReconcileMapper;
import com.bory.purchase.service.IPurchaseReconcileService;

/**
 * 采购收货链路对账实现（BORY-12-0081；范式对齐 PurchaseStatsReportServiceImpl：
 * Mapper 只读聚合 + 服务层合成/口径拆分，不做任何写库）。
 * <p>
 * 差异分解恒等式（到货口径）：
 * gapTotal = sumArrival - sumPoReceived
 * = unlinkedArrival（收货明细未挂接订单行）
 * + (linkedArrival - linkedQualified)（口径差：legacy 订单行 received_qty 记合格量）
 * + Σ_cohort gapQualified（合格口径下各批次净残余差）。
 * 2026-12-29 aerps 只读实测：总差 160,596,800.216 中，口径差约 81%、
 * LEGACY 合格口径残余约 19%、未挂接 0.04%，APP 批次差异为 0——
 * 属迁移口径问题（同族 Q006），存量数据修复待业务裁定；
 * newDriftAlert 用于盯防修复冻结期之后的新漂移。
 */
@Service
public class PurchaseReconcileServiceImpl implements IPurchaseReconcileService
{
    private static final Logger log = LoggerFactory.getLogger(PurchaseReconcileServiceImpl.class);

    /** 行级差异默认容差，与 phase10 审计脚本 0.0001 口径一致 */
    private static final BigDecimal DEFAULT_TOLERANCE = new BigDecimal("0.0001");

    private static final int SAMPLE_LIMIT_MIN = 1;

    private static final int SAMPLE_LIMIT_MAX = 500;

    private static final String COHORT_LEGACY = "LEGACY";

    private static final String COHORT_APP = "APP";

    private final PurchaseReconcileMapper reconcileMapper;

    public PurchaseReconcileServiceImpl(PurchaseReconcileMapper reconcileMapper)
    {
        this.reconcileMapper = reconcileMapper;
    }

    @Override
    public PurchaseReconcileReport reconcileReceiptChain(BigDecimal tolerance, int sampleLimit)
    {
        BigDecimal tol = normalizeTolerance(tolerance);
        int limit = normalizeSampleLimit(sampleLimit);

        Map<String, Object> totals = reconcileMapper.selectReceiptChainTotals();
        if (totals == null)
        {
            throw new ServiceException("收货链路对账总量查询无结果");
        }
        List<Map<String, Object>> buckets = reconcileMapper.selectCohortBuckets(tol);

        PurchaseReconcileReport report = new PurchaseReconcileReport();
        report.setTolerance(tol);
        BigDecimal sumReceived = decimal(totals, "sumPoReceived");
        BigDecimal sumArrival = decimal(totals, "sumArrival");
        BigDecimal sumQualified = decimal(totals, "sumQualified");
        BigDecimal unlinkedArrival = decimal(totals, "unlinkedArrival");
        BigDecimal unlinkedQualified = decimal(totals, "unlinkedQualified");
        report.setSumPoReceived(sumReceived);
        report.setSumArrival(sumArrival);
        report.setSumQualified(sumQualified);
        report.setUnlinkedReceiptItems(lng(totals, "unlinkedCount"));
        report.setUnlinkedArrival(unlinkedArrival);
        report.setUnlinkedQualified(unlinkedQualified);

        BigDecimal gapTotal = sumArrival.subtract(sumReceived);
        report.setGapTotal(gapTotal);
        BigDecimal gapLinked = gapTotal.subtract(unlinkedArrival);
        report.setGapLinked(gapLinked);
        // 挂接部分的到货/合格口径差 = 已挂接到货合计 - 已挂接合格合计
        BigDecimal gapBasis = sumArrival.subtract(unlinkedArrival)
                .subtract(sumQualified.subtract(unlinkedQualified));
        report.setGapBasis(gapBasis);

        Map<String, Object> legacy = pickBucket(buckets, COHORT_LEGACY);
        Map<String, Object> app = pickBucket(buckets, COHORT_APP);
        report.setLegacyArrivalMismatchLines(lng(legacy, "arrivalMismatchLines"));
        report.setLegacyQualifiedMismatchLines(lng(legacy, "qualifiedMismatchLines"));
        report.setLegacyGapQualified(decimal(legacy, "gapQualified"));
        report.setLegacyOrphanArrival(decimal(legacy, "orphanArrival"));
        report.setLegacyCrossArrival(decimal(legacy, "crossArrival"));
        report.setAppArrivalMismatchLines(lng(app, "arrivalMismatchLines"));
        report.setAppQualifiedMismatchLines(lng(app, "qualifiedMismatchLines"));
        report.setAppGapArrival(decimal(app, "gapArrival"));
        report.setAppGapQualified(decimal(app, "gapQualified"));

        // 哨兵：新系统批次出现任一到货口径差异即报警。应用写入路径
        // （PurchaseReceiptServiceImpl 创建/删除回写）按到货量增减 received_qty，
        // APP 批次两侧恒等；一旦漂移说明写入链路或数据被旁路修改。
        boolean alert = report.getAppArrivalMismatchLines() > 0;
        report.setNewDriftAlert(alert);

        // 恒等式自检：分桶缺口与总量缺口偏差超容差仅告警不失败（并发窗口内允许微差）
        BigDecimal identityResidual = gapLinked
                .subtract(gapBasis.add(report.getLegacyGapQualified()).add(report.getAppGapQualified()));
        if (identityResidual.abs().compareTo(tol) > 0)
        {
            log.warn("收货链路对账恒等式残差超容差, residual={}, tolerance={}", identityResidual, tol);
        }

        for (Map<String, Object> row : nullSafe(reconcileMapper.selectMismatchSample(tol, limit)))
        {
            report.getMismatchSample().add(toLine(row));
        }
        report.setUnlinkedSample(new ArrayList<>(
                nullSafe(reconcileMapper.selectUnlinkedReceiptItems(limit))));

        log.info("收货链路对账完成: gapTotal={}, gapBasis={}, legacyQualifiedLines={}, "
                        + "appQualifiedLines={}, unlinked={}, newDriftAlert={}",
                report.getGapTotal(), report.getGapBasis(), report.getLegacyQualifiedMismatchLines(),
                report.getAppQualifiedMismatchLines(), report.getUnlinkedReceiptItems(), alert);
        return report;
    }

    private static BigDecimal normalizeTolerance(BigDecimal tolerance)
    {
        if (tolerance == null)
        {
            return DEFAULT_TOLERANCE;
        }
        if (tolerance.signum() <= 0)
        {
            throw new ServiceException("对账容差必须大于 0");
        }
        return tolerance;
    }

    private static int normalizeSampleLimit(int sampleLimit)
    {
        if (sampleLimit < SAMPLE_LIMIT_MIN || sampleLimit > SAMPLE_LIMIT_MAX)
        {
            throw new ServiceException("样本上限须在 " + SAMPLE_LIMIT_MIN + "-" + SAMPLE_LIMIT_MAX + " 之间");
        }
        return sampleLimit;
    }

    private static Map<String, Object> pickBucket(List<Map<String, Object>> buckets, String cohort)
    {
        if (buckets != null)
        {
            for (Map<String, Object> row : buckets)
            {
                if (row != null && cohort.equals(str(row, "cohort")))
                {
                    return row;
                }
            }
        }
        return Map.of();
    }

    private static PurchaseReconcileLine toLine(Map<String, Object> row)
    {
        PurchaseReconcileLine line = new PurchaseReconcileLine();
        BigDecimal received = decimal(row, "receivedQty");
        BigDecimal arrival = decimal(row, "arrivalSum");
        BigDecimal qualified = decimal(row, "qualifiedSum");
        line.setPoItemId(longVal(row, "poItemId"));
        line.setPoId(longVal(row, "poId"));
        Object lineNo = row.get("lineNo");
        line.setLineNo(lineNo == null ? null : ((Number) lineNo).intValue());
        line.setMaterialCode(str(row, "materialCode"));
        line.setCohort(str(row, "cohort"));
        line.setReceivedQty(received);
        line.setArrivalSum(arrival);
        line.setQualifiedSum(qualified);
        line.setOrphanArrivalSum(decimal(row, "orphanArrivalSum"));
        line.setCrossArrivalSum(decimal(row, "crossArrivalSum"));
        line.setGapArrival(arrival.subtract(received));
        line.setGapQualified(qualified.subtract(received));
        line.setReceiptItemCount(lng(row, "receiptItemCount"));
        return line;
    }

    private static List<Map<String, Object>> nullSafe(List<Map<String, Object>> rows)
    {
        return rows == null ? List.of() : rows;
    }

    private static String str(Map<String, Object> row, String key)
    {
        Object v = row.get(key);
        return v == null ? null : v.toString();
    }

    private static BigDecimal decimal(Map<String, Object> row, String key)
    {
        Object v = row.get(key);
        if (v == null)
        {
            return BigDecimal.ZERO;
        }
        return v instanceof BigDecimal ? (BigDecimal) v : new BigDecimal(v.toString());
    }

    private static long lng(Map<String, Object> row, String key)
    {
        Long v = longVal(row, key);
        return v == null ? 0L : v;
    }

    private static Long longVal(Map<String, Object> row, String key)
    {
        Object v = row.get(key);
        return v == null ? null : ((Number) v).longValue();
    }
}
