package com.bory.gad.affair.mail.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 邮件快递收发登记（表 gad_mail_register，GAD-09 批次2B）。
 *
 * <p>mail_status：REGISTERED（已登记）→ RECEIVED（已接收）→ NOTIFIED（已通知）→ PICKED_UP（已领取）
 * → DELIVERED（已交付）；REGISTERED/RECEIVED/NOTIFIED/PICKED_UP → RETURNED（已退回）；
 * REGISTERED/RECEIVED/NOTIFIED → CANCELLED（已取消）。同公司下 mail_no 唯一。
 */
@TableName("gad_mail_register")
public class MailRegister implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("mail_no")
    private String mailNo;

    @TableField("mail_type")
    private String mailType;

    @TableField("mail_category")
    private String mailCategory;

    @TableField("tracking_no")
    private String trackingNo;

    @TableField("courier_company")
    private String courierCompany;

    @TableField("sender_name")
    private String senderName;

    @TableField("sender_company")
    private String senderCompany;

    @TableField("sender_contact")
    private String senderContact;

    @TableField("recipient_employee_id")
    private Long recipientEmployeeId;

    @TableField("recipient_name")
    private String recipientName;

    @TableField("recipient_department_id")
    private Long recipientDepartmentId;

    @TableField("recipient_mobile")
    private String recipientMobile;

    @TableField("received_location_id")
    private Long receivedLocationId;

    @TableField("received_at")
    private LocalDateTime receivedAt;

    @TableField("sent_at")
    private LocalDateTime sentAt;

    @TableField("mail_description")
    private String mailDescription;

    @TableField("mail_quantity")
    private Integer mailQuantity;

    @TableField("mail_status")
    private String mailStatus;

    @TableField("notified_at")
    private LocalDateTime notifiedAt;

    @TableField("picked_up_at")
    private LocalDateTime pickedUpAt;

    @TableField("remark")
    private String remark;

    @TableField("registered_by")
    private Long registeredBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getMailNo() { return mailNo; }
    public void setMailNo(String mailNo) { this.mailNo = mailNo; }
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
    public String getMailStatus() { return mailStatus; }
    public void setMailStatus(String mailStatus) { this.mailStatus = mailStatus; }
    public LocalDateTime getNotifiedAt() { return notifiedAt; }
    public void setNotifiedAt(LocalDateTime notifiedAt) { this.notifiedAt = notifiedAt; }
    public LocalDateTime getPickedUpAt() { return pickedUpAt; }
    public void setPickedUpAt(LocalDateTime pickedUpAt) { this.pickedUpAt = pickedUpAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getRegisteredBy() { return registeredBy; }
    public void setRegisteredBy(Long registeredBy) { this.registeredBy = registeredBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
