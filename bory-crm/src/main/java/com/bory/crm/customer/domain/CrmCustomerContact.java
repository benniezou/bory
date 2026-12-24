package com.bory.crm.customer.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.crm.common.domain.CrmAuditEntity;

@TableName("crm_customer_contact")
public class CrmCustomerContact extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("customer_id")
    private Long customerId;

    @TableField(value = "contact_name", updateStrategy = FieldStrategy.ALWAYS)
    private String contactName;

    @TableField(value = "department_name", updateStrategy = FieldStrategy.ALWAYS)
    private String departmentName;

    @TableField(value = "position_name", updateStrategy = FieldStrategy.ALWAYS)
    private String positionName;

    @TableField(value = "mobile", updateStrategy = FieldStrategy.ALWAYS)
    private String mobile;

    @TableField(value = "telephone", updateStrategy = FieldStrategy.ALWAYS)
    private String telephone;

    @TableField(value = "email", updateStrategy = FieldStrategy.ALWAYS)
    private String email;

    @TableField(value = "wechat_or_messaging", updateStrategy = FieldStrategy.ALWAYS)
    private String wechatOrMessaging;

    @TableField(value = "decision_role", updateStrategy = FieldStrategy.ALWAYS)
    private String decisionRole;

    @TableField(value = "preferred_contact_method", updateStrategy = FieldStrategy.ALWAYS)
    private String preferredContactMethod;

    @TableField(value = "is_primary", updateStrategy = FieldStrategy.ALWAYS)
    private Integer isPrimary;

    @TableField(value = "contact_status", updateStrategy = FieldStrategy.ALWAYS)
    private String contactStatus;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public String getPositionName() { return positionName; }
    public void setPositionName(String positionName) { this.positionName = positionName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getWechatOrMessaging() { return wechatOrMessaging; }
    public void setWechatOrMessaging(String wechatOrMessaging) { this.wechatOrMessaging = wechatOrMessaging; }
    public String getDecisionRole() { return decisionRole; }
    public void setDecisionRole(String decisionRole) { this.decisionRole = decisionRole; }
    public String getPreferredContactMethod() { return preferredContactMethod; }
    public void setPreferredContactMethod(String preferredContactMethod) { this.preferredContactMethod = preferredContactMethod; }
    public Integer getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }
    public String getContactStatus() { return contactStatus; }
    public void setContactStatus(String contactStatus) { this.contactStatus = contactStatus; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
