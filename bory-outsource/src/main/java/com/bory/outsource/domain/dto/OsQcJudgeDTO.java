package com.bory.outsource.domain.dto;

import java.math.BigDecimal;

/**
 * 委外质检判定入参：合格/不良数量与责任、处置方式。
 * <p>报废量由处置方式派生（SCRAP 时等于不良量），入参 scrapQty 仅用于一致性校验；
 * dutyParty 为空按 COMPANY 处理。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsQcJudgeDTO
{
    /** 合格数量 */
    private BigDecimal qualifiedQty;

    /** 不良数量 */
    private BigDecimal rejectedQty;

    /** 报废数量：由 disposeMethod=SCRAP 派生，传值时必须与派生值一致 */
    private BigDecimal scrapQty;

    /** 责任方：COMPANY/SUPPLIER，空默认 COMPANY */
    private String dutyParty;

    /** 处置方式：REWORK/CONCESSION/SCRAP，无不良时为空 */
    private String disposeMethod;

    /** 判定备注 */
    private String remark;

    public BigDecimal getQualifiedQty()
    {
        return qualifiedQty;
    }

    public void setQualifiedQty(BigDecimal qualifiedQty)
    {
        this.qualifiedQty = qualifiedQty;
    }

    public BigDecimal getRejectedQty()
    {
        return rejectedQty;
    }

    public void setRejectedQty(BigDecimal rejectedQty)
    {
        this.rejectedQty = rejectedQty;
    }

    public BigDecimal getScrapQty()
    {
        return scrapQty;
    }

    public void setScrapQty(BigDecimal scrapQty)
    {
        this.scrapQty = scrapQty;
    }

    public String getDutyParty()
    {
        return dutyParty;
    }

    public void setDutyParty(String dutyParty)
    {
        this.dutyParty = dutyParty;
    }

    public String getDisposeMethod()
    {
        return disposeMethod;
    }

    public void setDisposeMethod(String disposeMethod)
    {
        this.disposeMethod = disposeMethod;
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
