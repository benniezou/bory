package com.bory.gad.vendor.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 阻止原因查询结果。
 *
 * <p>必须按动作查询：启用、暂停、关闭的前置条件不同，
 * 一个不带 actionCode 的「阻止原因列表」只会把不同动作的条件混在一起，前端无法判断该拦哪个按钮。
 *
 * <p>`checkerAvailable=false` 表示这个动作的检查器根本还没接入。
 * 此时 `canExecute` 一定为 false，并且 blockers 里会有一条说明原因——
 * 不能让它看起来像「检查通过」。
 */
public class VendorBlockerQueryVO {

    private String providerId;

    private String actionCode;

    private String actionName;

    /** 状态机层面是否允许该动作。 */
    private boolean stateAllowed;

    /** 是否已有检查器声明支持该动作。 */
    private boolean checkerAvailable;

    private boolean canExecute;

    private List<VendorActionBlockerVO> blockers =
            new ArrayList<VendorActionBlockerVO>();

    public VendorBlockerQueryVO() {
    }

    public String getProviderId() {
        return providerId;
    }

    public void setProviderId(String providerId) {
        this.providerId = providerId;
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

    public boolean isStateAllowed() {
        return stateAllowed;
    }

    public void setStateAllowed(boolean stateAllowed) {
        this.stateAllowed = stateAllowed;
    }

    public boolean isCheckerAvailable() {
        return checkerAvailable;
    }

    public void setCheckerAvailable(boolean checkerAvailable) {
        this.checkerAvailable = checkerAvailable;
    }

    public boolean isCanExecute() {
        return canExecute;
    }

    public void setCanExecute(boolean canExecute) {
        this.canExecute = canExecute;
    }

    public List<VendorActionBlockerVO> getBlockers() {
        return blockers;
    }

    public void setBlockers(List<VendorActionBlockerVO> blockers) {
        this.blockers = blockers == null
                ? new ArrayList<VendorActionBlockerVO>() : blockers;
    }
}
