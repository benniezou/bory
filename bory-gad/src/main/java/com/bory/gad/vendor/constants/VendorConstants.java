package com.bory.gad.vendor.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * GAD 行政服务商档案常量。
 *
 * <p>权限码沿用 GAD-01 冻结口径：gad:base:provider:list/query/add/edit/disable/close。
 * 状态四值 DRAFT / ACTIVE / SUSPENDED / CLOSED 与 DDL 的 CHECK 约束一致，
 * 也与 gad_office_site 的状态集合保持一致（同一模块内状态语义不能出现两套）。
 *
 * <p><b>DRAFT 目前是「待裁决」状态</b>：DDL 默认值已经按规格改为 DRAFT，
 * 但前端当前只渲染三态。在 D-5 拍板前，本常量类的 DRAFT 只用于读取历史数据，
 * 不应在业务用例里被写入。
 */
public final class VendorConstants {

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_SUSPENDED = "SUSPENDED";
    public static final String STATUS_CLOSED = "CLOSED";

    /** 可用动作码：与前端 VendorAvailableActionCode 同名。 */
    public static final String ACTION_EDIT = "EDIT";
    public static final String ACTION_ACTIVATE = "ACTIVATE";
    public static final String ACTION_SUSPEND = "SUSPEND";
    public static final String ACTION_CLOSE = "CLOSE";

    /** 操作历史 operation_type / operation_code 取值。 */
    public static final String OPERATION_CREATED = "CREATED";
    public static final String OPERATION_UPDATED = "UPDATED";
    public static final String OPERATION_ACTIVATED = "ACTIVATED";
    public static final String OPERATION_SUSPENDED = "SUSPENDED";
    public static final String OPERATION_CLOSED = "CLOSED";

    /** 附件分类字典编码，分类项由字典维护，不在代码里硬编码「物业服务」这类业务分类。 */
    public static final String DICT_ATTACHMENT_CATEGORY = "gad_provider_attachment_category";

    /** 服务商分类字典/主数据表名，用于错误提示与前端提示语，不放业务分类值。 */
    public static final String CATEGORY_SOURCE = "gad_service_provider_category";

    /** 编号前缀兜底：统一编码服务未接入时，VendorNoGenerator 的实现可用它拼技术编号。 */
    public static final String PROVIDER_NO_PREFIX = "SP";

    public static final int PROVIDER_NAME_MAX_LENGTH = 200;
    public static final int SERVICE_PHONE_MAX_LENGTH = 50;
    public static final int CONTACT_EMAIL_MAX_LENGTH = 120;
    public static final int SERVICE_SCOPE_MAX_LENGTH = 2000;
    public static final int DESCRIPTION_MAX_LENGTH = 2000;
    public static final int STATUS_REASON_MAX_LENGTH = 1000;

    public static final Set<String> ALL_STATUSES = Collections.unmodifiableSet(
            new LinkedHashSet<String>(Arrays.asList(
                    STATUS_DRAFT, STATUS_ACTIVE, STATUS_SUSPENDED, STATUS_CLOSED)));

    private VendorConstants() {
    }

    /** 已关闭是终态：不允许再改回任何其他状态。 */
    public static boolean isTerminal(String status) {
        return STATUS_CLOSED.equals(status);
    }

    /**
     * 是否允许修改档案内容。
     *
     * <p>CLOSED 不允许修改；DRAFT 是否允许取决于 D-5 的裁决，
     * 当前按办公场所同口径（DRAFT 可改）处理。
     */
    public static boolean canUpdate(String status) {
        return STATUS_DRAFT.equals(status)
                || STATUS_ACTIVE.equals(status)
                || STATUS_SUSPENDED.equals(status);
    }

    public static boolean canActivate(String status) {
        return STATUS_DRAFT.equals(status) || STATUS_SUSPENDED.equals(status);
    }

    public static boolean canSuspend(String status) {
        return STATUS_ACTIVE.equals(status);
    }

    /**
     * 是否允许关闭。
     *
     * <p>DRAFT 也允许关闭：GAD-BE-04.4.8.6 的状态矩阵里 DRAFT --CLOSE--> CLOSED 是合法边，
     * 否则「建错了的档案」只能启用之后再关闭，等于强制留下一条假启用记录。
     * 关闭的业务前置条件（合同、未完成业务）由检查器判断，不在本方法内。
     */
    public static boolean canClose(String status) {
        return STATUS_DRAFT.equals(status)
                || STATUS_ACTIVE.equals(status)
                || STATUS_SUSPENDED.equals(status);
    }

    /**
     * 是否允许承接新业务。
     *
     * <p>ACTIVE 也要继续校验合同与服务范围，这里只回答「状态层面是否可否决」。
     */
    public static boolean allowsNewBusiness(String status) {
        return STATUS_ACTIVE.equals(status);
    }

    public static String statusDescription(String status) {
        if (STATUS_DRAFT.equals(status)) {
            return "草稿";
        }
        if (STATUS_ACTIVE.equals(status)) {
            return "正常";
        }
        if (STATUS_SUSPENDED.equals(status)) {
            return "暂停";
        }
        if (STATUS_CLOSED.equals(status)) {
            return "已关闭";
        }
        return status;
    }

    /**
     * 动作码 → 中文名（详情页按钮文案与历史记录共用）。
     *
     * <p>前端不应自己维护一份映射：动作码是后端定义的，前端硬编码后
     * 一旦新增动作就会显示成英文码。
     */
    public static String actionDescription(String actionCode) {
        if (ACTION_ACTIVATE.equals(actionCode)) {
            return "启用";
        }
        if (ACTION_SUSPEND.equals(actionCode)) {
            return "暂停";
        }
        if (ACTION_CLOSE.equals(actionCode)) {
            return "关闭";
        }
        if (ACTION_EDIT.equals(actionCode)) {
            return "编辑";
        }
        if (OPERATION_CREATED.equals(actionCode)) {
            return "新建";
        }
        if (OPERATION_UPDATED.equals(actionCode)) {
            return "修改";
        }
        if (OPERATION_ACTIVATED.equals(actionCode)) {
            return "启用";
        }
        if (OPERATION_SUSPENDED.equals(actionCode)) {
            return "暂停";
        }
        if (OPERATION_CLOSED.equals(actionCode)) {
            return "关闭";
        }
        return actionCode;
    }
}
