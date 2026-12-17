package com.bory.gad.dorm.daily.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 宿舍访客登记分页查询。 */
public class DormVisitorQuery {

    private Long companyId;
    private Long residentEmployeeId;
    private Long buildingId;
    private Long roomId;
    private String status;
    private Long recordedBy;
    private String keyword;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime expectedArrivalFrom;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime expectedArrivalTo;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime actualArrivalFrom;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime actualArrivalTo;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getResidentEmployeeId() { return residentEmployeeId; }
    public void setResidentEmployeeId(Long residentEmployeeId) { this.residentEmployeeId = residentEmployeeId; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getRecordedBy() { return recordedBy; }
    public void setRecordedBy(Long recordedBy) { this.recordedBy = recordedBy; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getExpectedArrivalFrom() { return expectedArrivalFrom; }
    public void setExpectedArrivalFrom(LocalDateTime expectedArrivalFrom) { this.expectedArrivalFrom = expectedArrivalFrom; }
    public LocalDateTime getExpectedArrivalTo() { return expectedArrivalTo; }
    public void setExpectedArrivalTo(LocalDateTime expectedArrivalTo) { this.expectedArrivalTo = expectedArrivalTo; }
    public LocalDateTime getActualArrivalFrom() { return actualArrivalFrom; }
    public void setActualArrivalFrom(LocalDateTime actualArrivalFrom) { this.actualArrivalFrom = actualArrivalFrom; }
    public LocalDateTime getActualArrivalTo() { return actualArrivalTo; }
    public void setActualArrivalTo(LocalDateTime actualArrivalTo) { this.actualArrivalTo = actualArrivalTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
