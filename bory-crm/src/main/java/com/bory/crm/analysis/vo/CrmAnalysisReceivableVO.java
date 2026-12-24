package com.bory.crm.analysis.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * CRM 应收分析：应收计划 / 回款申报 / 已确认回款 / 逾期金额，按客户与月份汇总。
 */
public class CrmAnalysisReceivableVO
{
    private BigDecimal planAmount = BigDecimal.ZERO;
    private BigDecimal overdueAmount = BigDecimal.ZERO;
    private BigDecimal declaredPaymentAmount = BigDecimal.ZERO;
    private BigDecimal confirmedPaymentAmount = BigDecimal.ZERO;
    private List<CrmAnalysisReceivableRowVO> byCustomer = new ArrayList<>();
    private List<CrmAnalysisReceivableRowVO> byMonth = new ArrayList<>();

    public BigDecimal getPlanAmount() { return planAmount; }
    public void setPlanAmount(BigDecimal planAmount) { this.planAmount = planAmount; }
    public BigDecimal getOverdueAmount() { return overdueAmount; }
    public void setOverdueAmount(BigDecimal overdueAmount) { this.overdueAmount = overdueAmount; }
    public BigDecimal getDeclaredPaymentAmount() { return declaredPaymentAmount; }
    public void setDeclaredPaymentAmount(BigDecimal declaredPaymentAmount) { this.declaredPaymentAmount = declaredPaymentAmount; }
    public BigDecimal getConfirmedPaymentAmount() { return confirmedPaymentAmount; }
    public void setConfirmedPaymentAmount(BigDecimal confirmedPaymentAmount) { this.confirmedPaymentAmount = confirmedPaymentAmount; }
    public List<CrmAnalysisReceivableRowVO> getByCustomer() { return byCustomer; }
    public void setByCustomer(List<CrmAnalysisReceivableRowVO> byCustomer) { this.byCustomer = byCustomer; }
    public List<CrmAnalysisReceivableRowVO> getByMonth() { return byMonth; }
    public void setByMonth(List<CrmAnalysisReceivableRowVO> byMonth) { this.byMonth = byMonth; }
}
