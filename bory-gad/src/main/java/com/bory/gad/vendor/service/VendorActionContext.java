package com.bory.gad.vendor.service;

/**
 * 状态动作检查上下文：检查器需要知道的一切，且只读。
 *
 * <p>故意不放 Service / Mapper：检查器多是 remote 适配器（合同、工单），
 * 给它们数据库句柄等于允许绕过模块边界看表。
 */
public class VendorActionContext {

    private Long vendorId;

    private Long companyId;

    private String vendorNo;

    private String currentStatus;

    private String targetStatus;

    private String actionCode;

    public VendorActionContext() {
    }

    public VendorActionContext(Long vendorId, Long companyId, String vendorNo,
                                        String currentStatus, String targetStatus,
                                        String actionCode) {
        this.vendorId = vendorId;
        this.companyId = companyId;
        this.vendorNo = vendorNo;
        this.currentStatus = currentStatus;
        this.targetStatus = targetStatus;
        this.actionCode = actionCode;
    }

    public Long getVendorId() {
        return vendorId;
    }

    public void setVendorId(Long vendorId) {
        this.vendorId = vendorId;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getProviderNo() {
        return vendorNo;
    }

    public void setProviderNo(String providerNo) {
        this.vendorNo = vendorNo;
    }

    public String getCurrentStatus() {
        return currentStatus;
    }

    public void setCurrentStatus(String currentStatus) {
        this.currentStatus = currentStatus;
    }

    public String getTargetStatus() {
        return targetStatus;
    }

    public void setTargetStatus(String targetStatus) {
        this.targetStatus = targetStatus;
    }

    public String getActionCode() {
        return actionCode;
    }

    public void setActionCode(String actionCode) {
        this.actionCode = actionCode;
    }
}
