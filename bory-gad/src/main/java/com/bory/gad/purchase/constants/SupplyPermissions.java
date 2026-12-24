package com.bory.gad.purchase.constants;

/**
 * GAD-02 零星采购权限码（与 sql/migration/20261216_gad02_procurement_flow.sql 的 sys_menu.perms 一一对应）。
 *
 * <p>控制器只用常量，不写字面量：权限码散落两处时，改一处就静默失效。
 */
public final class SupplyPermissions {

    private SupplyPermissions() {
    }

    public static final String DASHBOARD_VIEW = "gad:supply:dashboard:view";

    public static final String DASHBOARD_QUERY = "gad:supply:dashboard:query";

    public static final String ITEM_LIST = "gad:supply:item:list";

    public static final String ITEM_QUERY = "gad:supply:item:query";

    public static final String ITEM_ADD = "gad:supply:item:add";

    public static final String ITEM_EDIT = "gad:supply:item:edit";

    public static final String ITEM_SUBMIT = "gad:supply:item:submit";

    public static final String ITEM_CONFIRM = "gad:supply:item:confirm";

    public static final String ITEM_SUSPEND = "gad:supply:item:suspend";

    public static final String ITEM_CLOSE = "gad:supply:item:close";

    public static final String ITEM_REMOVE = "gad:supply:item:remove";

    public static final String CATEGORY_LIST = "gad:supply:category:list";

    public static final String CATEGORY_QUERY = "gad:supply:category:query";

    public static final String CATEGORY_ADD = "gad:supply:category:add";

    public static final String CATEGORY_EDIT = "gad:supply:category:edit";

    public static final String CATEGORY_ENABLE = "gad:supply:category:enable";

    public static final String CATEGORY_REMOVE = "gad:supply:category:remove";

    public static final String SUPPLIER_LIST = "gad:supply:supplier:list";

    public static final String SUPPLIER_QUERY = "gad:supply:supplier:query";

    public static final String SUPPLIER_ADD = "gad:supply:supplier:add";

    public static final String SUPPLIER_EDIT = "gad:supply:supplier:edit";

    public static final String SUPPLIER_TERMINATE = "gad:supply:supplier:terminate";

    public static final String SUPPLIER_QUOTATION = "gad:supply:supplier:quotation";

    public static final String REQUISITION_LIST = "gad:supply:requisition:list";

    public static final String REQUISITION_QUERY = "gad:supply:requisition:query";

    public static final String REQUISITION_ADD = "gad:supply:requisition:add";

    public static final String REQUISITION_EDIT = "gad:supply:requisition:edit";

    public static final String REQUISITION_SUBMIT = "gad:supply:requisition:submit";

    public static final String REQUISITION_WITHDRAW = "gad:supply:requisition:withdraw";

    public static final String REQUISITION_REVIEW = "gad:supply:requisition:review";

    public static final String REQUISITION_CHANGE = "gad:supply:requisition:change";

    public static final String REQUISITION_CLOSE = "gad:supply:requisition:close";

    public static final String REQUISITION_CANCEL = "gad:supply:requisition:cancel";

    public static final String TASK_LIST = "gad:supply:task:list";

    public static final String TASK_QUERY = "gad:supply:task:query";

    public static final String TASK_ASSIGN = "gad:supply:task:assign";

    public static final String TASK_EDIT = "gad:supply:task:edit";

    public static final String TASK_CHANGE = "gad:supply:task:change";

    public static final String TASK_COMPLETE = "gad:supply:task:complete";

    public static final String TASK_CONFIRM = "gad:supply:task:confirm";

    public static final String TASK_CLOSE = "gad:supply:task:close";

    public static final String EXECUTION_LIST = "gad:supply:execution:list";

    public static final String EXECUTION_QUERY = "gad:supply:execution:query";

    public static final String EXECUTION_ADD = "gad:supply:execution:add";

    public static final String EXECUTION_EDIT = "gad:supply:execution:edit";

    public static final String EXECUTION_CONFIRM = "gad:supply:execution:confirm";

    public static final String EXECUTION_CANCEL = "gad:supply:execution:cancel";

    public static final String EXECUTION_REVERSE = "gad:supply:execution:reverse";

    public static final String LIMIT_LIST = "gad:supply:limit:list";

    public static final String LIMIT_QUERY = "gad:supply:limit:query";

    public static final String LIMIT_ADD = "gad:supply:limit:add";

    public static final String LIMIT_EDIT = "gad:supply:limit:edit";

    public static final String LIMIT_ENABLE = "gad:supply:limit:enable";

    public static final String ARRIVAL_LIST = "gad:supply:arrival:list";

    public static final String ARRIVAL_QUERY = "gad:supply:arrival:query";

    public static final String ARRIVAL_ADD = "gad:supply:arrival:add";

    public static final String ARRIVAL_EDIT = "gad:supply:arrival:edit";

    public static final String ARRIVAL_CANCEL = "gad:supply:arrival:cancel";

    public static final String ACCEPTANCE_LIST = "gad:supply:acceptance:list";

    public static final String ACCEPTANCE_QUERY = "gad:supply:acceptance:query";

    public static final String ACCEPTANCE_ADD = "gad:supply:acceptance:add";

    public static final String ACCEPTANCE_SUBMIT = "gad:supply:acceptance:submit";

    public static final String ACCEPTANCE_REVIEW = "gad:supply:acceptance:review";

    public static final String ACCEPTANCE_INBOUND = "gad:supply:acceptance:inbound";

    public static final String STOCK_LIST = "gad:supply:stock:list";

    public static final String STOCK_QUERY = "gad:supply:stock:query";

    public static final String STOCK_INBOUND = "gad:supply:stock:inbound";

    public static final String STOCK_CONFIRM = "gad:supply:stock:confirm";

    public static final String STOCK_ISSUE = "gad:supply:stock:issue";

    public static final String STOCK_ADJUST = "gad:supply:stock:adjust";

    public static final String RETURN_LIST = "gad:supply:return:list";

    public static final String RETURN_QUERY = "gad:supply:return:query";

    public static final String RETURN_ADD = "gad:supply:return:add";

    public static final String RETURN_CONFIRM = "gad:supply:return:confirm";

    public static final String LEDGER_LIST = "gad:supply:ledger:list";

    public static final String LEDGER_QUERY = "gad:supply:ledger:query";

    public static final String LEDGER_INVOICE = "gad:supply:ledger:invoice";

    public static final String LEDGER_SYNC = "gad:supply:ledger:sync";

    public static final String LEDGER_RECONCILE = "gad:supply:ledger:reconcile";

    public static final String LEDGER_DIFF_CLOSE = "gad:supply:ledger:diff:close";

    public static final String CLOSE_LIST = "gad:supply:close:list";

    public static final String CLOSE_SUBMIT = "gad:supply:close:submit";

    public static final String CLOSE_REVIEW = "gad:supply:close:review";

    public static final String CLOSE_REOPEN = "gad:supply:close:reopen";

    public static final String REPORT_LIST = "gad:supply:report:list";

    public static final String REPORT_QUERY = "gad:supply:report:query";

    public static final String REPORT_EXPORT = "gad:supply:report:export";

    public static final String EXCEPTION_LIST = "gad:supply:exception:list";

    public static final String EXCEPTION_QUERY = "gad:supply:exception:query";

    public static final String EXCEPTION_ADD = "gad:supply:exception:add";

    public static final String EXCEPTION_ASSIGN = "gad:supply:exception:assign";

    public static final String EXCEPTION_RESOLVE = "gad:supply:exception:resolve";

    public static final String EXCEPTION_REVIEW = "gad:supply:exception:review";

    public static final String EXCEPTION_CLOSE = "gad:supply:exception:close";

    public static final String EXCEPTION_REOPEN = "gad:supply:exception:reopen";

    // ------------------------------------------------------------ 02.2.4 库存调拨

    public static final String TRANSFER_LIST = "gad:supply:stock:transfer:list";

    public static final String TRANSFER_VIEW = "gad:supply:stock:transfer:query";

    public static final String TRANSFER_ADD = "gad:supply:stock:transfer:add";

    public static final String TRANSFER_REVIEW = "gad:supply:stock:transfer:review";

    public static final String TRANSFER_SHIP = "gad:supply:stock:transfer:ship";

    public static final String TRANSFER_RECEIVE = "gad:supply:stock:transfer:receive";

    public static final String TRANSFER_CANCEL = "gad:supply:stock:transfer:cancel";

    // ------------------------------------------------------------ 02.2.5 库存盘点

    public static final String COUNT_LIST = "gad:supply:stock:count:list";

    public static final String COUNT_VIEW = "gad:supply:stock:count:query";

    public static final String COUNT_ADD = "gad:supply:stock:count:add";

    public static final String COUNT_ENTRY = "gad:supply:stock:count:entry";

    public static final String COUNT_RECHECK = "gad:supply:stock:count:recheck";

    public static final String COUNT_SUBMIT = "gad:supply:stock:count:submit";

    public static final String COUNT_REVIEW = "gad:supply:stock:count:review";

    public static final String COUNT_VIEW_BOOK = "gad:supply:stock:count:view_book";

    public static final String COUNT_CONFIRM = "gad:supply:stock:count:confirm";

    public static final String COUNT_CANCEL = "gad:supply:stock:count:cancel";

    // ------------------------------------------------------------ 02.2.6 冻结/报废

    public static final String FREEZE_LIST = "gad:supply:stock:freeze:list";

    public static final String FREEZE_VIEW = "gad:supply:stock:freeze:query";

    public static final String FREEZE_ADD = "gad:supply:stock:freeze:add";

    public static final String FREEZE_RELEASE = "gad:supply:stock:freeze:release";

    public static final String FREEZE_CANCEL = "gad:supply:stock:freeze:cancel";

    public static final String SCRAP_LIST = "gad:supply:stock:scrap:list";

    public static final String SCRAP_VIEW = "gad:supply:stock:scrap:query";

    public static final String SCRAP_ADD = "gad:supply:stock:scrap:add";

    public static final String SCRAP_REVIEW = "gad:supply:stock:scrap:review";

    public static final String SCRAP_DISPOSE = "gad:supply:stock:scrap:dispose";

    public static final String SCRAP_CANCEL = "gad:supply:stock:scrap:cancel";

    // ------------------------------------------------------------ 02.2.7 安全库存与补货预警

    public static final String WARNING_LIST = "gad:supply:stock:alert:list";

    public static final String WARNING_VIEW = "gad:supply:stock:alert:query";

    public static final String WARNING_EVALUATE = "gad:supply:stock:alert:evaluate";

    public static final String WARNING_ACKNOWLEDGE = "gad:supply:stock:alert:acknowledge";

    public static final String WARNING_HANDLE = "gad:supply:stock:alert:handle";

    public static final String WARNING_CLOSE = "gad:supply:stock:alert:close";

    public static final String WARNING_IGNORE = "gad:supply:stock:alert:ignore";

    public static final String WARNING_REOPEN = "gad:supply:stock:alert:reopen";

    // ------------------------------------------------------------ 库存月结 / 业务冲销 / 采购订单关联

    public static final String PERIOD_LIST = "gad:supply:stock:period:list";

    public static final String PERIOD_VIEW = "gad:supply:stock:period:query";

    public static final String PERIOD_GENERATE = "gad:supply:stock:period:generate";

    public static final String PERIOD_CHECK = "gad:supply:stock:period:check";

    public static final String PERIOD_CLOSE = "gad:supply:stock:period:close";

    public static final String PERIOD_REOPEN = "gad:supply:stock:period:reopen";

    public static final String REVERSAL_LIST = "gad:supply:stock:reversal:list";

    public static final String REVERSAL_VIEW = "gad:supply:stock:reversal:query";

    public static final String REVERSAL_ADD = "gad:supply:stock:reversal:add";

    public static final String REVERSAL_REVIEW = "gad:supply:stock:reversal:review";

    public static final String REVERSAL_POST = "gad:supply:stock:reversal:post";

    public static final String REVERSAL_CANCEL = "gad:supply:stock:reversal:cancel";

    public static final String ORDER_LINK_LIST = "gad:supply:order-link:list";

    public static final String ORDER_LINK_VIEW = "gad:supply:order-link:query";

    public static final String ORDER_LINK_ADD = "gad:supply:order-link:add";

    public static final String ORDER_LINK_REMOVE = "gad:supply:order-link:remove";
}
