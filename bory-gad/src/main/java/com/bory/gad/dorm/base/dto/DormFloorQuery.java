package com.bory.gad.dorm.base.dto;

/** 宿舍楼层分页查询条件（楼层表无归属列，按所属楼栋校验）。 */
public class DormFloorQuery {


    private Long buildingId;

    private String status;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
