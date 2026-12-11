package com.bory.inventory.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.dto.StockMovementLine;
import com.bory.inventory.domain.dto.StockMovementReport;
import com.bory.inventory.mapper.InventoryMovementMapper;
import com.bory.inventory.service.IStockMovementReportService;
import org.springframework.stereotype.Service;

@Service
public class StockMovementReportServiceImpl implements IStockMovementReportService
{
    private static final int QTY_SCALE = 6;

    private static final int AMOUNT_SCALE = 2;

    private final InventoryMovementMapper movementMapper;

    public StockMovementReportServiceImpl(InventoryMovementMapper movementMapper)
    {
        this.movementMapper = movementMapper;
    }

    @Override
    public StockMovementReport stockMovement(LocalDate beginDate, LocalDate endDate,
            Long warehouseSiteId, String materialCode)
    {
        if (beginDate == null || endDate == null)
        {
            throw new ServiceException("收发存报表起止日期不能为空");
        }
        if (beginDate.isAfter(endDate))
        {
            throw new ServiceException("起始日期不能晚于结束日期");
        }
        String code = materialCode == null || materialCode.isBlank() ? null : materialCode.trim();
        LocalDateTime beginTime = beginDate.atStartOfDay();
        LocalDateTime endTime = endDate.plusDays(1).atStartOfDay();

        Map<Long, StockMovementLine> lines = new LinkedHashMap<>();
        for (Map<String, Object> row : movementMapper.selectOpeningByMaterial(
                beginTime, warehouseSiteId, code))
        {
            StockMovementLine line = lineOf(lines, row);
            line.setOpeningQty(qty(row.get("openingQty")));
            line.setOpeningAmount(amount(row.get("openingAmount")));
        }
        for (Map<String, Object> row : movementMapper.selectPeriodMovement(
                beginTime, endTime, warehouseSiteId, code))
        {
            StockMovementLine line = lineOf(lines, row);
            line.setInQty(qty(row.get("inQty")));
            line.setInAmount(amount(row.get("inAmount")));
            line.setOutQty(qty(row.get("outQty")));
            line.setOutAmount(amount(row.get("outAmount")));
        }

        StockMovementReport report = new StockMovementReport();
        report.setBeginDate(beginDate);
        report.setEndDate(endDate);
        report.setWarehouseSiteId(warehouseSiteId);
        report.setMaterialCode(code);
        List<StockMovementLine> rows = new ArrayList<>();
        for (StockMovementLine line : lines.values())
        {
            line.setOpeningQty(qty(line.getOpeningQty()));
            line.setOpeningAmount(amount(line.getOpeningAmount()));
            line.setInQty(qty(line.getInQty()));
            line.setInAmount(amount(line.getInAmount()));
            line.setOutQty(qty(line.getOutQty()));
            line.setOutAmount(amount(line.getOutAmount()));
            line.setClosingQty(qty(line.getOpeningQty().add(line.getInQty()).subtract(line.getOutQty())));
            line.setClosingAmount(amount(line.getOpeningAmount()
                    .add(line.getInAmount()).subtract(line.getOutAmount())));
            if (isAllZero(line))
            {
                continue;
            }
            rows.add(line);
        }
        rows.sort((left, right) -> String.valueOf(left.getMaterialCode())
                .compareTo(String.valueOf(right.getMaterialCode())));
        report.setRows(rows);
        accumulateTotals(report, rows);
        return report;
    }

    private void accumulateTotals(StockMovementReport report, List<StockMovementLine> rows)
    {
        BigDecimal openingQty = BigDecimal.ZERO;
        BigDecimal openingAmount = BigDecimal.ZERO;
        BigDecimal inQty = BigDecimal.ZERO;
        BigDecimal inAmount = BigDecimal.ZERO;
        BigDecimal outQty = BigDecimal.ZERO;
        BigDecimal outAmount = BigDecimal.ZERO;
        BigDecimal closingQty = BigDecimal.ZERO;
        BigDecimal closingAmount = BigDecimal.ZERO;
        for (StockMovementLine row : rows)
        {
            openingQty = openingQty.add(row.getOpeningQty());
            openingAmount = openingAmount.add(row.getOpeningAmount());
            inQty = inQty.add(row.getInQty());
            inAmount = inAmount.add(row.getInAmount());
            outQty = outQty.add(row.getOutQty());
            outAmount = outAmount.add(row.getOutAmount());
            closingQty = closingQty.add(row.getClosingQty());
            closingAmount = closingAmount.add(row.getClosingAmount());
        }
        report.setTotalOpeningQty(qty(openingQty));
        report.setTotalOpeningAmount(amount(openingAmount));
        report.setTotalInQty(qty(inQty));
        report.setTotalInAmount(amount(inAmount));
        report.setTotalOutQty(qty(outQty));
        report.setTotalOutAmount(amount(outAmount));
        report.setTotalClosingQty(qty(closingQty));
        report.setTotalClosingAmount(amount(closingAmount));
    }

    private static StockMovementLine lineOf(Map<Long, StockMovementLine> lines,
            Map<String, Object> row)
    {
        Long materialId = toLong(row.get("materialId"));
        return lines.computeIfAbsent(materialId, key -> {
            StockMovementLine line = new StockMovementLine();
            line.setMaterialId(key);
            line.setMaterialCode(toText(row.get("materialCode")));
            line.setMaterialName(toText(row.get("materialName")));
            return line;
        });
    }

    private static boolean isAllZero(StockMovementLine line)
    {
        return isZero(line.getOpeningQty()) && isZero(line.getOpeningAmount())
                && isZero(line.getInQty()) && isZero(line.getInAmount())
                && isZero(line.getOutQty()) && isZero(line.getOutAmount());
    }

    private static boolean isZero(BigDecimal value)
    {
        return value == null || value.compareTo(BigDecimal.ZERO) == 0;
    }

    private static BigDecimal qty(BigDecimal value)
    {
        return (value == null ? BigDecimal.ZERO : value).setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal qty(Object value)
    {
        return qty(toDecimal(value));
    }

    private static BigDecimal amount(BigDecimal value)
    {
        return (value == null ? BigDecimal.ZERO : value).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal amount(Object value)
    {
        return amount(toDecimal(value));
    }

    private static BigDecimal toDecimal(Object value)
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

    private static Long toLong(Object value)
    {
        return value == null ? null : Long.valueOf(value.toString());
    }

    private static String toText(Object value)
    {
        return value == null ? "" : value.toString();
    }
}
