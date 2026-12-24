package com.bory.gad.base.audit.constants;

/**
 * GAD-01 公共操作审计常量（gad_operation_audit，批次 01 公共基础表）。
 *
 * <p>action_code 由各业务域按动作语义传值，此处给出通用动作编码常量，供跨域复用。
 */
public final class AuditConstants {

    private AuditConstants() {
    }

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_DELETE = "DELETE";

    public static final String ACTION_ENABLE = "ENABLE";

    public static final String ACTION_DISABLE = "DISABLE";

    public static final String ACTION_SUBMIT = "SUBMIT";

    public static final String ACTION_APPROVE = "APPROVE";

    public static final String ACTION_REJECT = "REJECT";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String ACTION_BIND = "BIND";

    public static final String ACTION_UNBIND = "UNBIND";
}
