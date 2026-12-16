package com.bory.mes.production.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.dto.MaterialConsumptionLine;
import com.bory.mes.production.domain.dto.MaterialConsumptionReport;
import com.bory.mes.production.domain.dto.MaterialConsumptionShortageLine;
import com.bory.mes.production.domain.dto.ProductionExecutionLine;
import com.bory.mes.production.domain.dto.ProductionExecutionReport;
import com.bory.mes.production.domain.dto.ProductionQualityLine;
import com.bory.mes.production.domain.dto.ProductionQualityReport;
import com.bory.mes.production.mapper.ProductionStatsMapper;
import com.bory.mes.production.service.IProductionStatsReportService;
import org.springframework.stereotype.Service;

/**
 * 生产统计报表服务实现（BORY-12-0182 首批三指标，范式对齐采购统计
 * PurchaseStatsReportServiceImpl：Mapper 只读聚合 + 服务层合并/比率计算）。
 * <p>
 * 数量统一 4 位小数（对齐 production_order_material 数量列 decimal(18,4) 与
 * ProductionOrderServiceImpl:157「数量统一保留 4 位小数，单耗保留 6 位」口径），
 * 工时 2 位（work_hours decimal(10,2)）、比率 0-100 百分数 2 位；
 * 分母 0 的比率返回 null，缺失/不可归属一律单列计数，不静默当 0。
 * 软删口径 del_flag='0' 与 ProductionOrderMapper.xml / ProductionOrderMaterialMapper.xml 一致。
 */
@Service
public class ProductionStatsReportServiceImpl implements IProductionStatsReportService
{
    private static final int QTY_SCALE = 4;

    private static final int HOURS_SCALE = 2;

    private static final int RATE_SCALE = 2;

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private static final String GRAN_DAY = "DAY";

    private static final String GRAN_MONTH = "MONTH";

    private static final String DAY_FORMAT = "%Y-%m-%d";

    private static final String MONTH_FORMAT = "%Y-%m";

    /** DAY 粒度最长窗口（天），防止误传全量区间拖库 */
    private static final int DAY_MAX_SPAN = 366;

    /** MONTH 粒度最长窗口（月） */
    private static final int MONTH_MAX_SPAN = 120;

    /** 物料消耗行返回上限（超出置 truncated，合计仍按全量） */
    private static final int MATERIAL_ROW_LIMIT = 500;

    /** 差异工单号展示上限 */
    private static final int DIFF_MO_NO_LIMIT = 20;

    private final ProductionStatsMapper statsMapper;

    public ProductionStatsReportServiceImpl(ProductionStatsMapper statsMapper)
    {
        this.statsMapper = statsMapper;
    }

    @Override
    public ProductionQualityReport qualityStats(LocalDate beginDate, LocalDate endDate,
            String granularity, Long workshopSiteId)
    {
        String gran = normalizeGranularity(granularity);
        String fmt = validateWindow(beginDate, endDate, gran);
        LocalDate endExclusive = endDate.plusDays(1);

        Map<String, ProductionQualityLine> lines = new LinkedHashMap<>();
        for (String period : periodKeys(beginDate, endDate, gran))
        {
            ProductionQualityLine line = new ProductionQualityLine();
            line.setPeriod(period);
            lines.put(period, line);
        }
        for (Map<String, Object> row : statsMapper.selectQualityByPeriod(
                beginDate, endExclusive, fmt, workshopSiteId))
        {
            ProductionQualityLine line = lines.get(toText(row.get("period")));
            if (line == null)
            {
                continue;
            }
            line.setReportRows(toLong(row.get("reportRows")));
            line.setQualifiedQty(qty(row.get("qualifiedQty")));
            line.setScrapQty(qty(row.get("scrapQty")));
            line.setWorkHours(hours(row.get("workHours")));
            line.setNullQualifiedRows(toLong(row.get("nullQualifiedRows")));
            line.setNullScrapRows(toLong(row.get("nullScrapRows")));
            line.setOrphanReportRows(toLong(row.get("orphanReportRows")));
            line.setUnknownWorkshopRows(toLong(row.get("unknownWorkshopRows")));
        }

        List<ProductionQualityLine> workshopRows = new ArrayList<>();
        for (Map<String, Object> row : statsMapper.selectQualityByWorkshop(
                beginDate, endExclusive, workshopSiteId))
        {
            workshopRows.add(workshopLine(row));
        }

        long unattributedDiff = 0L;
        Map<String, List<String>> diffNos = new LinkedHashMap<>();
        for (Map<String, Object> row : statsMapper.selectCompletedDiffOrders(
                beginDate, endExclusive, workshopSiteId))
        {
            LocalDate attributed = diffAttributionDate(row.get("lastReportTime"),
                    row.get("actualEndTime"));
            ProductionQualityLine line = attributed == null ? null : lines.get(periodKey(attributed, gran));
            if (line == null)
            {
                // 无法归期不并入期间行，但车间维度仍要承接，不静默丢
                unattributedDiff++;
            }
            else
            {
                line.setCompletedDiffOrders(line.getCompletedDiffOrders() + 1L);
                BigDecimal diff = qty(row.get("completedQty"))
                        .subtract(qty(row.get("reportedQualifiedQty"))).abs();
                line.setCompletedDiffQty(qty(line.getCompletedDiffQty().add(diff)));
                diffNos.computeIfAbsent(line.getPeriod(), k -> new ArrayList<>()).add(toText(row.get("moNo")));
            }
            attributeWorkshopDiff(workshopRows, row);
        }
        for (ProductionQualityLine line : lines.values())
        {
            line.setCompletedDiffMoNos(joinMoNos(diffNos.get(line.getPeriod())));
            fillRates(line);
        }

        ProductionQualityReport report = new ProductionQualityReport();
        report.setBeginDate(beginDate);
        report.setEndDate(endDate);
        report.setGranularity(gran);
        report.setWorkshopSiteId(workshopSiteId);
        List<ProductionQualityLine> rows = new ArrayList<>(lines.values());
        report.setRows(rows);
        report.setWorkshopRows(workshopRows);
        long totalRows = 0L;
        BigDecimal totalQualified = BigDecimal.ZERO;
        BigDecimal totalScrap = BigDecimal.ZERO;
        BigDecimal totalHours = BigDecimal.ZERO;
        long totalDiff = unattributedDiff;
        for (ProductionQualityLine line : rows)
        {
            totalRows += line.getReportRows();
            totalQualified = totalQualified.add(line.getQualifiedQty());
            totalScrap = totalScrap.add(line.getScrapQty());
            totalHours = totalHours.add(line.getWorkHours());
            totalDiff += line.getCompletedDiffOrders();
        }
        report.setTotalReportRows(totalRows);
        report.setTotalQualifiedQty(qty(totalQualified));
        report.setTotalScrapQty(qty(totalScrap));
        report.setTotalWorkHours(hours(totalHours));
        report.setOverallQualifiedRate(rate(totalQualified, totalQualified.add(totalScrap)));
        report.setOverallScrapRate(rate(totalScrap, totalQualified.add(totalScrap)));
        report.setTotalCompletedDiffOrders(totalDiff);
        report.setUnattributedDiffOrders(unattributedDiff);
        report.setNote("合格/报废取报工（report_time 归期；报工是合格数的唯一事实来源，"
                + "工单 actual_end_time 现网大面积为空故不作主口径）；"
                + "合格率/报废率分母=合格+报废，为 0 的期间返回 null 而非 0；"
                + "差异工单=工单完成数≠全历史报工合格数（剔已作废），按末次报工/实际完工时间归期，"
                + "车间维度行含车间未维护（workshopSiteId=null）与孤儿报工单列，不静默归并");
        return report;
    }

    @Override
    public ProductionExecutionReport executionAttainment(LocalDate beginDate, LocalDate endDate,
            String granularity, Long workshopSiteId)
    {
        String gran = normalizeGranularity(granularity);
        String fmt = validateWindow(beginDate, endDate, gran);
        LocalDate endExclusive = endDate.plusDays(1);

        Map<String, ProductionExecutionLine> lines = new LinkedHashMap<>();
        for (String period : periodKeys(beginDate, endDate, gran))
        {
            ProductionExecutionLine line = new ProductionExecutionLine();
            line.setPeriod(period);
            lines.put(period, line);
        }

        long unattributedOrders = 0L;
        long unattributedCancelled = 0L;
        for (Map<String, Object> row : statsMapper.selectExecutionByPeriod(
                beginDate, endExclusive, fmt, workshopSiteId))
        {
            String period = toText(row.get("period"));
            ProductionExecutionLine line = lines.get(period);
            long cancelled = toLong(row.get("cancelledOrders"));
            long draft = toLong(row.get("draftOrders"));
            long zeroPlan = toLong(row.get("zeroPlanOrders"));
            long completed = toLong(row.get("completedOrders"));
            long onTime = toLong(row.get("onTimeCompletedOrders"));
            long late = toLong(row.get("lateCompletedOrders"));
            long noEnd = toLong(row.get("completedNoEndOrders"));
            long partial = toLong(row.get("partialCompletedOrders"));
            long inWork = toLong(row.get("inWorkOrders"));
            long other = toLong(row.get("otherStatusOrders"));
            if (line == null)
            {
                // plan_end_date 为 NULL 的归期行（period 空）与窗口外脏行：可考核部分单列
                unattributedOrders += completed + partial + inWork + other;
                unattributedCancelled += cancelled;
                continue;
            }
            line.setCancelledOrders(cancelled);
            line.setDraftOrders(draft);
            line.setZeroPlanOrders(zeroPlan);
            line.setCompletedOrders(completed);
            line.setOnTimeCompletedOrders(onTime);
            line.setLateCompletedOrders(late);
            line.setCompletedNoEndOrders(noEnd);
            line.setPartialCompletedOrders(partial);
            line.setInWorkOrders(inWork);
            line.setOtherStatusOrders(other);
            long denominator = completed + partial + inWork + other;
            line.setDenominatorOrders(denominator);
            line.setPlanQty(qty(row.get("planQty")));
            line.setCompletedQty(qty(row.get("completedQty")));
            line.setQtyAchievementRate(rate(line.getCompletedQty(), line.getPlanQty()));
            line.setOrderAchievementRate(denominator == 0L ? null
                    : pct(completed, denominator));
        }

        ProductionExecutionReport report = new ProductionExecutionReport();
        report.setBeginDate(beginDate);
        report.setEndDate(endDate);
        report.setGranularity(gran);
        report.setWorkshopSiteId(workshopSiteId);
        List<ProductionExecutionLine> rows = new ArrayList<>(lines.values());
        report.setRows(rows);
        long totalDenominator = 0L;
        long totalCompleted = 0L;
        BigDecimal totalPlan = BigDecimal.ZERO;
        BigDecimal totalCompletedQty = BigDecimal.ZERO;
        for (ProductionExecutionLine line : rows)
        {
            totalDenominator += line.getDenominatorOrders();
            totalCompleted += line.getCompletedOrders();
            totalPlan = totalPlan.add(line.getPlanQty());
            totalCompletedQty = totalCompletedQty.add(line.getCompletedQty());
        }
        report.setTotalDenominatorOrders(totalDenominator);
        report.setTotalCompletedOrders(totalCompleted);
        report.setUnattributedOrders(unattributedOrders);
        report.setUnattributedCancelledOrders(unattributedCancelled);
        report.setTotalPlanQty(qty(totalPlan));
        report.setTotalCompletedQty(qty(totalCompletedQty));
        report.setOverallQtyAchievementRate(rate(totalCompletedQty, totalPlan));
        report.setOverallOrderAchievementRate(totalDenominator == 0L ? null
                : pct(totalCompleted, totalDenominator));
        report.setNote("归期=计划完工日 plan_end_date；分母=未删除、非作废（CANCELLED）、非未下达（DRAFT）"
                + "且 plan_qty>0 的工单；作废/未下达/无计划量分别单列不入分母；"
                + "已完工但实际完工日为空无法证实按期，计入完工但单列 completedNoEndOrders；"
                + "plan_end_date 为 NULL 的工单计入 unattributedOrders 单列；比率分母 0 返回 null");
        return report;
    }

    @Override
    public MaterialConsumptionReport materialConsumption(LocalDate beginDate, LocalDate endDate,
            Long workshopSiteId)
    {
        validatePlainWindow(beginDate, endDate, "物料消耗");
        LocalDate endExclusive = endDate.plusDays(1);

        List<MaterialConsumptionLine> rows = new ArrayList<>();
        long totalLines = 0L;
        BigDecimal totalRequired = BigDecimal.ZERO;
        BigDecimal totalIssued = BigDecimal.ZERO;
        BigDecimal totalReturned = BigDecimal.ZERO;
        BigDecimal totalExpected = BigDecimal.ZERO;
        for (Map<String, Object> row : statsMapper.selectMaterialConsumption(
                beginDate, endExclusive, workshopSiteId))
        {
            MaterialConsumptionLine line = new MaterialConsumptionLine();
            line.setMaterialId(toLongOrNull(row.get("materialId")));
            line.setMaterialCode(toText(row.get("materialCode")));
            line.setMaterialName(toText(row.get("materialName")));
            line.setBaseUom(toText(row.get("baseUom")));
            line.setLineCount(toLong(row.get("lineCount")));
            line.setRequiredQty(qty(row.get("requiredQty")));
            line.setReturnedQty(qty(row.get("returnedQty")));
            line.setIssuedQty(qty(row.get("issuedQty")));
            line.setExpectedQty(qty(line.getRequiredQty().subtract(line.getReturnedQty())));
            line.setVarianceQty(qty(line.getIssuedQty().subtract(line.getExpectedQty())));
            line.setConsumptionRate(rate(line.getIssuedQty(), line.getExpectedQty()));
            totalLines += line.getLineCount();
            totalRequired = totalRequired.add(line.getRequiredQty());
            totalIssued = totalIssued.add(line.getIssuedQty());
            totalReturned = totalReturned.add(line.getReturnedQty());
            totalExpected = totalExpected.add(line.getExpectedQty());
            rows.add(line);
        }

        MaterialConsumptionReport report = new MaterialConsumptionReport();
        report.setBeginDate(beginDate);
        report.setEndDate(endDate);
        report.setWorkshopSiteId(workshopSiteId);
        report.setTotalLineCount(totalLines);
        report.setTotalRequiredQty(qty(totalRequired));
        report.setTotalIssuedQty(qty(totalIssued));
        report.setTotalReturnedQty(qty(totalReturned));
        report.setTotalExpectedQty(qty(totalExpected));
        report.setTotalVarianceQty(qty(totalIssued.subtract(totalExpected)));
        report.setOverallConsumptionRate(rate(totalIssued, totalExpected));
        report.setTotalOrderCount(statsMapper.countConsumptionOrders(beginDate, endExclusive, workshopSiteId));
        report.setOrderWithoutMaterialCount(statsMapper.selectOrderWithoutMaterialCount(
                beginDate, endExclusive, workshopSiteId));

        for (Map<String, Object> row : statsMapper.selectOrphanMaterialRows())
        {
            report.setUnmatchedLineCount(toLong(row.get("orphanRows")));
            // 孤儿行需求量单列展示，不并入合计
            report.setUnmatchedRequiredQty(qty(row.get("orphanRequiredQty")));
            break;
        }

        List<MaterialConsumptionShortageLine> shortageRows = new ArrayList<>();
        for (Map<String, Object> row : statsMapper.selectMaterialShortage(
                beginDate, endExclusive, workshopSiteId))
        {
            MaterialConsumptionShortageLine line = new MaterialConsumptionShortageLine();
            line.setMaterialId(toLongOrNull(row.get("materialId")));
            line.setMaterialCode(toText(row.get("materialCode")));
            line.setMaterialName(toText(row.get("materialName")));
            line.setBaseUom(toText(row.get("baseUom")));
            line.setShortageOrderCount(toLong(row.get("shortageOrderCount")));
            line.setShortageQty(qty(row.get("shortageQty")));
            shortageRows.add(line);
        }
        report.setShortageRows(shortageRows);

        if (rows.size() > MATERIAL_ROW_LIMIT)
        {
            report.setRows(new ArrayList<>(rows.subList(0, MATERIAL_ROW_LIMIT)));
            report.setTruncated(true);
        }
        else
        {
            report.setRows(rows);
        }
        report.setNote("窗口=工单计划完工日 plan_end_date 落窗；应耗=需求−退料、差额=实发−应耗"
                + "（未领数量口径，与 ProductionOrderMaterial 查询侧一致）；"
                + "关联不到未删除工单的用料行计入 unmatchedLineCount（其需求量不并入合计）、"
                + "无用料明细的工单计入 orderWithoutMaterialCount，均不静默丢；"
                + "消耗率分母（应耗）为 0 的物料返回 null");
        return report;
    }

    // ---------- 私有装配 ----------

    private static ProductionQualityLine workshopLine(Map<String, Object> row)
    {
        ProductionQualityLine line = new ProductionQualityLine();
        line.setWorkshopSiteId(toLongOrNull(row.get("workshopSiteId")));
        line.setWorkshopSiteCode(toText(row.get("workshopSiteCode")));
        line.setWorkshopSiteName(toText(row.get("workshopSiteName")));
        line.setReportRows(toLong(row.get("reportRows")));
        line.setQualifiedQty(qty(row.get("qualifiedQty")));
        line.setScrapQty(qty(row.get("scrapQty")));
        line.setWorkHours(hours(row.get("workHours")));
        line.setOrphanReportRows(toLong(row.get("orphanReportRows")));
        line.setDiffReportRows(toLong(row.get("diffReportRows")));
        fillRates(line);
        return line;
    }

    private static void fillRates(ProductionQualityLine line)
    {
        BigDecimal total = line.getQualifiedQty().add(line.getScrapQty());
        line.setReportedTotalQty(qty(total));
        line.setQualifiedRate(rate(line.getQualifiedQty(), total));
        line.setScrapRate(rate(line.getScrapQty(), total));
    }

    /** 差异工单归车间维行：车间无对应行时补一行（仅差异计数，报工聚合为 0） */
    private static void attributeWorkshopDiff(List<ProductionQualityLine> workshopRows,
            Map<String, Object> diffRow)
    {
        Long workshopId = toLongOrNull(diffRow.get("workshopSiteId"));
        for (ProductionQualityLine line : workshopRows)
        {
            boolean same = workshopId == null ? line.getWorkshopSiteId() == null
                    : workshopId.equals(line.getWorkshopSiteId());
            if (same)
            {
                line.setCompletedDiffOrders(line.getCompletedDiffOrders() + 1L);
                line.setCompletedDiffQty(qty(line.getCompletedDiffQty().add(
                        qty(diffRow.get("completedQty")).subtract(qty(diffRow.get("reportedQualifiedQty"))).abs())));
                return;
            }
        }
        ProductionQualityLine created = new ProductionQualityLine();
        created.setWorkshopSiteId(workshopId);
        created.setCompletedDiffOrders(1L);
        created.setCompletedDiffQty(qty(diffRow.get("completedQty"))
                .subtract(qty(diffRow.get("reportedQualifiedQty"))).abs());
        fillRates(created);
        workshopRows.add(created);
    }

    /** 归期：末次报工时间优先，缺失回退实际完工时间，两者皆空返回 null（单列） */
    private static LocalDate diffAttributionDate(Object lastReportTime, Object actualEndTime)
    {
        LocalDate fromReport = toLocalDateOrNull(lastReportTime);
        return fromReport != null ? fromReport : toLocalDateOrNull(actualEndTime);
    }

    private static String joinMoNos(List<String> nos)
    {
        if (nos == null || nos.isEmpty())
        {
            return null;
        }
        int cap = Math.min(nos.size(), DIFF_MO_NO_LIMIT);
        String joined = String.join(",", nos.subList(0, cap));
        return nos.size() > cap ? joined + "…" : joined;
    }

    private static String normalizeGranularity(String granularity)
    {
        if (granularity == null || granularity.isBlank())
        {
            return GRAN_MONTH;
        }
        String gran = granularity.trim().toUpperCase();
        if (!GRAN_DAY.equals(gran) && !GRAN_MONTH.equals(gran))
        {
            throw new ServiceException("聚合粒度仅支持 DAY 或 MONTH");
        }
        return gran;
    }

    /** 校验日期区间与窗口长度，返回白名单化的 DATE_FORMAT 串 */
    private static String validateWindow(LocalDate beginDate, LocalDate endDate, String gran)
    {
        if (beginDate == null || endDate == null)
        {
            throw new ServiceException("统计报表起止日期不能为空");
        }
        if (beginDate.isAfter(endDate))
        {
            throw new ServiceException("起始日期不能晚于结束日期");
        }
        if (GRAN_DAY.equals(gran))
        {
            if (ChronoUnit.DAYS.between(beginDate, endDate) + 1 > DAY_MAX_SPAN)
            {
                throw new ServiceException("DAY 粒度窗口最长 " + DAY_MAX_SPAN + " 天，请改用 MONTH");
            }
            return DAY_FORMAT;
        }
        if (ChronoUnit.MONTHS.between(YearMonth.from(beginDate), YearMonth.from(endDate)) + 1
                > MONTH_MAX_SPAN)
        {
            throw new ServiceException("MONTH 粒度窗口最长 " + MONTH_MAX_SPAN + " 个月");
        }
        return MONTH_FORMAT;
    }

    /** 无粒度参数报表的窗口校验（与 DAY 上限同口径） */
    private static void validatePlainWindow(LocalDate beginDate, LocalDate endDate, String name)
    {
        if (beginDate == null || endDate == null)
        {
            throw new ServiceException(name + "报表起止日期不能为空");
        }
        if (beginDate.isAfter(endDate))
        {
            throw new ServiceException("起始日期不能晚于结束日期");
        }
        if (ChronoUnit.DAYS.between(beginDate, endDate) + 1 > DAY_MAX_SPAN)
        {
            throw new ServiceException(name + "报表窗口最长 " + DAY_MAX_SPAN + " 天");
        }
    }

    /** 生成窗口内全期间键（空档期间保留零值行，保证趋势连续可读） */
    private static List<String> periodKeys(LocalDate beginDate, LocalDate endDate, String gran)
    {
        List<String> keys = new ArrayList<>();
        if (GRAN_DAY.equals(gran))
        {
            for (LocalDate day = beginDate; !day.isAfter(endDate); day = day.plusDays(1))
            {
                keys.add(day.toString());
            }
            return keys;
        }
        for (YearMonth month = YearMonth.from(beginDate);
                !month.isAfter(YearMonth.from(endDate)); month = month.plusMonths(1))
        {
            keys.add(month.toString());
        }
        return keys;
    }

    /** 日期 → 与 DATE_FORMAT(#{periodFormat}) 一致的期间键 */
    private static String periodKey(LocalDate date, String gran)
    {
        return GRAN_DAY.equals(gran) ? date.toString() : YearMonth.from(date).toString();
    }

    /** 比率 = 分子/分母 × 100，2 位小数；分母为 0 或 null 返回 null（宁缺毋假） */
    private static BigDecimal rate(BigDecimal numerator, BigDecimal denominator)
    {
        if (denominator == null || denominator.signum() == 0)
        {
            return null;
        }
        return numerator.multiply(HUNDRED).divide(denominator, RATE_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal pct(long numerator, long denominator)
    {
        return BigDecimal.valueOf(numerator)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(denominator), RATE_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal qty(Object value)
    {
        return decimal(value).setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal hours(Object value)
    {
        return decimal(value).setScale(HOURS_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal decimal(Object value)
    {
        if (value == null)
        {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal)
        {
            return decimal;
        }
        return new BigDecimal(value.toString());
    }

    private static long toLong(Object value)
    {
        if (value == null)
        {
            return 0L;
        }
        if (value instanceof Number number)
        {
            return number.longValue();
        }
        return Long.parseLong(value.toString());
    }

    private static Long toLongOrNull(Object value)
    {
        return value == null ? null : Long.valueOf(toLong(value));
    }

    private static LocalDate toLocalDateOrNull(Object value)
    {
        if (value == null)
        {
            return null;
        }
        if (value instanceof LocalDate localDate)
        {
            return localDate;
        }
        if (value instanceof java.sql.Date sqlDate)
        {
            return sqlDate.toLocalDate();
        }
        if (value instanceof java.sql.Timestamp timestamp)
        {
            return timestamp.toLocalDateTime().toLocalDate();
        }
        if (value instanceof LocalDateTime localDateTime)
        {
            return localDateTime.toLocalDate();
        }
        return LocalDate.parse(value.toString());
    }

    private static String toText(Object value)
    {
        return value == null ? "" : value.toString();
    }
}
