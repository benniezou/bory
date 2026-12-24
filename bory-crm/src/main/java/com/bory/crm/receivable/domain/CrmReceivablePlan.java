package com.bory.crm.receivable.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

@TableName("crm_receivable_plan")
public class CrmReceivablePlan extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("plan_no")
    private String planNo;

    @TableField(value = "customer_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long customerId;

    @TableField(value = "contract_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractId;

    @TableField(value = "contract_change_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractChangeId;

    @TableField(value = "installment_no", updateStrategy = FieldStrategy.ALWAYS)
    private Integer installmentNo;

    @TableField(value = "installment_name", updateStrategy = FieldStrategy.ALWAYS)
    private String installmentName;

    @TableField(value = "payment_condition", updateStrategy = FieldStrategy.ALWAYS)
    private String paymentCondition;

    @TableField(value = "plan_ratio", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal planRatio;

    @TableField(value = "currency_code", updateStrategy = FieldStrategy.ALWAYS)
    private String currencyCode;

    @TableField(value = "plan_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal planAmount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "plan_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate planDate;

    @TableField(value = "plan_status", updateStrategy = FieldStrategy.ALWAYS)
    private String planStatus;

    @TableField(value = "erp_receivable_id", updateStrategy = FieldStrategy.ALWAYS)
    private String erpReceivableId;

    @TableField(value = "erp_receivable_code", updateStrategy = FieldStrategy.ALWAYS)
    private String erpReceivableCode;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public String getPlanNo() { return planNo; }
    public void setPlanNo(String planNo) { this.planNo = planNo; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getContractChangeId() { return contractChangeId; }
    public void setContractChangeId(Long contractChangeId) { this.contractChangeId = contractChangeId; }
    public Integer getInstallmentNo() { return installmentNo; }
    public void setInstallmentNo(Integer installmentNo) { this.installmentNo = installmentNo; }
    public String getInstallmentName() { return installmentName; }
    public void setInstallmentName(String installmentName) { this.installmentName = installmentName; }
    public String getPaymentCondition() { return paymentCondition; }
    public void setPaymentCondition(String paymentCondition) { this.paymentCondition = paymentCondition; }
    public BigDecimal getPlanRatio() { return planRatio; }
    public void setPlanRatio(BigDecimal planRatio) { this.planRatio = planRatio; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getPlanAmount() { return planAmount; }
    public void setPlanAmount(BigDecimal planAmount) { this.planAmount = planAmount; }
    public LocalDate getPlanDate() { return planDate; }
    public void setPlanDate(LocalDate planDate) { this.planDate = planDate; }
    public String getPlanStatus() { return planStatus; }
    public void setPlanStatus(String planStatus) { this.planStatus = planStatus; }
    public String getErpReceivableId() { return erpReceivableId; }
    public void setErpReceivableId(String erpReceivableId) { this.erpReceivableId = erpReceivableId; }
    public String getErpReceivableCode() { return erpReceivableCode; }
    public void setErpReceivableCode(String erpReceivableCode) { this.erpReceivableCode = erpReceivableCode; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
