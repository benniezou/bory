package com.bory.qc.domain.dto;

import java.math.BigDecimal;

/**
 * 判定决策行：对一条待检库存余额（quality_insp_stock_link）拆分合格与冻结数量
 * <p>
 * 数量守恒：passQty + holdQty 必须等于 link.qty_source。
 * passQty &gt; 0 转 AVAILABLE，holdQty &gt; 0 转 HOLD，0 行不产生库存流水。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class QcJudgeDecision
{
    /** 待检库存关联行ID（quality_insp_stock_link.id） */
    private Long linkId;

    /** 合格放行数量 */
    private BigDecimal passQty;

    /** 不合格冻结数量 */
    private BigDecimal holdQty;

    /** 行备注（写入库存流水） */
    private String remark;

    public Long getLinkId() { return linkId; }
    public void setLinkId(Long linkId) { this.linkId = linkId; }

    public BigDecimal getPassQty() { return passQty; }
    public void setPassQty(BigDecimal passQty) { this.passQty = passQty; }

    public BigDecimal getHoldQty() { return holdQty; }
    public void setHoldQty(BigDecimal holdQty) { this.holdQty = holdQty; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
