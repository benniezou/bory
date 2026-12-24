package com.bory.crm.followup.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.crm.common.domain.CrmAuditEntity;

@TableName("crm_customer_activity_contact")
public class CrmCustomerActivityContact extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("activity_id")
    private Long activityId;

    @TableField("contact_id")
    private Long contactId;

    @TableField(value = "participant_role", updateStrategy = FieldStrategy.ALWAYS)
    private String participantRole;

    @TableField(value = "is_primary", updateStrategy = FieldStrategy.ALWAYS)
    private Integer isPrimary;

    public Long getActivityId() { return activityId; }
    public void setActivityId(Long activityId) { this.activityId = activityId; }
    public Long getContactId() { return contactId; }
    public void setContactId(Long contactId) { this.contactId = contactId; }
    public String getParticipantRole() { return participantRole; }
    public void setParticipantRole(String participantRole) { this.participantRole = participantRole; }
    public Integer getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }
}
