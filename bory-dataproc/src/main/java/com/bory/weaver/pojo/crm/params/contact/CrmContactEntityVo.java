
package com.bory.weaver.pojo.crm.params.contact;

import com.bory.weaver.pojo.crm.params.CrmManager;

import java.io.Serializable;

public class CrmContactEntityVo
implements Serializable {
    private Long id;
    private String name;
    private CrmManager manager;
    private CrmContactBelongCustomer contactBelongCustomer;
    private String contactTitle;
    private String contactCall;
    private String contactTelephone;
    private String contactPhoneNumber;
    private String contactEmail;
    private String contactSex;
    private String contactInterest;
    private String contactDescription;

    public CrmContactEntityVo() {
    }

    public CrmContactEntityVo(String name, CrmManager manager, CrmContactBelongCustomer contactBelongCustomer, String contactTitle, String contactCall, String contactTelephone, String contactPhoneNumber, String contactEmail, String contactSex, String contactInterest, String contactDescription) {
        this.name = name;
        this.manager = manager;
        this.contactBelongCustomer = contactBelongCustomer;
        this.contactTitle = contactTitle;
        this.contactCall = contactCall;
        this.contactTelephone = contactTelephone;
        this.contactPhoneNumber = contactPhoneNumber;
        this.contactEmail = contactEmail;
        this.contactSex = contactSex;
        this.contactInterest = contactInterest;
        this.contactDescription = contactDescription;
    }

    public CrmContactEntityVo(Long id, String name, CrmManager manager, CrmContactBelongCustomer contactBelongCustomer, String contactTitle, String contactCall, String contactTelephone, String contactPhoneNumber, String contactEmail, String contactSex, String contactInterest, String contactDescription) {
        this.id = id;
        this.name = name;
        this.manager = manager;
        this.contactBelongCustomer = contactBelongCustomer;
        this.contactTitle = contactTitle;
        this.contactCall = contactCall;
        this.contactTelephone = contactTelephone;
        this.contactPhoneNumber = contactPhoneNumber;
        this.contactEmail = contactEmail;
        this.contactSex = contactSex;
        this.contactInterest = contactInterest;
        this.contactDescription = contactDescription;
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

    public CrmContactBelongCustomer getContactBelongCustomer() {
        return this.contactBelongCustomer;
    }

    public void setContactBelongCustomer(CrmContactBelongCustomer contactBelongCustomer) {
        this.contactBelongCustomer = contactBelongCustomer;
    }

    public String getContactTitle() {
        return this.contactTitle;
    }

    public void setContactTitle(String contactTitle) {
        this.contactTitle = contactTitle;
    }

    public String getContactCall() {
        return this.contactCall;
    }

    public void setContactCall(String contactCall) {
        this.contactCall = contactCall;
    }

    public String getContactTelephone() {
        return this.contactTelephone;
    }

    public void setContactTelephone(String contactTelephone) {
        this.contactTelephone = contactTelephone;
    }

    public String getContactPhoneNumber() {
        return this.contactPhoneNumber;
    }

    public void setContactPhoneNumber(String contactPhoneNumber) {
        this.contactPhoneNumber = contactPhoneNumber;
    }

    public String getContactEmail() {
        return this.contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getContactSex() {
        return this.contactSex;
    }

    public void setContactSex(String contactSex) {
        this.contactSex = contactSex;
    }

    public String getContactInterest() {
        return this.contactInterest;
    }

    public void setContactInterest(String contactInterest) {
        this.contactInterest = contactInterest;
    }

    public String getContactDescription() {
        return this.contactDescription;
    }

    public void setContactDescription(String contactDescription) {
        this.contactDescription = contactDescription;
    }
}

