package com.bory.inventory.domain.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.bory.inventory.domain.InventoryReservation;

/**
 * FIFO 锁料结果：实际锁定总量 + 本次生成的预占凭证
 *
 * @author bory
 * @date 2026-12-11
 */
public class ReserveFifoResult
{
    /** 实际锁定数量（为 0 表示没有可锁余额） */
    private BigDecimal lockedQty = BigDecimal.ZERO;

    /** 本次生成的预占凭证（逐余额行一条） */
    private List<InventoryReservation> reservations = new ArrayList<>();

    public BigDecimal getLockedQty() { return lockedQty; }
    public void setLockedQty(BigDecimal lockedQty) { this.lockedQty = lockedQty; }

    public List<InventoryReservation> getReservations() { return reservations; }
    public void setReservations(List<InventoryReservation> reservations) { this.reservations = reservations; }
}
