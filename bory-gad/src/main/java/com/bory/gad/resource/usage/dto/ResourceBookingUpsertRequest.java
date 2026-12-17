package com.bory.gad.resource.usage.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 共享资源预约新增/修改请求。
 */
public class ResourceBookingUpsertRequest {

    private Long companyId;
    private Long resourceId;
    private Long applicantDeptId;
    private String bookingPurpose;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private BigDecimal bookingQty;
    private Integer attendeeCount;
    private Integer ruleVersion;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getResourceId() {
        return resourceId;
    }

    public void setResourceId(Long resourceId) {
        this.resourceId = resourceId;
    }

    public Long getApplicantDeptId() {
        return applicantDeptId;
    }

    public void setApplicantDeptId(Long applicantDeptId) {
        this.applicantDeptId = applicantDeptId;
    }

    public String getBookingPurpose() {
        return bookingPurpose;
    }

    public void setBookingPurpose(String bookingPurpose) {
        this.bookingPurpose = bookingPurpose;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public void setStartAt(LocalDateTime startAt) {
        this.startAt = startAt;
    }

    public LocalDateTime getEndAt() {
        return endAt;
    }

    public void setEndAt(LocalDateTime endAt) {
        this.endAt = endAt;
    }

    public BigDecimal getBookingQty() {
        return bookingQty;
    }

    public void setBookingQty(BigDecimal bookingQty) {
        this.bookingQty = bookingQty;
    }

    public Integer getAttendeeCount() {
        return attendeeCount;
    }

    public void setAttendeeCount(Integer attendeeCount) {
        this.attendeeCount = attendeeCount;
    }

    public Integer getRuleVersion() {
        return ruleVersion;
    }

    public void setRuleVersion(Integer ruleVersion) {
        this.ruleVersion = ruleVersion;
    }
}
