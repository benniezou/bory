package com.bory.gad.visitor.dto;

/** 车辆停车登记请求（05.9 停车登记）。 */
public class VehicleParkingRequest {

    private Long companyId;

    /** 乐观锁版本（必填，取详情返回值） */
    private Integer version;

    private Long parkingLocationId;

    private String parkingSpace;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getParkingLocationId() { return parkingLocationId; }
    public void setParkingLocationId(Long parkingLocationId) { this.parkingLocationId = parkingLocationId; }
    public String getParkingSpace() { return parkingSpace; }
    public void setParkingSpace(String parkingSpace) { this.parkingSpace = parkingSpace; }
}
