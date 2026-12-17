package com.bory.gad.dorm.daily.constants;

/** GAD-06 批次6E 宿舍业务异常记录权限码（与菜单 SQL 20261217_gad06_daily_menu.sql 一一对应，共 7 个）。 */
public final class DormExceptionPermissions {

    public static final String LIST = "gad:dorm:exception:list";
    public static final String QUERY = "gad:dorm:exception:query";
    public static final String ADD = "gad:dorm:exception:add";
    public static final String EDIT = "gad:dorm:exception:edit";
    public static final String ASSIGN = "gad:dorm:exception:assign";
    public static final String RESOLVE = "gad:dorm:exception:resolve";
    public static final String VERIFY = "gad:dorm:exception:verify";

    private DormExceptionPermissions() {
    }
}
