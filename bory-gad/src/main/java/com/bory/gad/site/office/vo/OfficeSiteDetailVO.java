package com.bory.gad.site.office.vo;

/**
 * 办公场所详情。
 *
 * <p>在列表行基础上补暂停/关闭信息与版本号。
 * 注意：DDL 没有独立 suspended_reason / closed_reason，只有 status_reason 一列，
 * 这里按当前状态拆成两个展示字段，写接口仍然只收一个 reason。
 */
public class OfficeSiteDetailVO extends OfficeSiteListVO {

    private String createdByName;

    private String updatedByName;

    private String suspendedAt;

    private String suspendedReason;

    private String closedAt;

    private String closedReason;

    private String statusReason;

    /** 乐观锁版本号，编辑与动作提交时原样回传 */
    private Integer version;

    public OfficeSiteDetailVO() {
    }

    public String getCreatedByName() {
        return createdByName;
    }

    public void setCreatedByName(String createdByName) {
        this.createdByName = createdByName;
    }

    public String getUpdatedByName() {
        return updatedByName;
    }

    public void setUpdatedByName(String updatedByName) {
        this.updatedByName = updatedByName;
    }

    public String getSuspendedAt() {
        return suspendedAt;
    }

    public void setSuspendedAt(String suspendedAt) {
        this.suspendedAt = suspendedAt;
    }

    public String getSuspendedReason() {
        return suspendedReason;
    }

    public void setSuspendedReason(String suspendedReason) {
        this.suspendedReason = suspendedReason;
    }

    public String getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(String closedAt) {
        this.closedAt = closedAt;
    }

    public String getClosedReason() {
        return closedReason;
    }

    public void setClosedReason(String closedReason) {
        this.closedReason = closedReason;
    }

    public String getStatusReason() {
        return statusReason;
    }

    public void setStatusReason(String statusReason) {
        this.statusReason = statusReason;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
}
