package com.bory.gad.dorm.daily.constants;

/** GAD-06 批次6E 宿舍公共区域使用记录权限码（与菜单 SQL 20261217_gad06_daily_menu.sql 一一对应，共 9 个）。 */
public final class DormCommonAreaUsagePermissions {

    public static final String LIST = "gad:dorm:common-area-usage:list";
    public static final String QUERY = "gad:dorm:common-area-usage:query";
    public static final String ADD = "gad:dorm:common-area-usage:add";
    public static final String EDIT = "gad:dorm:common-area-usage:edit";
    public static final String CONFIRM = "gad:dorm:common-area-usage:confirm";
    public static final String REJECT = "gad:dorm:common-area-usage:reject";
    public static final String CANCEL = "gad:dorm:common-area-usage:cancel";
    public static final String START = "gad:dorm:common-area-usage:start";
    public static final String COMPLETE = "gad:dorm:common-area-usage:complete";

    private DormCommonAreaUsagePermissions() {
    }
}
