package com.bory.gad.vendor.dto;

/**
 * 分类启停/删除的状态命令。
 *
 * <p>`version` 必填：这三个动作都会改 `version_no`，
 * 不带版本的「停用」等于让最后提交的人赢，前面的界面看到的是旧数据。
 *
 * <p>`reason` 可空但会落历史：不做成必填，是因为「误建后立即停用」这种场景
 * 逼用户写原因只会得到一堆「无」。
 */
public class VendorCategoryStatusRequest {

    private Integer version;

    private String reason;

    public VendorCategoryStatusRequest() {
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
