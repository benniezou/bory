package com.bory.gad.vendor.constants;

/**
 * 服务商模块权限码（唯一出处）。
 *
 * <p><b>只用一套前缀</b>：`gad:base:provider:*`。这是仓库既有的 GAD 命名口径
 * （办公场所 `gad:base:place:*`、车辆 `gad:vehicle:car:*`），也是前端 .1～.7 已经在用的。
 *
 * <p>规格稿 §4 建议的 `gad:service-provider:activate` 属于另一套命名，
 * 直接采用会让同一个模块出现两种前缀，菜单表里要么重复配置要么漏配。
 * 若最终确定改用规格稿口径，只需改本类 + 菜单数据，业务代码不动。
 *
 * <p>动作位与状态的对应（重要）：
 * <ul>
 *   <li>ACTIVATE —— 启用/恢复共用，且**与前端已冻结的契约一致**：
 *       前端 `useVendorActions.ts` 里 ACTIVATE 用的是 `gad:base:provider:edit`，
 *       不是 `:activate`。这里必须跟它对齐，否则后端说「你有权限」、按钮却因缺 :edit 而隐藏；</li>
 *   <li>SUSPEND —— 复用已有的 `disable` 位，不再新造 `suspend`：一个模块里
 *       「暂停」有两个权限码，授权时必然漏一个；</li>
 *   <li>CLOSE —— 复用已有的 `close` 位，关闭是高风险动作，本来就该单独授权。</li>
 * </ul>
 */
public final class VendorPermissions {

    public static final String LIST = "gad:base:provider:list";

    public static final String QUERY = "gad:base:provider:query";

    public static final String ADD = "gad:base:provider:add";

    public static final String EDIT = "gad:base:provider:edit";

    public static final String DISABLE = "gad:base:provider:disable";

    public static final String CLOSE = "gad:base:provider:close";

    /** 启用（含从暂停恢复）。 */
    public static final String ACTIVATE = "gad:base:provider:edit";

    private VendorPermissions() {
    }

    /**
     * 动作码 → 权限码。
     *
     * @return 未知动作返回 null（调用方据此拒绝，而不是给一个放行的默认值）
     */
    public static String ofAction(String actionCode) {
        if (VendorConstants.ACTION_ACTIVATE.equals(actionCode)) {
            return ACTIVATE;
        }
        if (VendorConstants.ACTION_SUSPEND.equals(actionCode)) {
            return DISABLE;
        }
        if (VendorConstants.ACTION_CLOSE.equals(actionCode)) {
            return CLOSE;
        }
        return null;
    }
}
