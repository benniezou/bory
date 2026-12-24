package com.bory.gad.visitor.dto;

/** 访客车辆列表查询条件。 */
public class VehicleQuery {


    /** 来访单ID（统一来访主表子表筛选） */
    private Long appointmentId;

    private Long checkinId;

    /** 车牌号关键字（自动转大写去首尾空白） */
    private String keyword;

    private String vehicleStatus;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getVehicleStatus() { return vehicleStatus; }
    public void setVehicleStatus(String vehicleStatus) { this.vehicleStatus = vehicleStatus; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
