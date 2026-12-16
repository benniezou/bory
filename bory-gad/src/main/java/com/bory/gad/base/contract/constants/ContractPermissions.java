package com.bory.gad.base.contract.constants;

/**
 * GAD-01.04 行政合同权限码（与 sql/migration/20261217_gad01_contract_config_menu.sql 的 sys_menu.perms 一一对应）。
 *
 * <p>控制器只用常量，不写字面量：权限码散落两处时，改一处就静默失效。
 */
public final class ContractPermissions {

    private ContractPermissions() {
    }

    public static final String LIST = "gad:base:contract:list";

    public static final String QUERY = "gad:base:contract:query";

    public static final String ADD = "gad:base:contract:add";

    public static final String EDIT = "gad:base:contract:edit";

    public static final String SUBMIT = "gad:base:contract:submit";

    public static final String REVIEW = "gad:base:contract:review";

    public static final String TERMINATE = "gad:base:contract:terminate";

    public static final String CLOSE = "gad:base:contract:close";

    public static final String EXPIRE = "gad:base:contract:expire";
}
