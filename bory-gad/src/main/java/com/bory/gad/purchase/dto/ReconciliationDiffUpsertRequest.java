package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/**
 * 对账差异登记 / 处理入参（GAD-02.1.8 §11）。
 *
 * <p>差异必带左右两侧口径与币种：跨币种不相减，右侧缺失（财务未同步）留 null 不填 0。
 * 关闭必须填 closeReason，连续滚动超阈值由服务端升级并自动生成异常工单。
 */
public class ReconciliationDiffUpsertRequest {

    private Long companyId;

    /** 更新 / 关闭 / 处理时必填。 */
    private Long id;

    /** 差异归属期 yyyyMM。 */
    private String periodKey;

    /** PROCUREMENT_VS_ACCEPTANCE / ACCEPTANCE_VS_INVOICE / INVOICE_VS_PAYMENT / EXECUTION_MISSING。 */
    private String diffType;

    /** 维度快照 JSON（供应商、执行单、期间等），空则服务端按来源拼。 */
    private String dimensionJson;

    private String sourceBusinessType;

    private Long sourceBusinessId;

    private BigDecimal leftAmount;

    /** 财务侧缺失时保持 null。 */
    private BigDecimal rightAmount;

    private String currencyCode;

    private Long handlerId;

    private String closeReason;

    private String remark;

    private Integer version;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getDiffType() { return diffType; }
    public void setDiffType(String diffType) { this.diffType = diffType; }
    public String getDimensionJson() { return dimensionJson; }
    public void setDimensionJson(String dimensionJson) { this.dimensionJson = dimensionJson; }
    public String getSourceBusinessType() { return sourceBusinessType; }
    public void setSourceBusinessType(String sourceBusinessType) { this.sourceBusinessType = sourceBusinessType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public BigDecimal getLeftAmount() { return leftAmount; }
    public void setLeftAmount(BigDecimal leftAmount) { this.leftAmount = leftAmount; }
    public BigDecimal getRightAmount() { return rightAmount; }
    public void setRightAmount(BigDecimal rightAmount) { this.rightAmount = rightAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Long getHandlerId() { return handlerId; }
    public void setHandlerId(Long handlerId) { this.handlerId = handlerId; }
    public String getCloseReason() { return closeReason; }
    public void setCloseReason(String closeReason) { this.closeReason = closeReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
