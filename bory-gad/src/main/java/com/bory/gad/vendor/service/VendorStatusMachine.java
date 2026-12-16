package com.bory.gad.vendor.service;

import com.bory.common.exception.ServiceException;
import com.bory.gad.vendor.constants.VendorConstants;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 服务商状态机：只回答「这个状态下能不能执行这个动作、变成什么状态」。
 *
 * <p><b>不碰业务条件</b>。合同是否有效、有无未完成业务、是否允许关闭，
 * 一律由 {@link com.bory.gad.vendor.gateway.VendorActionChecker} 判断。
 * 把两者混在一起，会导致「状态规则」和「业务规则」互相绑死，改一条要动另一条。
 *
 * <p><b>与规格稿的差异：没有 RESUME</b>。规格稿把「恢复」单列成 RESUME，
 * 但常量类与前端契约里 ACTIVATE 本来就覆盖 DRAFT→ACTIVE 和 SUSPENDED→ACTIVE 两种起点
 * （见 {@link VendorConstants#canActivate(String)}）。
 * 多造一个 RESUME 会让前端多一个它不认识的码，还会让权限码、历史操作码各多一套。
 * 状态历史里的 from_status 已经能区分「首次启用」和「恢复」。
 *
 * <p>矩阵：
 * <pre>
 *   DRAFT     --ACTIVATE--> ACTIVE      DRAFT     --CLOSE--> CLOSED
 *   ACTIVE    --SUSPEND---> SUSPENDED   ACTIVE    --CLOSE--> CLOSED
 *   SUSPENDED --ACTIVATE--> ACTIVE      SUSPENDED --CLOSE--> CLOSED
 *   CLOSED    （终态，任何动作都拒绝）
 * </pre>
 */
public final class VendorStatusMachine {

    private static final Set<String> DRAFT_ACTIONS = unmodifiable("ACTIVATE", "CLOSE");

    private static final Set<String> ACTIVE_ACTIONS = unmodifiable("SUSPEND", "CLOSE");

    private static final Set<String> SUSPENDED_ACTIONS = unmodifiable("ACTIVATE", "CLOSE");

    private VendorStatusMachine() {
    }

    private static Set<String> unmodifiable(String... actions) {
        Set<String> set = new LinkedHashSet<String>();
        Collections.addAll(set, actions);
        return Collections.unmodifiableSet(set);
    }

    /**
     * @return 目标状态；当前状态不允许该动作时抛业务异常（不是 500）
     */
    public static String targetStatus(String currentStatus, String actionCode) {
        if (VendorConstants.isTerminal(currentStatus)) {
            throw new ServiceException("服务商已关闭，不允许再执行任何状态动作");
        }
        if (VendorConstants.STATUS_DRAFT.equals(currentStatus)) {
            if (VendorConstants.ACTION_ACTIVATE.equals(actionCode)) {
                return VendorConstants.STATUS_ACTIVE;
            }
            if (VendorConstants.ACTION_CLOSE.equals(actionCode)) {
                return VendorConstants.STATUS_CLOSED;
            }
        } else if (VendorConstants.STATUS_ACTIVE.equals(currentStatus)) {
            if (VendorConstants.ACTION_SUSPEND.equals(actionCode)) {
                return VendorConstants.STATUS_SUSPENDED;
            }
            if (VendorConstants.ACTION_CLOSE.equals(actionCode)) {
                return VendorConstants.STATUS_CLOSED;
            }
        } else if (VendorConstants.STATUS_SUSPENDED.equals(currentStatus)) {
            if (VendorConstants.ACTION_ACTIVATE.equals(actionCode)) {
                return VendorConstants.STATUS_ACTIVE;
            }
            if (VendorConstants.ACTION_CLOSE.equals(actionCode)) {
                return VendorConstants.STATUS_CLOSED;
            }
        }
        throw new ServiceException("当前状态（"
                + VendorConstants.statusDescription(currentStatus)
                + "）不允许执行动作：" + actionCode + "，请刷新后重试");
    }

    /**
     * 当前状态下可执行的动作，供详情页渲染按钮。
     *
     * <p>这里只按状态给，不代表检查器一定会放行——前端拿到之后仍要调 preview。
     */
    public static Set<String> availableActions(String currentStatus) {
        if (VendorConstants.STATUS_DRAFT.equals(currentStatus)) {
            return DRAFT_ACTIONS;
        }
        if (VendorConstants.STATUS_ACTIVE.equals(currentStatus)) {
            return ACTIVE_ACTIONS;
        }
        if (VendorConstants.STATUS_SUSPENDED.equals(currentStatus)) {
            return SUSPENDED_ACTIONS;
        }
        return Collections.emptySet();
    }

    /** 动作码是否已知（不含 EDIT：编辑不是状态动作）。 */
    public static boolean isStatusAction(String actionCode) {
        return VendorConstants.ACTION_ACTIVATE.equals(actionCode)
                || VendorConstants.ACTION_SUSPEND.equals(actionCode)
                || VendorConstants.ACTION_CLOSE.equals(actionCode);
    }
}
