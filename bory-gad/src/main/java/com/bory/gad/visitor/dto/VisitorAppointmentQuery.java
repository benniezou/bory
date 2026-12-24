package com.bory.gad.visitor.dto;

/**
 * 访客来访单列表查询条件（05.2 预约 / 05.3 申请 / 05.4 审核共用）。
 *
 * <p>日期为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss。
 */
public class VisitorAppointmentQuery {


    /** 单号 / 访客姓名 / 来访主题关键字 */
    private String keyword;

    private String status;

    private String sourceType;

    private String appointmentType;

    private Long hostEmployeeId;

    /** 被访部门ID */
    private Long hostDeptId;

    /** 预计到访时间起（yyyy-MM-dd / yyyy-MM-dd HH:mm:ss） */
    private String dateFrom;

    /** 预计到访时间止（yyyy-MM-dd 按当日全天） */
    private String dateTo;

    private int pageNum;

    private int pageSize;

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getAppointmentType() { return appointmentType; }
    public void setAppointmentType(String appointmentType) { this.appointmentType = appointmentType; }
    public Long getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(Long hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public Long getHostDeptId() { return hostDeptId; }
    public void setHostDeptId(Long hostDeptId) { this.hostDeptId = hostDeptId; }
    public String getDateFrom() { return dateFrom; }
    public void setDateFrom(String dateFrom) { this.dateFrom = dateFrom; }
    public String getDateTo() { return dateTo; }
    public void setDateTo(String dateTo) { this.dateTo = dateTo; }
    public int getPageNum() { return pageNum; }
    public void setPageNum(int pageNum) { this.pageNum = pageNum; }
    public int getPageSize() { return pageSize; }
    public void setPageSize(int pageSize) { this.pageSize = pageSize; }
}
