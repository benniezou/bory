package com.bory.gad.purchase.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 采购看板待办计数（菜单 4700 采购看板）。
 *
 * <p>计数为 {@code null} 表示当前用户没有该单据的查看权限，前端必须显示为「无权查看」而不是 0——
 * 把无权限渲染成 0 会让用户误判「没有待办」。
 */
public class SupplyDashboardTodoVO {

    private String companyId;

    /** 数据时点，看板卡片必须展示，避免把缓存值当实时值。 */
    private String dataTime;

    /** 无权限的卡片编码（与 counts 同步维护）。 */
    private List<String> deniedCodes = new ArrayList<>();

    private Long pendingConfirmItemCount;

    private Long pendingReviewRequestCount;

    private Long unassignedTaskCount;

    private Long inProgressTaskCount;

    /** 指派给我的进行中任务。 */
    private Long myInProgressTaskCount;

    private Long pendingConfirmExecutionCount;

    private Long pendingAcceptanceCount;

    private Long pendingInboundCount;

    private Long pendingInboundReviewCount;

    private Long openExceptionCount;

    /** 指派给我的在办异常。 */
    private Long myOpenExceptionCount;

    private Long openReconciliationDiffCount;

    /** 滚动超 3 期需升级处理的差异。 */
    private Long escalatedReconciliationDiffCount;

    private Long openMonthCloseCount;

    public String getCompanyId() {
        return companyId;
    }

    public void setCompanyId(String companyId) {
        this.companyId = companyId;
    }

    public String getDataTime() {
        return dataTime;
    }

    public void setDataTime(String dataTime) {
        this.dataTime = dataTime;
    }

    public List<String> getDeniedCodes() {
        return deniedCodes;
    }

    public void setDeniedCodes(List<String> deniedCodes) {
        this.deniedCodes = deniedCodes == null ? new ArrayList<>() : deniedCodes;
    }

    public Long getPendingConfirmItemCount() {
        return pendingConfirmItemCount;
    }

    public void setPendingConfirmItemCount(Long pendingConfirmItemCount) {
        this.pendingConfirmItemCount = pendingConfirmItemCount;
    }

    public Long getPendingReviewRequestCount() {
        return pendingReviewRequestCount;
    }

    public void setPendingReviewRequestCount(Long pendingReviewRequestCount) {
        this.pendingReviewRequestCount = pendingReviewRequestCount;
    }

    public Long getUnassignedTaskCount() {
        return unassignedTaskCount;
    }

    public void setUnassignedTaskCount(Long unassignedTaskCount) {
        this.unassignedTaskCount = unassignedTaskCount;
    }

    public Long getInProgressTaskCount() {
        return inProgressTaskCount;
    }

    public void setInProgressTaskCount(Long inProgressTaskCount) {
        this.inProgressTaskCount = inProgressTaskCount;
    }

    public Long getMyInProgressTaskCount() {
        return myInProgressTaskCount;
    }

    public void setMyInProgressTaskCount(Long myInProgressTaskCount) {
        this.myInProgressTaskCount = myInProgressTaskCount;
    }

    public Long getPendingConfirmExecutionCount() {
        return pendingConfirmExecutionCount;
    }

    public void setPendingConfirmExecutionCount(Long pendingConfirmExecutionCount) {
        this.pendingConfirmExecutionCount = pendingConfirmExecutionCount;
    }

    public Long getPendingAcceptanceCount() {
        return pendingAcceptanceCount;
    }

    public void setPendingAcceptanceCount(Long pendingAcceptanceCount) {
        this.pendingAcceptanceCount = pendingAcceptanceCount;
    }

    public Long getPendingInboundCount() {
        return pendingInboundCount;
    }

    public void setPendingInboundCount(Long pendingInboundCount) {
        this.pendingInboundCount = pendingInboundCount;
    }

    public Long getPendingInboundReviewCount() {
        return pendingInboundReviewCount;
    }

    public void setPendingInboundReviewCount(Long pendingInboundReviewCount) {
        this.pendingInboundReviewCount = pendingInboundReviewCount;
    }

    public Long getOpenExceptionCount() {
        return openExceptionCount;
    }

    public void setOpenExceptionCount(Long openExceptionCount) {
        this.openExceptionCount = openExceptionCount;
    }

    public Long getMyOpenExceptionCount() {
        return myOpenExceptionCount;
    }

    public void setMyOpenExceptionCount(Long myOpenExceptionCount) {
        this.myOpenExceptionCount = myOpenExceptionCount;
    }

    public Long getOpenReconciliationDiffCount() {
        return openReconciliationDiffCount;
    }

    public void setOpenReconciliationDiffCount(Long openReconciliationDiffCount) {
        this.openReconciliationDiffCount = openReconciliationDiffCount;
    }

    public Long getEscalatedReconciliationDiffCount() {
        return escalatedReconciliationDiffCount;
    }

    public void setEscalatedReconciliationDiffCount(Long escalatedReconciliationDiffCount) {
        this.escalatedReconciliationDiffCount = escalatedReconciliationDiffCount;
    }

    public Long getOpenMonthCloseCount() {
        return openMonthCloseCount;
    }

    public void setOpenMonthCloseCount(Long openMonthCloseCount) {
        this.openMonthCloseCount = openMonthCloseCount;
    }
}
