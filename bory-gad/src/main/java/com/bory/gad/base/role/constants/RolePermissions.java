package com.bory.gad.base.role.constants;

/**
 * GAD-01 角色权限权限点（与 sql/migration/20261217_gad01_role_common_menu.sql 的 sys_menu.perms 一一对应）。
 *
 * <p>控制器只用常量，不写字面量：权限码散落两处时，改一处就静默失效。
 */
public final class RolePermissions {

    private RolePermissions() {
    }

    public static final String LIST = "gad:base:role:list";

    public static final String QUERY = "gad:base:role:query";

    public static final String ADD = "gad:base:role:add";

    public static final String EDIT = "gad:base:role:edit";

    public static final String ENABLE = "gad:base:role:enable";

    public static final String DISABLE = "gad:base:role:disable";

    public static final String PERMISSION = "gad:base:role:permission";

    public static final String SCOPE = "gad:base:role:scope";
}
