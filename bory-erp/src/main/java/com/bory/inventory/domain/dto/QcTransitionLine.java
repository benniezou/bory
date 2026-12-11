package com.bory.inventory.domain.dto;

import java.math.BigDecimal;

/**
 * QC 库存状态转换行：把指定余额行的一定数量从 fromStatus 转到 toStatus
 * <p>
 * 源余额按 stock_id 加行锁，校验当前状态必须等于 fromStatus；
 * 目标余额按源行的六维（物料/仓库/库区/库位/批次）+ toStatus 定位，不存在则新建。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class QcTransitionLine
{
    /** 行号（幂等键组成部分） */
    private Integer lineNo;

    /** 源库存余额ID（inv_balance.id） */
    private Long sourceBalanceId;

    /** 转出状态：IQC_PENDING/HOLD/AVAILABLE/REJECTED/SCRAP */
    private String fromStatus;

    /** 转入状态：IQC_PENDING/HOLD/AVAILABLE/REJECTED/SCRAP */
    private String toStatus;

    /** 转换数量（0 或空行跳过） */
    private BigDecimal qty;

    /** 备注（如 NCR 处置说明） */
    private String remark;

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getSourceBalanceId() { return sourceBalanceId; }
    public void setSourceBalanceId(Long sourceBalanceId) { this.sourceBalanceId = sourceBalanceId; }

    public String getFromStatus() { return fromStatus; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }

    public String getToStatus() { return toStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
