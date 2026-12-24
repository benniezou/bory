package com.bory.gad.affair.seal.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 印章及合同统计查询条件（SEAL-01..07）。 */
public class SealReportQuery {

    private Long sealId;

    private Long departmentId;

    private String currencyCode;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate fromDate;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate toDate;

    private Integer warningDays;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate asOfDate;

    public Long getSealId() { return sealId; }
    public void setSealId(Long sealId) { this.sealId = sealId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(LocalDate fromDate) { this.fromDate = fromDate; }
    public LocalDate getToDate() { return toDate; }
    public void setToDate(LocalDate toDate) { this.toDate = toDate; }
    public Integer getWarningDays() { return warningDays; }
    public void setWarningDays(Integer warningDays) { this.warningDays = warningDays; }
    public LocalDate getAsOfDate() { return asOfDate; }
    public void setAsOfDate(LocalDate asOfDate) { this.asOfDate = asOfDate; }
}
