package com.bory.gad.vendor.vo;

/**
 * 供应商「最新」信息（来自供应商模块公开接口），与档案里的快照列并列返回。
 *
 * <p>为什么不合并成一个 supplierName 字段：档案里的 `supplier_name_snapshot`
 * 是建档当时的证据，供应商改名后**不允许**被覆盖；用户需要同时看到
 * 「当时是谁」和「现在叫什么」。合并就意味着必有一方失真。
 *
 * <p>供应商模块不可用时只置 `latestDataAvailable=false` 并给出
 * `latestUnavailableReason`，绝不返回伪造的最新值，也不因此让整个详情失败。
 */
public class VendorSupplierVO {

    private String supplierId;

    private String supplierCode;

    private String supplierName;

    /** ACTIVE / INACTIVE；供应商模块不可用时为 null。 */
    private String supplierStatus;

    private boolean latestDataAvailable;

    private String latestUnavailableReason;

    public VendorSupplierVO() {
    }

    public String getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(String supplierId) {
        this.supplierId = supplierId;
    }

    public String getSupplierCode() {
        return supplierCode;
    }

    public void setSupplierCode(String supplierCode) {
        this.supplierCode = supplierCode;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    public String getSupplierStatus() {
        return supplierStatus;
    }

    public void setSupplierStatus(String supplierStatus) {
        this.supplierStatus = supplierStatus;
    }

    public boolean isLatestDataAvailable() {
        return latestDataAvailable;
    }

    public void setLatestDataAvailable(boolean latestDataAvailable) {
        this.latestDataAvailable = latestDataAvailable;
    }

    public String getLatestUnavailableReason() {
        return latestUnavailableReason;
    }

    public void setLatestUnavailableReason(String latestUnavailableReason) {
        this.latestUnavailableReason = latestUnavailableReason;
    }
}
