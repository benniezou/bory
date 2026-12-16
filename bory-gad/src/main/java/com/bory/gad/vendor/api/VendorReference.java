package com.bory.gad.vendor.api;

/**
 * 对外暴露的服务商引用投影。
 *
 * <p>只给其他模块真正需要的 5 个字段：ID、编号、名称、公司、状态。
 * 不返回税号、联系人电话、附件、历史 —— 模块间共享的不是「档案全文」，
 * 而是「这个服务商现在能不能被业务使用」。
 */
public class VendorReference {

    private String id;

    private String providerNo;

    private String providerName;

    private String companyId;

    private String status;

    public VendorReference() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getProviderNo() {
        return providerNo;
    }

    public void setProviderNo(String providerNo) {
        this.providerNo = providerNo;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public String getCompanyId() {
        return companyId;
    }

    public void setCompanyId(String companyId) {
        this.companyId = companyId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
