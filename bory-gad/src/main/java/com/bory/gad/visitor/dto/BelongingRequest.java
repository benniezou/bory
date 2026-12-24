package com.bory.gad.visitor.dto;

/** 携带物品登记请求（05.9 物品登记）。 */
public class BelongingRequest {


    /** 来访单ID（统一来访主表） */
    private Long appointmentId;

    private Long checkinId;

    /** EQUIPMENT/TOOL/GOODS/PERSONAL/OTHER */
    private String belongingType;

    private String belongingName;

    private String specification;

    private String serialNo;

    /** 数量（字符串，可空默认 1，须大于 0） */
    private String quantity;

    private String unitCode;

    private String remark;

    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getBelongingType() { return belongingType; }
    public void setBelongingType(String belongingType) { this.belongingType = belongingType; }
    public String getBelongingName() { return belongingName; }
    public void setBelongingName(String belongingName) { this.belongingName = belongingName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
