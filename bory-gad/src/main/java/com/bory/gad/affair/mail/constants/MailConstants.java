package com.bory.gad.affair.mail.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 邮件快递收发登记常量（GAD-09 批次2B：gad_mail_register / gad_mail_handover）。 */
public final class MailConstants {

    public static final String TYPE_INCOMING = "INCOMING";

    public static final String TYPE_OUTGOING = "OUTGOING";

    public static final String TYPE_INTERNAL = "INTERNAL";

    public static final List<String> MAIL_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_INCOMING, TYPE_OUTGOING, TYPE_INTERNAL));

    public static final String CATEGORY_LETTER = "LETTER";

    public static final String CATEGORY_PARCEL = "PARCEL";

    public static final String CATEGORY_DOCUMENT = "DOCUMENT";

    public static final String CATEGORY_OTHER = "OTHER";

    public static final List<String> MAIL_CATEGORIES = Collections.unmodifiableList(Arrays.asList(
            CATEGORY_LETTER, CATEGORY_PARCEL, CATEGORY_DOCUMENT, CATEGORY_OTHER));

    public static final String STATUS_REGISTERED = "REGISTERED";

    public static final String STATUS_RECEIVED = "RECEIVED";

    public static final String STATUS_NOTIFIED = "NOTIFIED";

    public static final String STATUS_PICKED_UP = "PICKED_UP";

    public static final String STATUS_DELIVERED = "DELIVERED";

    public static final String STATUS_RETURNED = "RETURNED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final List<String> MAIL_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_REGISTERED, STATUS_RECEIVED, STATUS_NOTIFIED, STATUS_PICKED_UP,
            STATUS_DELIVERED, STATUS_RETURNED, STATUS_CANCELLED));

    /** 退回前允许的状态 */
    public static final List<String> RETURNABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_REGISTERED, STATUS_RECEIVED, STATUS_NOTIFIED, STATUS_PICKED_UP));

    /** 取消前允许的状态 */
    public static final List<String> CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_REGISTERED, STATUS_RECEIVED, STATUS_NOTIFIED));

    public static final String HANDOVER_RECEIVE = "RECEIVE";

    public static final String HANDOVER_TRANSFER = "TRANSFER";

    public static final String HANDOVER_DELIVER = "DELIVER";

    public static final String HANDOVER_RETURN = "RETURN";

    public static final List<String> HANDOVER_TYPES = Collections.unmodifiableList(Arrays.asList(
            HANDOVER_RECEIVE, HANDOVER_TRANSFER, HANDOVER_DELIVER, HANDOVER_RETURN));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_RECEIVE = "RECEIVE";

    public static final String ACTION_NOTIFY = "NOTIFY";

    public static final String ACTION_PICKUP = "PICKUP";

    public static final String ACTION_DELIVER = "DELIVER";

    public static final String ACTION_RETURN = "RETURN";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String ACTION_HANDOVER = "HANDOVER";

    public static final String BIZ_MAIL = "GAD_MAIL_REGISTER";

    public static final String NUMBER_MAIL = "GAD_MAIL_REGISTER";

    private MailConstants() {
    }
}
