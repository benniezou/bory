package com.bory.gad.visitor.vo;

import java.util.Map;

/** 访客统计概览出参（05.12 统计看板：计数统一字符串出）。 */
public class VisitorStatsVO {

    private String totalVisitors;

    private String appointmentCount;

    private String checkinCount;

    private String onSiteCount;

    private String pendingReviewCount;

    private String overdueCount;

    private String activeRestrictionCount;

    private String openExceptionCount;

    private String activePassCount;

    /** 来访单按状态分组计数 */
    private Map<String, String> appointmentStatusCounts;

    /** 有效访客按分类分组计数 */
    private Map<String, String> visitorCategoryCounts;

    private String dateFrom;

    private String dateTo;

    public String getTotalVisitors() { return totalVisitors; }
    public void setTotalVisitors(String totalVisitors) { this.totalVisitors = totalVisitors; }
    public String getAppointmentCount() { return appointmentCount; }
    public void setAppointmentCount(String appointmentCount) { this.appointmentCount = appointmentCount; }
    public String getCheckinCount() { return checkinCount; }
    public void setCheckinCount(String checkinCount) { this.checkinCount = checkinCount; }
    public String getOnSiteCount() { return onSiteCount; }
    public void setOnSiteCount(String onSiteCount) { this.onSiteCount = onSiteCount; }
    public String getPendingReviewCount() { return pendingReviewCount; }
    public void setPendingReviewCount(String pendingReviewCount) { this.pendingReviewCount = pendingReviewCount; }
    public String getOverdueCount() { return overdueCount; }
    public void setOverdueCount(String overdueCount) { this.overdueCount = overdueCount; }
    public String getActiveRestrictionCount() { return activeRestrictionCount; }
    public void setActiveRestrictionCount(String activeRestrictionCount) { this.activeRestrictionCount = activeRestrictionCount; }
    public String getOpenExceptionCount() { return openExceptionCount; }
    public void setOpenExceptionCount(String openExceptionCount) { this.openExceptionCount = openExceptionCount; }
    public String getActivePassCount() { return activePassCount; }
    public void setActivePassCount(String activePassCount) { this.activePassCount = activePassCount; }
    public Map<String, String> getAppointmentStatusCounts() { return appointmentStatusCounts; }
    public void setAppointmentStatusCounts(Map<String, String> appointmentStatusCounts) { this.appointmentStatusCounts = appointmentStatusCounts; }
    public Map<String, String> getVisitorCategoryCounts() { return visitorCategoryCounts; }
    public void setVisitorCategoryCounts(Map<String, String> visitorCategoryCounts) { this.visitorCategoryCounts = visitorCategoryCounts; }
    public String getDateFrom() { return dateFrom; }
    public void setDateFrom(String dateFrom) { this.dateFrom = dateFrom; }
    public String getDateTo() { return dateTo; }
    public void setDateTo(String dateTo) { this.dateTo = dateTo; }
}
