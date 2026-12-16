package com.bory.gad.vendor.dto;

/**
 * 分类移动请求。
 *
 * <p>`newParentId` 为空表示**移到根**（成为本归属的顶层分类），
 * 这是合法的移动目标，不能和「没填」混为一谈——所以字段可为空且不校验非空。
 *
 * <p>必须带 `version`：移动会重写整棵子树的路径，
 * 两个人同时移动同一棵子树的结果是不可合并的树。
 */
public class VendorCategoryMoveRequest {

    private Long newParentId;

    private Integer version;

    private String reason;

    public VendorCategoryMoveRequest() {
    }

    public Long getNewParentId() {
        return newParentId;
    }

    public void setNewParentId(Long newParentId) {
        this.newParentId = newParentId;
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
