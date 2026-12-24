package com.bory.outsource.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.time.LocalDate;
import java.util.List;

/**
 * 委外收货单草稿保存入参：收货头 + 明细行。
 * <p>receiptNo/receiptStatus/warehouseId 由服务端生成或从订单带出，前端传入一律忽略；
 * 收货仓库固定取订单的 in_warehouse_id。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsReceiptSaveDTO
{
    /** 收货单ID：空为新建，非空为修改草稿 */
    private Long id;

    /** 委外订单ID */
    private Long orderId;

    /** 收货日期，空默认今天 */
    private LocalDate receiptDate;

    /** 备注 */
    private String remark;

    /** 明细行 */
    @NotEmpty(message = "收货单明细不能为空")
    private List<@Valid OsReceiptLineDTO> lines;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getOrderId()
    {
        return orderId;
    }

    public void setOrderId(Long orderId)
    {
        this.orderId = orderId;
    }

    public LocalDate getReceiptDate()
    {
        return receiptDate;
    }

    public void setReceiptDate(LocalDate receiptDate)
    {
        this.receiptDate = receiptDate;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }

    public List<OsReceiptLineDTO> getLines()
    {
        return lines;
    }

    public void setLines(List<OsReceiptLineDTO> lines)
    {
        this.lines = lines;
    }
}
