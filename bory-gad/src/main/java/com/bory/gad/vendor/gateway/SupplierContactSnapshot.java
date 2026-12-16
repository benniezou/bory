package com.bory.gad.vendor.gateway;

/**
 * 供应商联系人快照。
 *
 * <p>必须由供应商模块确认「该联系人属于该供应商」，不能只按 contactId 查到就通过 ——
 * 否则 A 供应商的联系人可以被挂到 B 供应商的服务商档案上。
 */
public class SupplierContactSnapshot {

    private Long contactId;

    private Long supplierId;

    private String contactName;

    private String mobile;

    private boolean active;

    public SupplierContactSnapshot() {
    }

    public Long getContactId() {
        return contactId;
    }

    public void setContactId(Long contactId) {
        this.contactId = contactId;
    }

    public Long getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(Long supplierId) {
        this.supplierId = supplierId;
    }

    public String getContactName() {
        return contactName;
    }

    public void setContactName(String contactName) {
        this.contactName = contactName;
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
