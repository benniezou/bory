package com.bory.gad.vendor.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 状态动作结果：预览与执行共用。
 *
 * <p>预览时 {@code blockers} 非空表示「不能执行」，此时 currentStatus 仍是原状态；
 * 执行成功时 blockers 一定为空。前端不需要两套结构。
 */
public class VendorActionResultVO {

    private String providerId;

    private String previousStatus;

    private String previousStatusDescription;

    private String currentStatus;

    private String currentStatusDescription;

    /**
     * 本次动作的目标状态。预览时必须返回它，否则前端只知道「现在是什么」，
     * 无法在确认弹窗里写清「将变更为 暂停」。
     */
    private String targetStatus;

    private String targetStatusDescription;

    private Integer version;

    private List<VendorActionBlockerVO> blockers =
            new ArrayList<VendorActionBlockerVO>();

    public VendorActionResultVO() {
    }

    public String getProviderId() {
        return providerId;
    }

    public void setProviderId(String providerId) {
        this.providerId = providerId;
    }

    public String getPreviousStatus() {
        return previousStatus;
    }

    public void setPreviousStatus(String previousStatus) {
        this.previousStatus = previousStatus;
    }

    public String getPreviousStatusDescription() {
        return previousStatusDescription;
    }

    public void setPreviousStatusDescription(String previousStatusDescription) {
        this.previousStatusDescription = previousStatusDescription;
    }

    public String getCurrentStatus() {
        return currentStatus;
    }

    public void setCurrentStatus(String currentStatus) {
        this.currentStatus = currentStatus;
    }

    public String getCurrentStatusDescription() {
        return currentStatusDescription;
    }

    public void setCurrentStatusDescription(String currentStatusDescription) {
        this.currentStatusDescription = currentStatusDescription;
    }

    public String getTargetStatus() {
        return targetStatus;
    }

    public void setTargetStatus(String targetStatus) {
        this.targetStatus = targetStatus;
    }

    public String getTargetStatusDescription() {
        return targetStatusDescription;
    }

    public void setTargetStatusDescription(String targetStatusDescription) {
        this.targetStatusDescription = targetStatusDescription;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public List<VendorActionBlockerVO> getBlockers() {
        return blockers;
    }

    public void setBlockers(List<VendorActionBlockerVO> blockers) {
        this.blockers = blockers == null
                ? new ArrayList<VendorActionBlockerVO>() : blockers;
    }
}
