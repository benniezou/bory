package com.bory.inventory.domain.dto;

import java.math.BigDecimal;

/**
 * 存货收发存报表的单行：一个物料在窗口内的期初、收入、发出、结存。
 * <p>
 * 数量为基本单位（6 位小数），金额为记账金额（2 位小数，取流水 change_amount 汇总）。
 */
public class StockMovementLine
{
    private Long materialId;

    private String materialCode;

    private String materialName;

    private BigDecimal openingQty = BigDecimal.ZERO;

    private BigDecimal openingAmount = BigDecimal.ZERO;

    private BigDecimal inQty = BigDecimal.ZERO;

    private BigDecimal inAmount = BigDecimal.ZERO;

    private BigDecimal outQty = BigDecimal.ZERO;

    private BigDecimal outAmount = BigDecimal.ZERO;

    private BigDecimal closingQty = BigDecimal.ZERO;

    private BigDecimal closingAmount = BigDecimal.ZERO;

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public String getMaterialCode()
    {
        return materialCode;
    }

    public void setMaterialCode(String materialCode)
    {
        this.materialCode = materialCode;
    }

    public String getMaterialName()
    {
        return materialName;
    }

    public void setMaterialName(String materialName)
    {
        this.materialName = materialName;
    }

    public BigDecimal getOpeningQty()
    {
        return openingQty;
    }

    public void setOpeningQty(BigDecimal openingQty)
    {
        this.openingQty = openingQty;
    }

    public BigDecimal getOpeningAmount()
    {
        return openingAmount;
    }

    public void setOpeningAmount(BigDecimal openingAmount)
    {
        this.openingAmount = openingAmount;
    }

    public BigDecimal getInQty()
    {
        return inQty;
    }

    public void setInQty(BigDecimal inQty)
    {
        this.inQty = inQty;
    }

    public BigDecimal getInAmount()
    {
        return inAmount;
    }

    public void setInAmount(BigDecimal inAmount)
    {
        this.inAmount = inAmount;
    }

    public BigDecimal getOutQty()
    {
        return outQty;
    }

    public void setOutQty(BigDecimal outQty)
    {
        this.outQty = outQty;
    }

    public BigDecimal getOutAmount()
    {
        return outAmount;
    }

    public void setOutAmount(BigDecimal outAmount)
    {
        this.outAmount = outAmount;
    }

    public BigDecimal getClosingQty()
    {
        return closingQty;
    }

    public void setClosingQty(BigDecimal closingQty)
    {
        this.closingQty = closingQty;
    }

    public BigDecimal getClosingAmount()
    {
        return closingAmount;
    }

    public void setClosingAmount(BigDecimal closingAmount)
    {
        this.closingAmount = closingAmount;
    }
}
