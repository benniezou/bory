package com.bory.mes.production.service.mrp;

import java.math.BigDecimal;

import com.bory.mes.production.domain.MrpSupply;

/**
 * 供应池运行态：快照行 + 本批次剩余可用量。
 * <p>
 * 同一物料的供应池在整批运算内全局共享（跨层复用），分配时只扣 remaining，
 * 不修改快照行的 qty，保证 mrp_supply 记录的是供应的原始数量。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class MrpSupplyState
{
    private final MrpSupply supply;

    private BigDecimal remaining;

    public MrpSupplyState(MrpSupply supply)
    {
        this.supply = supply;
        this.remaining = supply != null && supply.getQty() != null ? supply.getQty() : BigDecimal.ZERO;
    }

    public MrpSupply getSupply() { return supply; }

    public BigDecimal getRemaining() { return remaining; }

    public void setRemaining(BigDecimal remaining) { this.remaining = remaining; }
}
