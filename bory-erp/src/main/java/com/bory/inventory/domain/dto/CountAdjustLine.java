package com.bory.inventory.domain.dto;

import java.math.BigDecimal;

/**
 * 盘点调账明细行：差异 = 实盘 - 账面，正数盘盈入库、负数盘亏出库
 *
 * @author bory
 * @date 2026-11-30
 */
public class CountAdjustLine
{
    /** 行号（幂等键组成部分） */
    private Integer lineNo;

    /** 盘点明细行ID（inv_count_item.id） */
    private Long docLineId;

    /** 账面余额行ID（inv_balance.id） */
    private Long balanceId;

    /** 物料ID */
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 账面快照数量（盘点生成时的在库量） */
    private BigDecimal bookQty;

    /** 实盘数量（已录入） */
    private BigDecimal actualQty;

    /** 账面成本单价快照（盘盈入账成本） */
    private BigDecimal unitCost;

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getDocLineId() { return docLineId; }
    public void setDocLineId(Long docLineId) { this.docLineId = docLineId; }

    public Long getBalanceId() { return balanceId; }
    public void setBalanceId(Long balanceId) { this.balanceId = balanceId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getBookQty() { return bookQty; }
    public void setBookQty(BigDecimal bookQty) { this.bookQty = bookQty; }

    public BigDecimal getActualQty() { return actualQty; }
    public void setActualQty(BigDecimal actualQty) { this.actualQty = actualQty; }

    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
}
