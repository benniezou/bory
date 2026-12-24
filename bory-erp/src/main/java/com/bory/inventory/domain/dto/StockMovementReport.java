package com.bory.inventory.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 存货收发存报表（按物料汇总，一期不建快照表）。
 * <p>
 * 口径：期初=起始日之前的流水净额（IN 加、OUT 减）；收入/发出=窗口内 IN/OUT 合计，
 * 剔除库内状态转换（doc_type=QC_INSP_LOT，成对收發净额恒零）；结存=期初+收入−发出，
 * 与 inv_balance 在库量在窗口覆盖全部流水时一致。数量 6 位小数、金额 2 位小数。
 */
public class StockMovementReport
{
    private LocalDate beginDate;

    private LocalDate endDate;

    private Long warehouseSiteId;

    private String materialCode;

    private List<StockMovementLine> rows = new ArrayList<>();

    private BigDecimal totalOpeningQty = BigDecimal.ZERO;

    private BigDecimal totalOpeningAmount = BigDecimal.ZERO;

    private BigDecimal totalInQty = BigDecimal.ZERO;

    private BigDecimal totalInAmount = BigDecimal.ZERO;

    private BigDecimal totalOutQty = BigDecimal.ZERO;

    private BigDecimal totalOutAmount = BigDecimal.ZERO;

    private BigDecimal totalClosingQty = BigDecimal.ZERO;

    private BigDecimal totalClosingAmount = BigDecimal.ZERO;

    public LocalDate getBeginDate()
    {
        return beginDate;
    }

    public void setBeginDate(LocalDate beginDate)
    {
        this.beginDate = beginDate;
    }

    public LocalDate getEndDate()
    {
        return endDate;
    }

    public void setEndDate(LocalDate endDate)
    {
        this.endDate = endDate;
    }

    public Long getWarehouseSiteId()
    {
        return warehouseSiteId;
    }

    public void setWarehouseSiteId(Long warehouseSiteId)
    {
        this.warehouseSiteId = warehouseSiteId;
    }

    public String getMaterialCode()
    {
        return materialCode;
    }

    public void setMaterialCode(String materialCode)
    {
        this.materialCode = materialCode;
    }

    public List<StockMovementLine> getRows()
    {
        return rows;
    }

    public void setRows(List<StockMovementLine> rows)
    {
        this.rows = rows;
    }

    public BigDecimal getTotalOpeningQty()
    {
        return totalOpeningQty;
    }

    public void setTotalOpeningQty(BigDecimal totalOpeningQty)
    {
        this.totalOpeningQty = totalOpeningQty;
    }

    public BigDecimal getTotalOpeningAmount()
    {
        return totalOpeningAmount;
    }

    public void setTotalOpeningAmount(BigDecimal totalOpeningAmount)
    {
        this.totalOpeningAmount = totalOpeningAmount;
    }

    public BigDecimal getTotalInQty()
    {
        return totalInQty;
    }

    public void setTotalInQty(BigDecimal totalInQty)
    {
        this.totalInQty = totalInQty;
    }

    public BigDecimal getTotalInAmount()
    {
        return totalInAmount;
    }

    public void setTotalInAmount(BigDecimal totalInAmount)
    {
        this.totalInAmount = totalInAmount;
    }

    public BigDecimal getTotalOutQty()
    {
        return totalOutQty;
    }

    public void setTotalOutQty(BigDecimal totalOutQty)
    {
        this.totalOutQty = totalOutQty;
    }

    public BigDecimal getTotalOutAmount()
    {
        return totalOutAmount;
    }

    public void setTotalOutAmount(BigDecimal totalOutAmount)
    {
        this.totalOutAmount = totalOutAmount;
    }

    public BigDecimal getTotalClosingQty()
    {
        return totalClosingQty;
    }

    public void setTotalClosingQty(BigDecimal totalClosingQty)
    {
        this.totalClosingQty = totalClosingQty;
    }

    public BigDecimal getTotalClosingAmount()
    {
        return totalClosingAmount;
    }

    public void setTotalClosingAmount(BigDecimal totalClosingAmount)
    {
        this.totalClosingAmount = totalClosingAmount;
    }
}
