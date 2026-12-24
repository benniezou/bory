package com.bory.gad.dorm.daily.constants;

/** GAD-06 批次6E 宿舍统计快照权限码（与菜单 SQL 20261217_gad06_daily_menu.sql 一一对应，共 3 个）。 */
public final class DormStatisticsSnapshotPermissions {

    public static final String LIST = "gad:dorm:statistics-snapshot:list";
    public static final String QUERY = "gad:dorm:statistics-snapshot:query";
    public static final String GENERATE = "gad:dorm:statistics-snapshot:generate";

    private DormStatisticsSnapshotPermissions() {
    }
}
