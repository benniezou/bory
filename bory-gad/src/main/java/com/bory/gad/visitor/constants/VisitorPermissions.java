package com.bory.gad.visitor.constants;

/**
 * GAD-05 访客管理权限码（与 sql/migration/20261217_gad05_visitor_seed.sql 中 sys_menu.perms 一一对应）。
 */
public final class VisitorPermissions {

    private VisitorPermissions() {
    }

    // ------------------------------------------------------------ 统一来访管理
    public static final String VISIT_LIST = "gad:visitor:visit:list";
    public static final String VISIT_QUERY = "gad:visitor:visit:query";
    public static final String VISIT_ADD = "gad:visitor:visit:add";
    public static final String VISIT_EDIT = "gad:visitor:visit:edit";
    public static final String VISIT_SUBMIT = "gad:visitor:visit:submit";
    public static final String VISIT_CANCEL = "gad:visitor:visit:cancel";
    public static final String VISIT_CHANGE = "gad:visitor:visit:change";
    public static final String VISIT_CONFIRM = "gad:visitor:visit:confirm";
    public static final String VISIT_CHECKIN = "gad:visitor:visit:checkin";
    public static final String VISIT_CHECKOUT = "gad:visitor:visit:checkout";
    public static final String VISIT_PASS = "gad:visitor:visit:pass";
    public static final String VISIT_BELONGING = "gad:visitor:visit:belonging";
    public static final String VISIT_VEHICLE = "gad:visitor:visit:vehicle";
    public static final String VISIT_VISITOR_ADD = "gad:visitor:visit:visitor:add";

    // ------------------------------------------------------------ 05.1 访客档案
    public static final String PROFILE_LIST = "gad:visitor:profile:list";
    public static final String PROFILE_QUERY = "gad:visitor:profile:query";
    public static final String PROFILE_EDIT = "gad:visitor:profile:edit";
    public static final String PROFILE_MERGE = "gad:visitor:profile:merge";
    public static final String PROFILE_REMOVE = "gad:visitor:profile:remove";
    public static final String IDENTITY_VIEW = "gad:visitor:identity:view";
    public static final String IDENTITY_REVEAL = "gad:visitor:identity:reveal";
    public static final String QUALIFICATION_MANAGE = "gad:visitor:qualification:manage";
    public static final String CONTACT_MANAGE = "gad:visitor:contact:manage";
    public static final String CATEGORY_MANAGE = "gad:visitor:category:manage";
    public static final String DATA_ACCESS_LIST = "gad:visitor:dataaccess:list";
    public static final String IMPORT_MANAGE = "gad:visitor:import:manage";
    public static final String EXPORT_MANAGE = "gad:visitor:export:manage";

    // ------------------------------------------------------------ 05.2 来访预约
    public static final String APPOINTMENT_LIST = "gad:visitor:appointment:list";
    public static final String APPOINTMENT_QUERY = "gad:visitor:appointment:query";
    public static final String APPOINTMENT_ADD = "gad:visitor:appointment:add";
    public static final String APPOINTMENT_EDIT = "gad:visitor:appointment:edit";
    public static final String APPOINTMENT_SUBMIT = "gad:visitor:appointment:submit";
    public static final String APPOINTMENT_CANCEL = "gad:visitor:appointment:cancel";
    public static final String APPOINTMENT_CHANGE = "gad:visitor:appointment:change";

    // ------------------------------------------------------------ 05.3 来访申请
    public static final String APPLICATION_LIST = "gad:visitor:application:list";
    public static final String APPLICATION_QUERY = "gad:visitor:application:query";
    public static final String APPLICATION_ADD = "gad:visitor:application:add";
    public static final String APPLICATION_EDIT = "gad:visitor:application:edit";
    public static final String APPLICATION_SUBMIT = "gad:visitor:application:submit";
    public static final String APPLICATION_CANCEL = "gad:visitor:application:cancel";
    public static final String APPLICATION_CONFIRM = "gad:visitor:application:confirm";

    // ------------------------------------------------------------ 05.4 来访审核
    public static final String REVIEW_LIST = "gad:visitor:review:list";
    public static final String REVIEW_QUERY = "gad:visitor:review:query";
    public static final String REVIEW_CONFIRM = "gad:visitor:review:confirm";
    public static final String REVIEW_REJECT = "gad:visitor:review:reject";
    public static final String REVIEW_RETURN = "gad:visitor:review:return";

    // ------------------------------------------------------------ 05.5 身份核验
    public static final String VERIFICATION_LIST = "gad:visitor:verification:list";
    public static final String VERIFICATION_QUERY = "gad:visitor:verification:query";
    public static final String VERIFICATION_MATCH = "gad:visitor:verification:match";
    public static final String VERIFICATION_VERIFY = "gad:visitor:verification:verify";

    // ------------------------------------------------------------ 05.6 入访登记
    public static final String CHECKIN_LIST = "gad:visitor:checkin:list";
    public static final String CHECKIN_QUERY = "gad:visitor:checkin:query";
    public static final String CHECKIN_ADD = "gad:visitor:checkin:add";
    public static final String CHECKIN_EDIT = "gad:visitor:checkin:edit";
    public static final String CHECKIN_ENTER = "gad:visitor:checkin:enter";
    public static final String CHECKIN_REJECT = "gad:visitor:checkin:reject";
    public static final String CHECKIN_ABNORMAL = "gad:visitor:checkin:abnormal";

    // ------------------------------------------------------------ 05.7 通行
    public static final String PASS_LIST = "gad:visitor:pass:list";
    public static final String PASS_QUERY = "gad:visitor:pass:query";
    public static final String PASS_ISSUE = "gad:visitor:pass:issue";
    public static final String PASS_RETURN = "gad:visitor:pass:return";
    public static final String PASS_REVOKE = "gad:visitor:pass:revoke";
    public static final String PASS_EXTEND = "gad:visitor:pass:extend";
    public static final String PASS_LOST = "gad:visitor:pass:lost";
    public static final String ACCESS_QUERY = "gad:visitor:access:query";
    public static final String ACCESS_REPORT = "gad:visitor:access:report";

    // ------------------------------------------------------------ 05.8 接待安排
    public static final String RECEPTION_LIST = "gad:visitor:reception:list";
    public static final String RECEPTION_QUERY = "gad:visitor:reception:query";
    public static final String RECEPTION_ADD = "gad:visitor:reception:add";
    public static final String RECEPTION_EDIT = "gad:visitor:reception:edit";
    public static final String RECEPTION_START = "gad:visitor:reception:start";
    public static final String RECEPTION_COMPLETE = "gad:visitor:reception:complete";
    public static final String RECEPTION_CANCEL = "gad:visitor:reception:cancel";

    // ------------------------------------------------------------ 05.9 物品与车辆
    public static final String BELONGING_LIST = "gad:visitor:belonging:list";
    public static final String BELONGING_QUERY = "gad:visitor:belonging:query";
    public static final String BELONGING_ADD = "gad:visitor:belonging:add";
    public static final String BELONGING_APPROVE = "gad:visitor:belonging:approve";
    public static final String BELONGING_CHECK = "gad:visitor:belonging:check";
    public static final String VEHICLE_QUERY = "gad:visitor:vehicle:query";
    public static final String VEHICLE_ADD = "gad:visitor:vehicle:add";
    public static final String VEHICLE_ENTRY = "gad:visitor:vehicle:entry";
    public static final String VEHICLE_EXIT = "gad:visitor:vehicle:exit";
    public static final String VEHICLE_PARKING = "gad:visitor:vehicle:parking";

    // ------------------------------------------------------------ 05.10 离访管理
    public static final String CHECKOUT_LIST = "gad:visitor:checkout:list";
    public static final String CHECKOUT_QUERY = "gad:visitor:checkout:query";
    public static final String CHECKOUT_ADD = "gad:visitor:checkout:add";
    public static final String CHECKOUT_VERIFY = "gad:visitor:checkout:verify";
    public static final String EXTENSION_QUERY = "gad:visitor:extension:query";
    public static final String EXTENSION_ADD = "gad:visitor:extension:add";
    public static final String EXTENSION_APPROVE = "gad:visitor:extension:approve";

    // ------------------------------------------------------------ 05.11 异常及限制名单
    public static final String EXCEPTION_LIST = "gad:visitor:exception:list";
    public static final String EXCEPTION_QUERY = "gad:visitor:exception:query";
    public static final String EXCEPTION_ADD = "gad:visitor:exception:add";
    public static final String EXCEPTION_PROCESS = "gad:visitor:exception:process";
    public static final String EXCEPTION_RESOLVE = "gad:visitor:exception:resolve";
    public static final String EXCEPTION_VERIFY = "gad:visitor:exception:verify";
    public static final String RESTRICTION_QUERY = "gad:visitor:restriction:query";
    public static final String RESTRICTION_ADD = "gad:visitor:restriction:add";
    public static final String RESTRICTION_CONFIRM = "gad:visitor:restriction:confirm";
    public static final String RESTRICTION_REJECT = "gad:visitor:restriction:reject";
    public static final String RESTRICTION_REVOKE = "gad:visitor:restriction:revoke";
    public static final String RESTRICTION_EXTEND = "gad:visitor:restriction:extend";

    // ------------------------------------------------------------ 05.12 统计
    public static final String STATS_VIEW = "gad:visitor:stats:view";
}
