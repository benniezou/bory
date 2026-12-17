package com.bory.gad.dorm.base.dto;

import java.math.BigDecimal;

/** 宿舍床位新增/修改请求（床位编码公司内唯一、床位序号房间内唯一；新增固定 AVAILABLE）。 */
public class DormBedUpsertRequest {

    private Long id;

    private Long companyId;

    private Long buildingId;

    private Long roomId;

    private String bedCode;

    private String bedName;

    private Integer bedSequence;

    private BigDecimal monthlyRent;

    private BigDecimal monthlyServiceFee;

    private String remark;

    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getBedCode() { return bedCode; }
    public void setBedCode(String bedCode) { this.bedCode = bedCode; }
    public String getBedName() { return bedName; }
    public void setBedName(String bedName) { this.bedName = bedName; }
    public Integer getBedSequence() { return bedSequence; }
    public void setBedSequence(Integer bedSequence) { this.bedSequence = bedSequence; }
    public BigDecimal getMonthlyRent() { return monthlyRent; }
    public void setMonthlyRent(BigDecimal monthlyRent) { this.monthlyRent = monthlyRent; }
    public BigDecimal getMonthlyServiceFee() { return monthlyServiceFee; }
    public void setMonthlyServiceFee(BigDecimal monthlyServiceFee) { this.monthlyServiceFee = monthlyServiceFee; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
