package com.bory.gad.dorm.daily.vo;

/** 宿舍统计快照视图（ID/比率/金额/时间统一按字符串输出，避免 JS 精度损失）。 */
public class DormStatisticsSnapshotVO {

    private String id;
    private String companyId;
    private String snapshotDate;
    private String buildingId;
    private Integer roomTotal;
    private Integer bedTotal;
    private Integer bedOccupied;
    private Integer bedReserved;
    private Integer bedAvailable;
    private Integer bedMaintenance;
    private Integer employeeCount;
    private String occupancyRate;
    private String monthlyFeeAmount;
    private String outstandingAmount;
    private Integer exceptionCount;
    private String generatedAt;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getSnapshotDate() { return snapshotDate; }
    public void setSnapshotDate(String snapshotDate) { this.snapshotDate = snapshotDate; }
    public String getBuildingId() { return buildingId; }
    public void setBuildingId(String buildingId) { this.buildingId = buildingId; }
    public Integer getRoomTotal() { return roomTotal; }
    public void setRoomTotal(Integer roomTotal) { this.roomTotal = roomTotal; }
    public Integer getBedTotal() { return bedTotal; }
    public void setBedTotal(Integer bedTotal) { this.bedTotal = bedTotal; }
    public Integer getBedOccupied() { return bedOccupied; }
    public void setBedOccupied(Integer bedOccupied) { this.bedOccupied = bedOccupied; }
    public Integer getBedReserved() { return bedReserved; }
    public void setBedReserved(Integer bedReserved) { this.bedReserved = bedReserved; }
    public Integer getBedAvailable() { return bedAvailable; }
    public void setBedAvailable(Integer bedAvailable) { this.bedAvailable = bedAvailable; }
    public Integer getBedMaintenance() { return bedMaintenance; }
    public void setBedMaintenance(Integer bedMaintenance) { this.bedMaintenance = bedMaintenance; }
    public Integer getEmployeeCount() { return employeeCount; }
    public void setEmployeeCount(Integer employeeCount) { this.employeeCount = employeeCount; }
    public String getOccupancyRate() { return occupancyRate; }
    public void setOccupancyRate(String occupancyRate) { this.occupancyRate = occupancyRate; }
    public String getMonthlyFeeAmount() { return monthlyFeeAmount; }
    public void setMonthlyFeeAmount(String monthlyFeeAmount) { this.monthlyFeeAmount = monthlyFeeAmount; }
    public String getOutstandingAmount() { return outstandingAmount; }
    public void setOutstandingAmount(String outstandingAmount) { this.outstandingAmount = outstandingAmount; }
    public Integer getExceptionCount() { return exceptionCount; }
    public void setExceptionCount(Integer exceptionCount) { this.exceptionCount = exceptionCount; }
    public String getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(String generatedAt) { this.generatedAt = generatedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
