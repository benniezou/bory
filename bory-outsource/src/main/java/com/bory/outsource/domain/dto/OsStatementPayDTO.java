package com.bory.outsource.domain.dto;

import java.math.BigDecimal;

/**
 * 委外对账单付款核销入参。
 * <p>本次付款金额累加到 paid_amount；累计达到应付金额置 PAID，否则 PARTIAL_PAID。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsStatementPayDTO
{
    /** 本次付款金额，必须大于 0、最多 2 位小数，且累计不超过应付 */
    private BigDecimal amount;

    public BigDecimal getAmount()
    {
        return amount;
    }

    public void setAmount(BigDecimal amount)
    {
        this.amount = amount;
    }
}
