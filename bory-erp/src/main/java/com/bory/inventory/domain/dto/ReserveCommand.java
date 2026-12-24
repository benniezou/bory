package com.bory.inventory.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * 库存预占命令：锁定指定余额行的可用量
 *
 * @author bory
 * @date 2026-11-30
 */
public class ReserveCommand
{
    /** 来源单据类型：SALES_ORDER / PRODUCTION_ORDER / MANUAL */
    @NotBlank(message = "预占来源单据类型与单据号不能为空")
    private String sourceDocType;

    /** 来源单据主ID（手工预占可为空） */
    private Long sourceDocId;

    /** 来源单据号（必填，幂等与追溯用） */
    @NotBlank(message = "预占来源单据类型与单据号不能为空")
    private String sourceDocNo;

    /** 来源单据行ID（可空） */
    private Long sourceLineId;

    /** 账面余额行ID（inv_balance.id） */
    @NotNull(message = "预占库存余额不能为空")
    private Long balanceId;

    /** 预占数量（基本单位，必须大于 0） */
    @NotNull(message = "预占数量必须大于 0")
    @DecimalMin(value = "0", inclusive = false, message = "预占数量必须大于 0")
    private BigDecimal reservedQty;

    /** 操作人 */
    private String operator;

    /** 备注 */
    private String remark;

    public String getSourceDocType() { return sourceDocType; }
    public void setSourceDocType(String sourceDocType) { this.sourceDocType = sourceDocType; }

    public Long getSourceDocId() { return sourceDocId; }
    public void setSourceDocId(Long sourceDocId) { this.sourceDocId = sourceDocId; }

    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }

    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }

    public Long getBalanceId() { return balanceId; }
    public void setBalanceId(Long balanceId) { this.balanceId = balanceId; }

    public BigDecimal getReservedQty() { return reservedQty; }
    public void setReservedQty(BigDecimal reservedQty) { this.reservedQty = reservedQty; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
