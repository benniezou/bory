package com.bory.gad.visitor.dto;

/** 携带物品列表查询条件。 */
public class BelongingQuery {


    /** 来访单ID（统一来访主表子表筛选） */
    private Long appointmentId;

    private Long checkinId;

    /** 物品登记编号 / 物品名称 / 序列号关键字 */
    private String keyword;

    private String entryStatus;

    private String belongingType;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getEntryStatus() { return entryStatus; }
    public void setEntryStatus(String entryStatus) { this.entryStatus = entryStatus; }
    public String getBelongingType() { return belongingType; }
    public void setBelongingType(String belongingType) { this.belongingType = belongingType; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
