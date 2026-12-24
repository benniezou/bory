package com.bory.purchase.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.dto.PurchaseAmountTrendLine;
import com.bory.purchase.domain.dto.PurchaseAmountTrendReport;
import com.bory.purchase.domain.dto.PurchaseDeliveryOnTimeLine;
import com.bory.purchase.domain.dto.PurchaseDeliveryOnTimeReport;
import com.bory.purchase.domain.dto.PurchasePriceChangeLine;
import com.bory.purchase.domain.dto.PurchasePriceChangeReport;
import com.bory.purchase.mapper.PurchaseStatsMapper;
import com.bory.purchase.service.IPurchaseStatsReportService;
import org.springframework.stereotype.Service;

/**
 * 采购统计报表服务实现（BORY-12-0149 首批三指标，范式对齐存货收发存
 * StockMovementReportServiceImpl：Mapper 只读聚合 + 服务层合并/比率计算）。
 * <p>
 * 口径详见接口与 DTO 注释：金额侧对 NULL 金额/NULL 汇率单列计数、不谎报为 0；
 * 及时率分母含超期部分到货与超期未到货、剔已关闭与未到期；价格取 supplier_price
 * ACTIVE 序列（剔除有效期倒挂存量行），按月月末时点价做环比，仅输出发生调价的期间。
 */
@Service
public class PurchaseStatsReportServiceImpl implements IPurchaseStatsReportService
{
    private static final int AMOUNT_SCALE = 2;

    private static final int PRICE_SCALE = 6;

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

    private final PurchaseStatsMapper statsMapper;

    public PurchaseStatsReportServiceImpl(PurchaseStatsMapper statsMapper)
    {
        this.statsMapper = statsMapper;
    }

    @Override
    public PurchaseAmountTrendReport amountTrend(LocalDate beginDate, LocalDate endDate,
            String granularity, Long supplierId)
    {
        String gran = normalizeGranularity(granularity);
        String fmt = validateWindow(beginDate, endDate, gran);

        Map<String, PurchaseAmountTrendLine> lines = new LinkedHashMap<>();
        for (String period : periodKeys(beginDate, endDate, gran))
        {
            PurchaseAmountTrendLine line = new PurchaseAmountTrendLine();
            line.setPeriod(period);
            line.setOrderAmount(amount(BigDecimal.ZERO));
            line.setReceiptAmount(amount(BigDecimal.ZERO));
            lines.put(period, line);
        }

        long orderMissing = 0L;
        for (Map<String, Object> row : statsMapper.selectOrderAmountByPeriod(
                beginDate, endDate, fmt, supplierId))
        {
            PurchaseAmountTrendLine line = lines.get(toText(row.get("period")));
            if (line == null)
            {
                continue;
            }
            line.setOrderAmount(amount(row.get("orderAmount")));
            line.setOrderCount(toLong(row.get("orderCount")));
            line.setOrderMissingAmountCount(toLong(row.get("missingAmountRows")));
            orderMissing += line.getOrderMissingAmountCount();
        }

        long receiptMissingAmount = 0L;
        long receiptMissingRate = 0L;
        for (Map<String, Object> row : statsMapper.selectReceiptAmountByPeriod(
                beginDate, endDate, fmt, supplierId))
        {
            PurchaseAmountTrendLine line = lines.get(toText(row.get("period")));
            if (line == null)
            {
                continue;
            }
            line.setReceiptAmount(amount(row.get("receiptAmount")));
            line.setReceiptCount(toLong(row.get("receiptCount")));
            line.setReceiptMissingAmountCount(toLong(row.get("missingAmountRows")));
            line.setReceiptMissingRateCount(toLong(row.get("missingRateRows")));
            receiptMissingAmount += line.getReceiptMissingAmountCount();
            receiptMissingRate += line.getReceiptMissingRateCount();
        }

        PurchaseAmountTrendReport report = new PurchaseAmountTrendReport();
        report.setBeginDate(beginDate);
        report.setEndDate(endDate);
        report.setGranularity(gran);
        List<PurchaseAmountTrendLine> rows = new ArrayList<>(lines.values());
        report.setRows(rows);
        BigDecimal totalOrder = BigDecimal.ZERO;
        BigDecimal totalReceipt = BigDecimal.ZERO;
        for (PurchaseAmountTrendLine row : rows)
        {
            totalOrder = totalOrder.add(row.getOrderAmount());
            totalReceipt = totalReceipt.add(row.getReceiptAmount());
        }
        report.setTotalOrderAmount(amount(totalOrder));
        report.setTotalReceiptAmount(amount(totalReceipt));
        report.setOrderMissingAmountRows(orderMissing);
        report.setReceiptMissingAmountRows(receiptMissingAmount);
        report.setReceiptMissingRateRows(receiptMissingRate);
        report.setNote("下单金额=已生效订单按下单日汇总；收货金额=已入库收货单按收货日汇总（本币价税合计）；"
                + "金额为 NULL 的单据不计入合计、缺汇率单据单列计数，请结合缺行数字判读趋势");
        return report;
    }

    @Override
    public PurchaseDeliveryOnTimeReport deliveryOnTime(LocalDate beginDate, LocalDate endDate,
            String granularity, Long supplierId)
    {
        String gran = normalizeGranularity(granularity);
        String fmt = validateWindow(beginDate, endDate, gran);
        LocalDate today = LocalDate.now();
        LocalDate asOfDate = endDate.isAfter(today) ? today : endDate;

        Map<String, PurchaseDeliveryOnTimeLine> lines = new LinkedHashMap<>();
        for (String period : periodKeys(beginDate, endDate, gran))
        {
            PurchaseDeliveryOnTimeLine line = new PurchaseDeliveryOnTimeLine();
            line.setPeriod(period);
            lines.put(period, line);
        }
        for (Map<String, Object> row : statsMapper.selectDeliveryOnTimeByPeriod(
                beginDate, endDate, fmt, asOfDate, supplierId))
        {
            PurchaseDeliveryOnTimeLine line = lines.get(toText(row.get("period")));
            if (line == null)
            {
                continue;
            }
            line.setOnTimeLines(toLong(row.get("onTimeLines")));
            line.setLateLines(toLong(row.get("lateLines")));
            line.setUnknownDoneLines(toLong(row.get("unknownDoneLines")));
            line.setPartialOpenLines(toLong(row.get("partialOpenLines")));
            line.setOverdueNoneLines(toLong(row.get("overdueNoneLines")));
            line.setNotDueLines(toLong(row.get("notDueLines")));
            line.setClosedLines(toLong(row.get("closedLines")));
        }

        PurchaseDeliveryOnTimeReport report = new PurchaseDeliveryOnTimeReport();
        report.setBeginDate(beginDate);
        report.setEndDate(endDate);
        report.setGranularity(gran);
        report.setAsOfDate(asOfDate);
        long due = 0L;
        long onTime = 0L;
        long late = 0L;
        long partialOpen = 0L;
        long overdueNone = 0L;
        long unknownDone = 0L;
        long notDue = 0L;
        long closed = 0L;
        List<PurchaseDeliveryOnTimeLine> rows = new ArrayList<>(lines.values());
        for (PurchaseDeliveryOnTimeLine line : rows)
        {
            long periodDue = line.getOnTimeLines() + line.getLateLines()
                    + line.getPartialOpenLines() + line.getOverdueNoneLines();
            line.setDueLines(periodDue);
            line.setOnTimeRate(periodDue == 0L ? null : pct(line.getOnTimeLines(), periodDue));
            due += periodDue;
            onTime += line.getOnTimeLines();
            late += line.getLateLines();
            partialOpen += line.getPartialOpenLines();
            overdueNone += line.getOverdueNoneLines();
            unknownDone += line.getUnknownDoneLines();
            notDue += line.getNotDueLines();
            closed += line.getClosedLines();
        }
        report.setRows(rows);
        report.setTotalDueLines(due);
        report.setTotalOnTimeLines(onTime);
        report.setTotalLateLines(late);
        report.setTotalPartialOpenLines(partialOpen);
        report.setTotalOverdueNoneLines(overdueNone);
        report.setTotalUnknownDoneLines(unknownDone);
        report.setTotalNotDueLines(notDue);
        report.setTotalClosedLines(closed);
        report.setOverallOnTimeRate(due == 0L ? null : pct(onTime, due));
        report.setNote("分母=及时+迟交+超期部分到货+超期未到货（按要求交期归期，基准日 "
                + asOfDate + "）；未到期、已关闭、完成但无可关联收货日（历史收料未回写行关联）"
                + "的行不入分母、单列展示；比率 0-100 百分数，分母为 0 的期间返回 null");
        return report;
    }

    @Override
    public PurchasePriceChangeReport priceChange(LocalDate beginDate, LocalDate endDate,
            Long supplierId, String materialCode)
    {
        if (beginDate == null || endDate == null)
        {
            throw new ServiceException("价格变化报表起止日期不能为空");
        }
        if (beginDate.isAfter(endDate))
        {
            throw new ServiceException("起始日期不能晚于结束日期");
        }
        if (ChronoUnit.MONTHS.between(YearMonth.from(beginDate), YearMonth.from(endDate)) + 1
                > MONTH_MAX_SPAN)
        {
            throw new ServiceException("价格变化报表窗口最长 " + MONTH_MAX_SPAN + " 个月");
        }
        String code = materialCode == null || materialCode.isBlank() ? null : materialCode.trim();

        // 序列键：物料 + 供应商 + 币别（SQL 已按序列键与生效日、id 升序）
        Map<String, List<Map<String, Object>>> seriesByKey = new LinkedHashMap<>();
        for (Map<String, Object> row : statsMapper.selectPriceEvents(endDate, supplierId, code))
        {
            String key = toText(row.get("materialId")) + "|" + toText(row.get("supplierId"))
                    + "|" + toText(row.get("currency"));
            seriesByKey.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
        }

        List<PurchasePriceChangeLine> rows = new ArrayList<>();
        for (List<Map<String, Object>> events : seriesByKey.values())
        {
            collectPriceChanges(beginDate, endDate, events, rows);
        }
        rows.sort((left, right) -> {
            int cmp = left.getPeriod().compareTo(right.getPeriod());
            if (cmp != 0)
            {
                return cmp;
            }
            cmp = left.getMaterialCode().compareTo(right.getMaterialCode());
            if (cmp != 0)
            {
                return cmp;
            }
            return left.getSupplierName().compareTo(right.getSupplierName());
        });

        PurchasePriceChangeReport report = new PurchasePriceChangeReport();
        report.setBeginDate(beginDate);
        report.setEndDate(endDate);
        report.setRows(rows);
        report.setNote("取数=supplier_price ACTIVE 有效价（剔除有效期倒挂的存量脏行），"
                + "按「物料+供应商+币别」序列取每月月末时点价，仅输出窗口内发生调价的月份；"
                + "首次调价无上月基线时 previousPrice/changeRate 为 null");
        return report;
    }

    /** 单序列按月推进：prevPrice 为上月末时点价（首月基线为窗口起点前最后生效价） */
    private static void collectPriceChanges(LocalDate beginDate, LocalDate endDate,
            List<Map<String, Object>> events, List<PurchasePriceChangeLine> rows)
    {
        int idx = 0;
        BigDecimal prevPrice = null;
        while (idx < events.size()
                && toLocalDate(events.get(idx).get("effectiveDate")).isBefore(beginDate))
        {
            prevPrice = price(events.get(idx).get("price"));
            idx++;
        }
        YearMonth from = YearMonth.from(beginDate);
        YearMonth to = YearMonth.from(endDate);
        for (YearMonth month = from; !month.isAfter(to); month = month.plusMonths(1))
        {
            LocalDate monthEnd = month.atEndOfMonth();
            Map<String, Object> lastInMonth = null;
            int cursor = idx;
            while (cursor < events.size()
                    && !toLocalDate(events.get(cursor).get("effectiveDate")).isAfter(monthEnd))
            {
                lastInMonth = events.get(cursor);
                cursor++;
            }
            if (lastInMonth != null)
            {
                BigDecimal current = price(lastInMonth.get("price"));
                if (prevPrice == null || current.compareTo(prevPrice) != 0)
                {
                    rows.add(priceChangeLine(month, lastInMonth, prevPrice, current));
                }
                prevPrice = current;
            }
            idx = cursor;
        }
    }

    private static PurchasePriceChangeLine priceChangeLine(YearMonth month,
            Map<String, Object> event, BigDecimal previous, BigDecimal current)
    {
        PurchasePriceChangeLine line = new PurchasePriceChangeLine();
        line.setPeriod(month.toString());
        line.setMaterialId(toLongOrNull(event.get("materialId")));
        line.setMaterialCode(toText(event.get("materialCode")));
        line.setMaterialName(toText(event.get("materialName")));
        line.setSupplierId(toLongOrNull(event.get("supplierId")));
        line.setSupplierName(toText(event.get("supplierName")));
        line.setCurrency(toText(event.get("currency")));
        line.setPriceType(toText(event.get("priceType")));
        line.setCurrentPrice(current);
        line.setPriceUnitQty(decimal(event.get("priceUnitQty")));
        Object tax = event.get("taxIncluded");
        line.setTaxIncluded(tax == null ? null : Integer.valueOf(tax.toString()));
        if (previous != null)
        {
            line.setPreviousPrice(previous);
            line.setChangeAmount(current.subtract(previous).setScale(PRICE_SCALE,
                    RoundingMode.HALF_UP));
            if (previous.signum() != 0)
            {
                line.setChangeRate(current.subtract(previous)
                        .multiply(HUNDRED)
                        .divide(previous, RATE_SCALE, RoundingMode.HALF_UP));
            }
        }
        return line;
    }

    /** 及时率：0-100 百分数，2 位小数（percent-number 口径，见 runbooks/percentage-conventions.md） */
    private static BigDecimal pct(long numerator, long denominator)
    {
        return BigDecimal.valueOf(numerator)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(denominator), RATE_SCALE, RoundingMode.HALF_UP);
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
        if (ChronoUnit.MONTHS.between(beginDate, endDate) + 1 > MONTH_MAX_SPAN)
        {
            throw new ServiceException("MONTH 粒度窗口最长 " + MONTH_MAX_SPAN + " 个月");
        }
        return MONTH_FORMAT;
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

    private static BigDecimal amount(Object value)
    {
        return decimal(value).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal price(Object value)
    {
        return decimal(value).setScale(PRICE_SCALE, RoundingMode.HALF_UP);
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

    private static LocalDate toLocalDate(Object value)
    {
        if (value instanceof LocalDate localDate)
        {
            return localDate;
        }
        if (value instanceof java.sql.Date sqlDate)
        {
            return sqlDate.toLocalDate();
        }
        return LocalDate.parse(String.valueOf(value));
    }

    private static String toText(Object value)
    {
        return value == null ? "" : value.toString();
    }
}
