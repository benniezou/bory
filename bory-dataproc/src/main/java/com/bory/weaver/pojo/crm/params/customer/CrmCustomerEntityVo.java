
package com.bory.weaver.pojo.crm.params.customer;

import com.bory.weaver.pojo.crm.params.CrmManager;

import java.io.Serializable;

public class CrmCustomerEntityVo
implements Serializable {
    private Long id;
    private String name;
    private CrmManager manager;
    private CrmCustomerStatus customerStatus;
    private CrmCustomerType customerType;
    private CrmCustomerIndustry customerIndustry;
    private CrmCustomerRegion customerRegion;
    private String customerFax;
    private String customerEmail;
    private String customerZipCode;
    private String customerTelephone;
    private String customerWebsite;
    private String customerAddress;
    private String customerDescription;

    public CrmCustomerEntityVo() {
    }

    public CrmCustomerEntityVo(Long id, String name, CrmManager manager, CrmCustomerStatus customerStatus, CrmCustomerType customerType, CrmCustomerIndustry customerIndustry, CrmCustomerRegion customerRegion, String customerFax, String customerEmail, String customerZipCode, String customerTelephone, String customerWebsite, String customerAddress, String customerDescription) {
        this.id = id;
        this.name = name;
        this.manager = manager;
        this.customerStatus = customerStatus;
        this.customerType = customerType;
        this.customerIndustry = customerIndustry;
        this.customerRegion = customerRegion;
        this.customerFax = customerFax;
        this.customerEmail = customerEmail;
        this.customerZipCode = customerZipCode;
        this.customerTelephone = customerTelephone;
        this.customerWebsite = customerWebsite;
        this.customerAddress = customerAddress;
        this.customerDescription = customerDescription;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public CrmManager getManager() {
        return this.manager;
    }

    public void setManager(CrmManager manager) {
        this.manager = manager;
    }

    public CrmCustomerStatus getCustomerStatus() {
        return this.customerStatus;
    }

    public void setCustomerStatus(CrmCustomerStatus customerStatus) {
        this.customerStatus = customerStatus;
    }

    public CrmCustomerType getCustomerType() {
        return this.customerType;
    }

    public void setCustomerType(CrmCustomerType customerType) {
        this.customerType = customerType;
    }

    public CrmCustomerIndustry getCustomerIndustry() {
        return this.customerIndustry;
    }

    public void setCustomerIndustry(CrmCustomerIndustry customerIndustry) {
        this.customerIndustry = customerIndustry;
    }

    public CrmCustomerRegion getCustomerRegion() {
        return this.customerRegion;
    }

    public void setCustomerRegion(CrmCustomerRegion customerRegion) {
        this.customerRegion = customerRegion;
    }

    public String getCustomerFax() {
        return this.customerFax;
    }

    public void setCustomerFax(String customerFax) {
        this.customerFax = customerFax;
    }

    public String getCustomerEmail() {
        return this.customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public String getCustomerZipCode() {
        return this.customerZipCode;
    }

    public void setCustomerZipCode(String customerZipCode) {
        this.customerZipCode = customerZipCode;
    }

    public String getCustomerTelephone() {
        return this.customerTelephone;
    }

    public void setCustomerTelephone(String customerTelephone) {
        this.customerTelephone = customerTelephone;
    }

    public String getCustomerWebsite() {
        return this.customerWebsite;
    }

    public void setCustomerWebsite(String customerWebsite) {
        this.customerWebsite = customerWebsite;
    }

    public String getCustomerAddress() {
        return this.customerAddress;
    }

    public void setCustomerAddress(String customerAddress) {
        this.customerAddress = customerAddress;
    }

    public String getCustomerDescription() {
        return this.customerDescription;
    }

    public void setCustomerDescription(String customerDescription) {
        this.customerDescription = customerDescription;
    }
}

