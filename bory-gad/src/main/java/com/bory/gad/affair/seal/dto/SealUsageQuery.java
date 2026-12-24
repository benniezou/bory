package com.bory.gad.affair.seal.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 实际用印记录列表查询条件。 */
public class SealUsageQuery {

    private Long applicationId;

    private Long sealId;

    private String usageStatus;

    private String usageResult;

    private Long operatorEmployeeId;

    private String keyword;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime usageTimeFrom;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime usageTimeTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getSealId() { return sealId; }
    public void setSealId(Long sealId) { this.sealId = sealId; }
    public String getUsageStatus() { return usageStatus; }
    public void setUsageStatus(String usageStatus) { this.usageStatus = usageStatus; }
    public String getUsageResult() { return usageResult; }
    public void setUsageResult(String usageResult) { this.usageResult = usageResult; }
    public Long getOperatorEmployeeId() { return operatorEmployeeId; }
    public void setOperatorEmployeeId(Long operatorEmployeeId) { this.operatorEmployeeId = operatorEmployeeId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getUsageTimeFrom() { return usageTimeFrom; }
    public void setUsageTimeFrom(LocalDateTime usageTimeFrom) { this.usageTimeFrom = usageTimeFrom; }
    public LocalDateTime getUsageTimeTo() { return usageTimeTo; }
    public void setUsageTimeTo(LocalDateTime usageTimeTo) { this.usageTimeTo = usageTimeTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
