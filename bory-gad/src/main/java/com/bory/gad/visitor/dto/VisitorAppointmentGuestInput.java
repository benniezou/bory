package com.bory.gad.visitor.dto;

/**
 * 来访单人员明细入参（团体来访）。
 *
 * <p>主键口径：visitorId 必填，指向访客档案 gad_visitor.id；
 * 姓名/手机/单位等均由档案派生，不再接收子表快照字段（旧字段保留仅作兼容忽略）。
 */
public class VisitorAppointmentGuestInput {

    /** 访客档案ID（必填） */
    private Long visitorId;

    /** 访客序号（可空，按录入顺序 1..n 自动编号；重复序号拒绝） */
    private Integer guestSequence;

    private Boolean isPrimaryContact;

    private String remark;

    /** 兼容旧入参，服务端忽略 */
    private String guestName;

    /** 兼容旧入参，服务端忽略 */
    private String mobile;

    /** 兼容旧入参，服务端忽略 */
    private String organizationName;

    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public Integer getGuestSequence() { return guestSequence; }
    public void setGuestSequence(Integer guestSequence) { this.guestSequence = guestSequence; }
    public Boolean getIsPrimaryContact() { return isPrimaryContact; }
    public void setIsPrimaryContact(Boolean isPrimaryContact) { this.isPrimaryContact = isPrimaryContact; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getGuestName() { return guestName; }
    public void setGuestName(String guestName) { this.guestName = guestName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
}
