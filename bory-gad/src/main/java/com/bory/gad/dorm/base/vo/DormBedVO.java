package com.bory.gad.dorm.base.vo;

/** 宿舍床位视图。 */
public class DormBedVO {

    private String id;

    private String companyId;

    private String buildingId;

    private String roomId;

    private String bedCode;

    private String bedName;

    private Integer bedSequence;

    private String monthlyRent;

    private String monthlyServiceFee;

    private String status;

    private String remark;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getBuildingId() { return buildingId; }
    public void setBuildingId(String buildingId) { this.buildingId = buildingId; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getBedCode() { return bedCode; }
    public void setBedCode(String bedCode) { this.bedCode = bedCode; }
    public String getBedName() { return bedName; }
    public void setBedName(String bedName) { this.bedName = bedName; }
    public Integer getBedSequence() { return bedSequence; }
    public void setBedSequence(Integer bedSequence) { this.bedSequence = bedSequence; }
    public String getMonthlyRent() { return monthlyRent; }
    public void setMonthlyRent(String monthlyRent) { this.monthlyRent = monthlyRent; }
    public String getMonthlyServiceFee() { return monthlyServiceFee; }
    public void setMonthlyServiceFee(String monthlyServiceFee) { this.monthlyServiceFee = monthlyServiceFee; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
