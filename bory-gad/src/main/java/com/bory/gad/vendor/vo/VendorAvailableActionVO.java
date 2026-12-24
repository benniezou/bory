package com.bory.gad.vendor.vo;

/**
 * 可执行动作（详情页按钮的唯一来源）。
 *
 * <p>三个层次必须分开，混在一起前端就没法给出正确提示：
 * <ul>
 *   <li>{@code permitted}：当前用户有没有这个动作的权限码；</li>
 *   <li>{@code enabled}：状态是否允许 + 前置检查是否通过 + 是否有权限；</li>
 *   <li>{@code disabledReason}：为什么不能点（状态不允许 / 无权限 / 存在阻止项 / 检查未接入）。</li>
 * </ul>
 *
 * <p>`enabled=true` 只是「现在看起来可以」，执行接口仍会重新检查全部条件——
 * 页面停留期间数据可能已经变了。
 */
public class VendorAvailableActionVO {

    private String actionCode;

    private String actionName;

    private String permissionCode;

    private boolean permitted;

    private boolean enabled;

    private String disabledReason;

    public VendorAvailableActionVO() {
    }

    public String getActionCode() {
        return actionCode;
    }

    public void setActionCode(String actionCode) {
        this.actionCode = actionCode;
    }

    public String getActionName() {
        return actionName;
    }

    public void setActionName(String actionName) {
        this.actionName = actionName;
    }

    public String getPermissionCode() {
        return permissionCode;
    }

    public void setPermissionCode(String permissionCode) {
        this.permissionCode = permissionCode;
    }

    public boolean isPermitted() {
        return permitted;
    }

    public void setPermitted(boolean permitted) {
        this.permitted = permitted;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getDisabledReason() {
        return disabledReason;
    }

    public void setDisabledReason(String disabledReason) {
        this.disabledReason = disabledReason;
    }
}
