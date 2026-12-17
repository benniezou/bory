package com.bory.gad.affair.mail.dto;

import java.time.LocalDateTime;

/** 邮件快递登记新增/修改请求。 */
public class MailUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    /** INCOMING/OUTGOING/INTERNAL */
    private String mailType;

    /** LETTER/PARCEL/DOCUMENT/OTHER，默认 PARCEL */
    private String mailCategory;

    private String trackingNo;

    private String courierCompany;

    private String senderName;

    private String senderCompany;

    private String senderContact;

    private Long recipientEmployeeId;

    private String recipientName;

    private Long recipientDepartmentId;

    private String recipientMobile;

    private Long receivedLocationId;

    private LocalDateTime receivedAt;

    private LocalDateTime sentAt;

    private String mailDescription;

    /** 件数，默认 1，必须 >= 1 */
    private Integer mailQuantity;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getMailType() { return mailType; }
    public void setMailType(String mailType) { this.mailType = mailType; }
    public String getMailCategory() { return mailCategory; }
    public void setMailCategory(String mailCategory) { this.mailCategory = mailCategory; }
    public String getTrackingNo() { return trackingNo; }
    public void setTrackingNo(String trackingNo) { this.trackingNo = trackingNo; }
    public String getCourierCompany() { return courierCompany; }
    public void setCourierCompany(String courierCompany) { this.courierCompany = courierCompany; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }
    public String getSenderCompany() { return senderCompany; }
    public void setSenderCompany(String senderCompany) { this.senderCompany = senderCompany; }
    public String getSenderContact() { return senderContact; }
    public void setSenderContact(String senderContact) { this.senderContact = senderContact; }
    public Long getRecipientEmployeeId() { return recipientEmployeeId; }
    public void setRecipientEmployeeId(Long recipientEmployeeId) { this.recipientEmployeeId = recipientEmployeeId; }
    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
    public Long getRecipientDepartmentId() { return recipientDepartmentId; }
    public void setRecipientDepartmentId(Long recipientDepartmentId) { this.recipientDepartmentId = recipientDepartmentId; }
    public String getRecipientMobile() { return recipientMobile; }
    public void setRecipientMobile(String recipientMobile) { this.recipientMobile = recipientMobile; }
    public Long getReceivedLocationId() { return receivedLocationId; }
    public void setReceivedLocationId(Long receivedLocationId) { this.receivedLocationId = receivedLocationId; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime receivedAt) { this.receivedAt = receivedAt; }
    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }
    public String getMailDescription() { return mailDescription; }
    public void setMailDescription(String mailDescription) { this.mailDescription = mailDescription; }
    public Integer getMailQuantity() { return mailQuantity; }
    public void setMailQuantity(Integer mailQuantity) { this.mailQuantity = mailQuantity; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
