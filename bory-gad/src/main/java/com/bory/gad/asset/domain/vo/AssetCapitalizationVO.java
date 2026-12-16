package com.bory.gad.asset.domain.vo;

import java.math.BigDecimal;

import com.bory.gad.asset.domain.AssetCapitalization;

/**
 * 待转固池详情（池行 + 剩余可转固量）
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCapitalizationVO
{
    /** 池行 */
    private AssetCapitalization pool;

    /** 剩余可转固量 = qualifiedQty - capitalizedQty */
    private BigDecimal remainQty;

    public AssetCapitalization getPool() { return pool; }
    public void setPool(AssetCapitalization pool) { this.pool = pool; }

    public BigDecimal getRemainQty() { return remainQty; }
    public void setRemainQty(BigDecimal remainQty) { this.remainQty = remainQty; }
}
