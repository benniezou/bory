package com.bory.gad.vendor.gateway;

/**
 * 供应商快照（供应商模块公开接口的返回投影）。
 *
 * <p>只保留 GAD 要写进 gad_service_provider 快照列的字段 + 一个可用性标志。
 * 不返回价格、账期等商务信息：那些属于供应商模块，GAD 存了就是第二份真相。
 */
public class SupplierSnapshot {

    private Long supplierId;

    private String supplierCode;

    private String supplierName;

    private String taxNo;

    private boolean active;

    public SupplierSnapshot() {
    }

    public Long getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(Long supplierId) {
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

    public String getTaxNo() {
        return taxNo;
    }

    public void setTaxNo(String taxNo) {
        this.taxNo = taxNo;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
