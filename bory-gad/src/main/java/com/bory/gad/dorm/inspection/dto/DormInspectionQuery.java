package com.bory.gad.dorm.inspection.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 宿舍检查执行记录分页查询。 */
public class DormInspectionQuery {

    private Long companyId;
    private Long planId;
    private Long buildingId;
    private Long floorId;
    private Long roomId;
    private String inspectionType;
    private String inspectionResult;
    private String status;
    private Long inspectorEmployeeId;
    private String keyword;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime inspectionFrom;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime inspectionTo;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String inspectionType) { this.inspectionType = inspectionType; }
    public String getInspectionResult() { return inspectionResult; }
    public void setInspectionResult(String inspectionResult) { this.inspectionResult = inspectionResult; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getInspectorEmployeeId() { return inspectorEmployeeId; }
    public void setInspectorEmployeeId(Long inspectorEmployeeId) { this.inspectorEmployeeId = inspectorEmployeeId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getInspectionFrom() { return inspectionFrom; }
    public void setInspectionFrom(LocalDateTime inspectionFrom) { this.inspectionFrom = inspectionFrom; }
    public LocalDateTime getInspectionTo() { return inspectionTo; }
    public void setInspectionTo(LocalDateTime inspectionTo) { this.inspectionTo = inspectionTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
