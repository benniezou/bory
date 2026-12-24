package com.bory.outsource.domain.dto;

import java.math.BigDecimal;

/**
 * 委外订单工序行保存入参。金额由服务端按 计划量 × 单价 重算，状态默认 PENDING。
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsOrderOperationSaveDTO
{
    /** 工序序号：空则按顺序生成，同明细内唯一 */
    private Integer operationSeq;

    /** 工序编码 */
    private String operationCode;

    /** 工序名称（必填） */
    private String operationName;

    /** 计划数量，空则取明细计划数量 */
    private BigDecimal planQty;

    /** 工序单价 */
    private BigDecimal unitPrice;

    /** 技术要求 */
    private String techRequirement;

    /** 备注 */
    private String remark;

    public Integer getOperationSeq()
    {
        return operationSeq;
    }

    public void setOperationSeq(Integer operationSeq)
    {
        this.operationSeq = operationSeq;
    }

    public String getOperationCode()
    {
        return operationCode;
    }

    public void setOperationCode(String operationCode)
    {
        this.operationCode = operationCode;
    }

    public String getOperationName()
    {
        return operationName;
    }

    public void setOperationName(String operationName)
    {
        this.operationName = operationName;
    }

    public BigDecimal getPlanQty()
    {
        return planQty;
    }

    public void setPlanQty(BigDecimal planQty)
    {
        this.planQty = planQty;
    }

    public BigDecimal getUnitPrice()
    {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice)
    {
        this.unitPrice = unitPrice;
    }

    public String getTechRequirement()
    {
        return techRequirement;
    }

    public void setTechRequirement(String techRequirement)
    {
        this.techRequirement = techRequirement;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
