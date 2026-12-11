package com.bory.outsource.domain.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * 模具借出参数。
 * <p>归还只认流转单 ID，无需额外参数。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsMoldTransferDTO
{
    /** 订单模具关联行 ID（os_order_mold.id） */
    @NotNull(message = "借出必须指定订单模具")
    private Long orderMoldId;

    /** 借出日期，缺省取当天 */
    private LocalDate transferDate;

    /** 接收人（供应商端） */
    private String receiver;

    public Long getOrderMoldId()
    {
        return orderMoldId;
    }

    public void setOrderMoldId(Long orderMoldId)
    {
        this.orderMoldId = orderMoldId;
    }

    public LocalDate getTransferDate()
    {
        return transferDate;
    }

    public void setTransferDate(LocalDate transferDate)
    {
        this.transferDate = transferDate;
    }

    public String getReceiver()
    {
        return receiver;
    }

    public void setReceiver(String receiver)
    {
        this.receiver = receiver;
    }
}
