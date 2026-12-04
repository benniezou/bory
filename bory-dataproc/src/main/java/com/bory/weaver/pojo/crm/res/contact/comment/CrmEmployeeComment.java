
package com.bory.weaver.pojo.crm.res.contact.comment;

import java.io.Serializable;

public class CrmEmployeeComment
implements Serializable {
    private String id;
    private String tenantKey;
    private Integer deleteType;
    private String targetId;
    private String subtargetId;
    private String visitType;
    private String targetName;
    private String content;
    private String originContent;
    private String addTime;
    private String module;
    private String saleChanceId;
    private String saleChanceName;
    private String customerName;
    private String customerId;
    private String rawContent;
    private CrmCommentor commentor;
    private String contactName;
    private String contactId;
    private String contractName;
    private String contractId;

    public String getSubtargetId() {
        return this.subtargetId;
    }

    public void setSubtargetId(String subtargetId) {
        this.subtargetId = subtargetId;
    }

    public String getVisitType() {
        return this.visitType;
    }

    public void setVisitType(String visitType) {
        this.visitType = visitType;
    }

    public String getContactName() {
        return this.contactName;
    }

    public void setContactName(String contactName) {
        this.contactName = contactName;
    }

    public String getContactId() {
        return this.contactId;
    }

    public void setContactId(String contactId) {
        this.contactId = contactId;
    }

    public String getContractName() {
        return this.contractName;
    }

    public void setContractName(String contractName) {
        this.contractName = contractName;
    }

    public String getContractId() {
        return this.contractId;
    }

    public void setContractId(String contractId) {
        this.contractId = contractId;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public Integer getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(Integer deleteType) {
        this.deleteType = deleteType;
    }

    public String getTargetId() {
        return this.targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public String getTargetName() {
        return this.targetName;
    }

    public void setTargetName(String targetName) {
        this.targetName = targetName;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getOriginContent() {
        return this.originContent;
    }

    public void setOriginContent(String originContent) {
        this.originContent = originContent;
    }

    public String getAddTime() {
        return this.addTime;
    }

    public void setAddTime(String addTime) {
        this.addTime = addTime;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getSaleChanceId() {
        return this.saleChanceId;
    }

    public void setSaleChanceId(String saleChanceId) {
        this.saleChanceId = saleChanceId;
    }

    public String getSaleChanceName() {
        return this.saleChanceName;
    }

    public void setSaleChanceName(String saleChanceName) {
        this.saleChanceName = saleChanceName;
    }

    public String getCustomerName() {
        return this.customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerId() {
        return this.customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getRawContent() {
        return this.rawContent;
    }

    public void setRawContent(String rawContent) {
        this.rawContent = rawContent;
    }

    public CrmCommentor getCommentor() {
        return this.commentor;
    }

    public void setCommentor(CrmCommentor commentor) {
        this.commentor = commentor;
    }
}

