package com.bory.sales.crm.dto;

public class SalesCrmContact
{
    private Long id;
    private String contactName;
    private String mobile;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
}
