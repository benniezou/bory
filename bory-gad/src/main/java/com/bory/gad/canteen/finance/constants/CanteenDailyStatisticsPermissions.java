package com.bory.gad.canteen.finance.constants;

/** GAD-07 批次7C 餐厅营业日统计快照权限码（与菜单 SQL 20261217_gad07_finance_menu.sql 一一对应，共 4 个）。 */
public final class CanteenDailyStatisticsPermissions {

    public static final String LIST = "gad:canteen:daily-statistics:list";
    public static final String QUERY = "gad:canteen:daily-statistics:query";
    public static final String DETAIL = "gad:canteen:daily-statistics:detail";
    public static final String GENERATE = "gad:canteen:daily-statistics:generate";

    private CanteenDailyStatisticsPermissions() {
    }
}
