package com.bory.wecom.api;

/**
 * 企业微信服务端 API 路径常量总表（{@code /cgi-bin/...}）。
 *
 * <p>按官方功能分类拆成嵌套类，字段名沿用企业微信官方 SDK 的 SCREAMING_SNAKE 命名，
 * 便于与官方文档逐条对照。这里只固化 <b>纯路径</b>：官方常量里携带的查询串（如
 * {@code ?userid=}）已剥离，并在行尾以 {@code // query: ...} 标注，
 * 由后续 Controller / {@code WecomApiService} 通过 {@code OutboundRequest.query} 传入。
 *
 * <p>用途：后续新增 Controller 时直接引用常量，避免散落的字符串字面量；
 * {@link WecomApiCatalog} 会反射收集本类全部常量，提供按分类/按路径检索与完整性校验。
 *
 * <p>已按官方路径修正 SDK 常量中的笔误：{@code MEETINGROOM_BOOK_BY_MEETING}
 * 原值为 {@code /cgi-bin/oa/meetingroom//book_by_meeting}（双斜杠）。
 *
 * <p>维护约定：新增接口只追加常量，不删除、不改已有值；
 * 完整清单（含中文说明与查询参数提示）见 {@code bory-dataproc/docs/wecom-api-paths.md}。
 *
 * @author bory
 */
public final class WecomApiPaths
{
    /** 服务端 API 统一前缀。 */
    public static final String CGI_BIN = "/cgi-bin";

    /** 应用与工作台（8 个）。 */
    public static final class Agent
    {
        private Agent()
        {
        }

        public static final String AGENT_GET = "/cgi-bin/agent/get"; // query: agentid=%d
        public static final String AGENT_SET = "/cgi-bin/agent/set";
        public static final String AGENT_LIST = "/cgi-bin/agent/list";
        public static final String AGENT_GET_ADMIN_LIST = "/cgi-bin/agent/get_admin_list";
        public static final String WORKBENCH_TEMPLATE_SET = "/cgi-bin/agent/set_workbench_template";
        public static final String WORKBENCH_TEMPLATE_GET = "/cgi-bin/agent/get_workbench_template";
        public static final String WORKBENCH_DATA_SET = "/cgi-bin/agent/set_workbench_data";
        public static final String WORKBENCH_BATCH_DATA_SET = "/cgi-bin/agent/batch_set_workbench_data";
    }

    /** 群聊会话（4 个）。 */
    public static final class Chat
    {
        private Chat()
        {
        }

        public static final String APPCHAT_CREATE = "/cgi-bin/appchat/create";
        public static final String APPCHAT_UPDATE = "/cgi-bin/appchat/update";
        public static final String APPCHAT_GET_CHATID = "/cgi-bin/appchat/get"; // query: chatid=
        public static final String APPCHAT_SEND = "/cgi-bin/appchat/send";
    }

    /** 基础与凭证（11 个）。 */
    public static final class Core
    {
        private Core()
        {
        }

        public static final String GET_JSAPI_TICKET = "/cgi-bin/get_jsapi_ticket";
        public static final String GET_AGENT_CONFIG_TICKET = "/cgi-bin/ticket/get"; // query: &type=agent_config
        public static final String GET_CALLBACK_IP = "/cgi-bin/getcallbackip";
        public static final String GET_API_DOMAIN_IP = "/cgi-bin/get_api_domain_ip";
        public static final String BATCH_REPLACE_PARTY = "/cgi-bin/batch/replaceparty";
        public static final String BATCH_SYNC_USER = "/cgi-bin/batch/syncuser";
        public static final String BATCH_REPLACE_USER = "/cgi-bin/batch/replaceuser";
        public static final String BATCH_GET_RESULT = "/cgi-bin/batch/getresult"; // query: jobid=
        public static final String JSCODE_TO_SESSION = "/cgi-bin/miniprogram/jscode2session";
        public static final String GET_TOKEN = "/cgi-bin/gettoken"; // query: corpid=%s&corpsecret=%s
        public static final String WEBHOOK_SEND = "/cgi-bin/webhook/send"; // query: key=
    }

    /** 企业互联（3 个）。 */
    public static final class CorpGroup
    {
        private CorpGroup()
        {
        }

        public static final String LIST_SHARE_APP_INFO = "/cgi-bin/corpgroup/corp/list_app_share_info";
        public static final String CORP_GET_TOKEN = "/cgi-bin/corpgroup/corp/gettoken";
        public static final String MA_TRANSFER_SESSION = "/cgi-bin/miniprogram/transfer_session";
    }

    /** 部门（6 个）。 */
    public static final class Department
    {
        private Department()
        {
        }

        public static final String DEPARTMENT_CREATE = "/cgi-bin/department/create";
        public static final String DEPARTMENT_UPDATE = "/cgi-bin/department/update";
        public static final String DEPARTMENT_GET = "/cgi-bin/department/get"; // query: id=%d
        public static final String DEPARTMENT_DELETE = "/cgi-bin/department/delete"; // query: id=%d
        public static final String DEPARTMENT_LIST = "/cgi-bin/department/list";
        public static final String DEPARTMENT_SIMPLE_LIST = "/cgi-bin/department/simplelist";
    }

    /** 异步导出（5 个）。 */
    public static final class Export
    {
        private Export()
        {
        }

        public static final String SIMPLE_USER = "/cgi-bin/export/simple_user";
        public static final String USER = "/cgi-bin/export/user";
        public static final String DEPARTMENT = "/cgi-bin/export/department";
        public static final String TAG_USER = "/cgi-bin/export/taguser";
        public static final String GET_RESULT = "/cgi-bin/export/get_result"; // query: jobid=%s
    }

    /** 客户与外部联系人（75 个）。 */
    public static final class ExternalContact
    {
        private ExternalContact()
        {
        }

        public static final String GET_EXTERNAL_CONTACT = "/cgi-bin/crm/get_external_contact"; // query: external_userid=
        public static final String ADD_CONTACT_WAY = "/cgi-bin/externalcontact/add_contact_way";
        public static final String GET_CONTACT_WAY = "/cgi-bin/externalcontact/get_contact_way";
        public static final String LIST_CONTACT_WAY = "/cgi-bin/externalcontact/list_contact_way";
        public static final String UPDATE_CONTACT_WAY = "/cgi-bin/externalcontact/update_contact_way";
        public static final String DEL_CONTACT_WAY = "/cgi-bin/externalcontact/del_contact_way";
        public static final String CLOSE_TEMP_CHAT = "/cgi-bin/externalcontact/close_temp_chat";
        public static final String GET_FOLLOW_USER_LIST = "/cgi-bin/externalcontact/get_follow_user_list";
        public static final String GET_CONTACT_DETAIL = "/cgi-bin/externalcontact/get"; // query: external_userid=
        public static final String CONVERT_TO_OPENID = "/cgi-bin/externalcontact/convert_to_openid";
        public static final String UNIONID_TO_EXTERNAL_USERID = "/cgi-bin/externalcontact/unionid_to_external_userid";
        public static final String GET_NEW_EXTERNAL_USERID = "/cgi-bin/externalcontact/get_new_external_userid";
        public static final String TO_SERVICE_EXTERNAL_USERID = "/cgi-bin/externalcontact/to_service_external_userid";
        public static final String GET_CONTACT_DETAIL_BATCH = "/cgi-bin/externalcontact/batch/get_by_user";
        public static final String GET_CONTACT_LIST = "/cgi-bin/externalcontact/contact_list";
        public static final String UPDATE_REMARK = "/cgi-bin/externalcontact/remark";
        public static final String LIST_EXTERNAL_CONTACT = "/cgi-bin/externalcontact/list"; // query: userid=
        public static final String LIST_UNASSIGNED_CONTACT = "/cgi-bin/externalcontact/get_unassigned_list";
        public static final String TRANSFER_UNASSIGNED_CONTACT = "/cgi-bin/externalcontact/transfer";
        public static final String TRANSFER_CUSTOMER = "/cgi-bin/externalcontact/transfer_customer";
        public static final String TRANSFER_RESULT = "/cgi-bin/externalcontact/transfer_result";
        public static final String RESIGNED_TRANSFER_CUSTOMER = "/cgi-bin/externalcontact/resigned/transfer_customer";
        public static final String RESIGNED_TRANSFER_RESULT = "/cgi-bin/externalcontact/resigned/transfer_result";
        public static final String GROUP_CHAT_LIST = "/cgi-bin/externalcontact/groupchat/list";
        public static final String GROUP_CHAT_INFO = "/cgi-bin/externalcontact/groupchat/get";
        public static final String OPENID_TO_CHATID = "/cgi-bin/externalcontact/opengid_to_chatid";
        public static final String GROUP_CHAT_TRANSFER = "/cgi-bin/externalcontact/groupchat/transfer";
        public static final String GROUP_CHAT_ONJOB_TRANSFER = "/cgi-bin/externalcontact/groupchat/onjob_transfer";
        public static final String LIST_USER_BEHAVIOR_DATA = "/cgi-bin/externalcontact/get_user_behavior_data";
        public static final String LIST_GROUP_CHAT_DATA = "/cgi-bin/externalcontact/groupchat/statistic";
        public static final String ADD_JOIN_WAY = "/cgi-bin/externalcontact/groupchat/add_join_way";
        public static final String GET_JOIN_WAY = "/cgi-bin/externalcontact/groupchat/get_join_way";
        public static final String UPDATE_JOIN_WAY = "/cgi-bin/externalcontact/groupchat/update_join_way";
        public static final String DEL_JOIN_WAY = "/cgi-bin/externalcontact/groupchat/del_join_way";
        public static final String ADD_MSG_TEMPLATE = "/cgi-bin/externalcontact/add_msg_template";
        public static final String REMIND_GROUP_MSG_SEND = "/cgi-bin/externalcontact/remind_groupmsg_send";
        public static final String CANCEL_GROUP_MSG_SEND = "/cgi-bin/externalcontact/cancel_groupmsg_send";
        public static final String SEND_WELCOME_MSG = "/cgi-bin/externalcontact/send_welcome_msg";
        public static final String GET_CORP_TAG_LIST = "/cgi-bin/externalcontact/get_corp_tag_list";
        public static final String ADD_CORP_TAG = "/cgi-bin/externalcontact/add_corp_tag";
        public static final String EDIT_CORP_TAG = "/cgi-bin/externalcontact/edit_corp_tag";
        public static final String DEL_CORP_TAG = "/cgi-bin/externalcontact/del_corp_tag";
        public static final String MARK_TAG = "/cgi-bin/externalcontact/mark_tag";
        public static final String ADD_MOMENT_TASK = "/cgi-bin/externalcontact/add_moment_task";
        public static final String GET_MOMENT_TASK_RESULT = "/cgi-bin/externalcontact/get_moment_task_result";
        public static final String CANCEL_MOMENT_TASK = "/cgi-bin/externalcontact/cancel_moment_task";
        public static final String GET_MOMENT_LIST = "/cgi-bin/externalcontact/get_moment_list";
        public static final String GET_MOMENT_TASK = "/cgi-bin/externalcontact/get_moment_task";
        public static final String GET_MOMENT_CUSTOMER_LIST = "/cgi-bin/externalcontact/get_moment_customer_list";
        public static final String GET_MOMENT_SEND_RESULT = "/cgi-bin/externalcontact/get_moment_send_result";
        public static final String GET_MOMENT_COMMENTS = "/cgi-bin/externalcontact/get_moment_comments";
        public static final String GET_GROUP_MSG_SEND_RESULT = "/cgi-bin/externalcontact/get_groupmsg_send_result";
        public static final String GET_GROUP_MSG_TASK = "/cgi-bin/externalcontact/get_groupmsg_task";
        public static final String GET_GROUP_MSG_LIST_V2 = "/cgi-bin/externalcontact/get_groupmsg_list_v2";
        public static final String GET_GROUP_MSG_RESULT = "/cgi-bin/externalcontact/get_group_msg_result";
        public static final String GET_PRODUCT_ALBUM = "/cgi-bin/externalcontact/get_product_album";
        public static final String GET_PRODUCT_ALBUM_LIST = "/cgi-bin/externalcontact/get_product_album_list";
        public static final String ADD_PRODUCT_ALBUM = "/cgi-bin/externalcontact/add_product_album";
        public static final String UPDATE_PRODUCT_ALBUM = "/cgi-bin/externalcontact/update_product_album";
        public static final String DELETE_PRODUCT_ALBUM = "/cgi-bin/externalcontact/delete_product_album";
        public static final String GROUP_WELCOME_TEMPLATE_ADD = "/cgi-bin/externalcontact/group_welcome_template/add";
        public static final String GROUP_WELCOME_TEMPLATE_GET = "/cgi-bin/externalcontact/group_welcome_template/get";
        public static final String GROUP_WELCOME_TEMPLATE_DEL = "/cgi-bin/externalcontact/group_welcome_template/del";
        public static final String UPLOAD_ATTACHMENT = "/cgi-bin/media/upload_attachment";
        public static final String GET_SUBSCRIBE_QR_CODE = "/cgi-bin/externalcontact/get_subscribe_qr_code";
        public static final String SET_SUBSCRIBE_MODE = "/cgi-bin/externalcontact/set_subscribe_mode";
        public static final String GET_SUBSCRIBE_MODE = "/cgi-bin/externalcontact/get_subscribe_mode";
        public static final String EXTERNAL_CONTACT_GET = "/cgi-bin/externalcontact/get"; // query: external_userid=
        public static final String ADD_INTERCEPT_RULE = "/cgi-bin/externalcontact/add_intercept_rule";
        public static final String UPDATE_INTERCEPT_RULE = "/cgi-bin/externalcontact/update_intercept_rule";
        public static final String DEL_INTERCEPT_RULE = "/cgi-bin/externalcontact/del_intercept_rule";
        public static final String GET_INTERCEPT_RULE_LIST = "/cgi-bin/externalcontact/get_intercept_rule_list";
        public static final String GET_INTERCEPT_RULE = "/cgi-bin/externalcontact/get_intercept_rule";
        public static final String CUSTOMER_ACQUISITION_LINK_GET = "/cgi-bin/externalcontact/customer_acquisition/get";
        public static final String CUSTOMER_ACQUISITION_QUOTA = "/cgi-bin/externalcontact/customer_acquisition_quota";
    }

    /** 人事助手（3 个）。 */
    public static final class Hr
    {
        private Hr()
        {
        }

        public static final String GET_FIELD_INFO = "/cgi-bin/hr/get_fields";
        public static final String GET_EMPLOYEE_FIELD_INFO = "/cgi-bin/hr/get_staff_info";
        public static final String UPDATE_EMPLOYEE_FIELD_INFO = "/cgi-bin/hr/update_staff_info";
    }

    /** ID 转换（4 个）。 */
    public static final class IdConvert
    {
        private IdConvert()
        {
        }

        public static final String EXTERNAL_TAG_ID = "/cgi-bin/idconvert/external_tagid";
        public static final String UNION_ID_TO_EXTERNAL_USER_ID = "/cgi-bin/idconvert/unionid_to_external_userid";
        public static final String OPEN_KF_ID = "/cgi-bin/idconvert/open_kfid";
        public static final String CONVERT_TMP_EXTERNAL_USER_ID = "/cgi-bin/idconvert/convert_tmp_external_userid";
    }

    /** 智能机器人（7 个）。 */
    public static final class IntelligentRobot
    {
        private IntelligentRobot()
        {
        }

        public static final String CREATE_ROBOT = "/cgi-bin/intelligent_robot/create";
        public static final String DELETE_ROBOT = "/cgi-bin/intelligent_robot/delete";
        public static final String UPDATE_ROBOT = "/cgi-bin/intelligent_robot/update";
        public static final String GET_ROBOT = "/cgi-bin/intelligent_robot/get";
        public static final String CHAT = "/cgi-bin/intelligent_robot/chat";
        public static final String RESET_SESSION = "/cgi-bin/intelligent_robot/reset_session";
        public static final String SEND_MESSAGE = "/cgi-bin/intelligent_robot/send_message";
    }

    /** 微信客服（18 个）。 */
    public static final class Kf
    {
        private Kf()
        {
        }

        public static final String ACCOUNT_ADD = "/cgi-bin/kf/account/add";
        public static final String ACCOUNT_UPD = "/cgi-bin/kf/account/update";
        public static final String ACCOUNT_DEL = "/cgi-bin/kf/account/del";
        public static final String ACCOUNT_LIST = "/cgi-bin/kf/account/list";
        public static final String ADD_CONTACT_WAY = "/cgi-bin/kf/add_contact_way";
        public static final String SERVICER_ADD = "/cgi-bin/kf/servicer/add";
        public static final String SERVICER_DEL = "/cgi-bin/kf/servicer/del";
        public static final String SERVICER_LIST = "/cgi-bin/kf/servicer/list"; // query: open_kfid=
        public static final String SERVICE_STATE_GET = "/cgi-bin/kf/service_state/get";
        public static final String SERVICE_STATE_TRANS = "/cgi-bin/kf/service_state/trans";
        public static final String SYNC_MSG = "/cgi-bin/kf/sync_msg";
        public static final String SEND_MSG = "/cgi-bin/kf/send_msg";
        public static final String SEND_MSG_ON_EVENT = "/cgi-bin/kf/send_msg_on_event";
        public static final String CUSTOMER_BATCH_GET = "/cgi-bin/kf/customer/batchget";
        public static final String GET_CORP_STATISTIC = "/cgi-bin/kf/get_corp_statistic";
        public static final String GET_SERVICER_STATISTIC = "/cgi-bin/kf/get_servicer_statistic";
        public static final String CUSTOMER_UPGRADE_SERVICE = "/cgi-bin/kf/customer/upgrade_service";
        public static final String CUSTOMER_CANCEL_UPGRADE_SERVICE = "/cgi-bin/kf/customer/cancel_upgrade_service";
    }

    /** 接口许可（13 个）。 */
    public static final class License
    {
        private License()
        {
        }

        public static final String CREATE_NEW_ORDER = "/cgi-bin/license/create_new_order";
        public static final String CREATE_RENEW_ORDER_JOB = "/cgi-bin/license/create_renew_order_job";
        public static final String SUBMIT_ORDER_JOB = "/cgi-bin/license/submit_order_job";
        public static final String LIST_ORDER = "/cgi-bin/license/list_order";
        public static final String GET_ORDER = "/cgi-bin/license/get_order";
        public static final String LIST_ORDER_ACCOUNT = "/cgi-bin/license/list_order_account";
        public static final String ACTIVE_ACCOUNT = "/cgi-bin/license/active_account";
        public static final String BATCH_ACTIVE_ACCOUNT = "/cgi-bin/license/batch_active_account";
        public static final String GET_ACTIVE_INFO_BY_CODE = "/cgi-bin/license/get_active_info_by_code";
        public static final String BATCH_GET_ACTIVE_INFO_BY_CODE = "/cgi-bin/license/batch_get_active_info_by_code";
        public static final String LIST_ACTIVED_ACCOUNT = "/cgi-bin/license/list_actived_account";
        public static final String GET_ACTIVE_INFO_BY_USER = "/cgi-bin/license/get_active_info_by_user";
        public static final String BATCH_TRANSFER_LICENSE = "/cgi-bin/license/batch_transfer_license";
    }

    /** 上下游/互联企业（6 个）。 */
    public static final class LinkedCorp
    {
        private LinkedCorp()
        {
        }

        public static final String GET_PERM_LIST = "/cgi-bin/linkedcorp/agent/get_perm_list";
        public static final String GET_USER = "/cgi-bin/linkedcorp/user/get";
        public static final String GET_USER_SIMPLELIST = "/cgi-bin/linkedcorp/user/simplelist";
        public static final String GET_USER_LIST = "/cgi-bin/linkedcorp/user/list";
        public static final String GET_DEPARTMENT_LIST = "/cgi-bin/linkedcorp/department/list";
        public static final String SENG_MESSAGE = "/cgi-bin/linkedcorp/message/send";
    }

    /** 直播（9 个）。 */
    public static final class Living
    {
        private Living()
        {
        }

        public static final String GET_LIVING_CODE = "/cgi-bin/living/get_living_code";
        public static final String GET_LIVING_INFO = "/cgi-bin/living/get_living_info"; // query: livingid=
        public static final String GET_WATCH_STAT = "/cgi-bin/living/get_watch_stat";
        public static final String GET_LIVING_SHARE_INFO = "/cgi-bin/living/get_living_share_info";
        public static final String GET_USER_ALL_LIVINGID = "/cgi-bin/living/get_user_all_livingid";
        public static final String CREATE = "/cgi-bin/living/create";
        public static final String MODIFY = "/cgi-bin/living/modify";
        public static final String CANCEL = "/cgi-bin/living/cancel";
        public static final String DELETE_REPLAY_DATA = "/cgi-bin/living/delete_replay_data";
    }

    /** 素材与媒体（6 个）。 */
    public static final class Media
    {
        private Media()
        {
        }

        public static final String MEDIA_GET = "/cgi-bin/media/get";
        public static final String MEDIA_UPLOAD = "/cgi-bin/media/upload"; // query: type=
        public static final String IMG_UPLOAD = "/cgi-bin/media/uploadimg";
        public static final String JSSDK_MEDIA_GET = "/cgi-bin/media/get/jssdk";
        public static final String GET_UPLOAD_BY_URL_RESULT = "/cgi-bin/media/get_upload_by_url_result";
        public static final String UPLOAD_BY_URL = "/cgi-bin/media/upload_by_url";
    }

    /** 自定义菜单（3 个）。 */
    public static final class Menu
    {
        private Menu()
        {
        }

        public static final String MENU_CREATE = "/cgi-bin/menu/create"; // query: agentid=%d
        public static final String MENU_DELETE = "/cgi-bin/menu/delete"; // query: agentid=%d
        public static final String MENU_GET = "/cgi-bin/menu/get"; // query: agentid=%d
    }

    /** 应用消息（5 个）。 */
    public static final class Message
    {
        private Message()
        {
        }

        public static final String MESSAGE_SEND = "/cgi-bin/message/send";
        public static final String GET_STATISTICS = "/cgi-bin/message/get_statistics";
        public static final String EXTERNAL_CONTACT_MESSAGE_SEND = "/cgi-bin/externalcontact/message/send";
        public static final String MESSAGE_RECALL = "/cgi-bin/message/recall";
        public static final String LINKEDCORP_MESSAGE_SEND = "/cgi-bin/linkedcorp/message/send";
    }

    /** 会话内容存档（3 个）。 */
    public static final class MsgAudit
    {
        private MsgAudit()
        {
        }

        public static final String GET_PERMIT_USER_LIST = "/cgi-bin/msgaudit/get_permit_user_list";
        public static final String GET_GROUP_CHAT = "/cgi-bin/msgaudit/groupchat/get";
        public static final String CHECK_SINGLE_AGREE = "/cgi-bin/msgaudit/check_single_agree";
    }

    /** OA（审批/打卡/日程/会议/文档/微盘/邮件）（105 个）。 */
    public static final class Oa
    {
        private Oa()
        {
        }

        public static final String GET_CORP_CHECKIN_OPTION = "/cgi-bin/checkin/getcorpcheckinoption";
        public static final String GET_CHECKIN_DATA = "/cgi-bin/checkin/getcheckindata";
        public static final String GET_CHECKIN_OPTION = "/cgi-bin/checkin/getcheckinoption";
        public static final String GET_CHECKIN_DAY_DATA = "/cgi-bin/checkin/getcheckin_daydata";
        public static final String GET_CHECKIN_MONTH_DATA = "/cgi-bin/checkin/getcheckin_monthdata";
        public static final String GET_CHECKIN_SCHEDULE_DATA = "/cgi-bin/checkin/getcheckinschedulist";
        public static final String SET_CHECKIN_SCHEDULE_DATA = "/cgi-bin/checkin/setcheckinschedulist";
        public static final String ADD_CHECK_IN_USER_FACE = "/cgi-bin/checkin/addcheckinuserface";
        public static final String COPY_TEMPLATE = "/cgi-bin/oa/approval/copytemplate";
        public static final String GET_TEMPLATE_DETAIL = "/cgi-bin/oa/gettemplatedetail";
        public static final String CREATE_TEMPLATE = "/cgi-bin/oa/approval/create_template";
        public static final String UPDATE_TEMPLATE = "/cgi-bin/oa/approval/update_template";
        public static final String APPLY_EVENT = "/cgi-bin/oa/applyevent";
        public static final String GET_APPROVAL_INFO = "/cgi-bin/oa/getapprovalinfo";
        public static final String GET_APPROVAL_DETAIL = "/cgi-bin/oa/getapprovaldetail";
        public static final String GET_APPROVAL_DATA = "/cgi-bin/corp/getapprovaldata";
        public static final String GET_CORP_CONF = "/cgi-bin/oa/vacation/getcorpconf";
        public static final String GET_USER_VACATION_QUOTA = "/cgi-bin/oa/vacation/getuservacationquota";
        public static final String SET_ONE_USER_QUOTA = "/cgi-bin/oa/vacation/setoneuserquota";
        public static final String GET_DIAL_RECORD = "/cgi-bin/dial/get_dial_record";
        public static final String CALENDAR_ADD = "/cgi-bin/oa/calendar/add";
        public static final String CALENDAR_UPDATE = "/cgi-bin/oa/calendar/update";
        public static final String CALENDAR_GET = "/cgi-bin/oa/calendar/get";
        public static final String CALENDAR_DEL = "/cgi-bin/oa/calendar/del";
        public static final String SCHEDULE_ADD = "/cgi-bin/oa/schedule/add";
        public static final String SCHEDULE_UPDATE = "/cgi-bin/oa/schedule/update";
        public static final String SCHEDULE_GET = "/cgi-bin/oa/schedule/get";
        public static final String SCHEDULE_DEL = "/cgi-bin/oa/schedule/del";
        public static final String SCHEDULE_LIST = "/cgi-bin/oa/schedule/get_by_calendar";
        public static final String MEETING_ADD = "/cgi-bin/meeting/create";
        public static final String MEETING_UPDATE = "/cgi-bin/meeting/update";
        public static final String MEETING_CANCEL = "/cgi-bin/meeting/cancel";
        public static final String MEETING_DETAIL = "/cgi-bin/meeting/get_info";
        public static final String GET_USER_MEETING_ID = "/cgi-bin/meeting/get_user_meetingid";
        public static final String MEETINGROOM_ADD = "/cgi-bin/oa/meetingroom/add";
        public static final String MEETINGROOM_LIST = "/cgi-bin/oa/meetingroom/list";
        public static final String MEETINGROOM_EDIT = "/cgi-bin/oa/meetingroom/edit";
        public static final String MEETINGROOM_DEL = "/cgi-bin/oa/meetingroom/del";
        public static final String MEETINGROOM_GET_BOOKING_INFO = "/cgi-bin/oa/meetingroom/get_booking_info";
        public static final String MEETINGROOM_BOOK = "/cgi-bin/oa/meetingroom/book";
        public static final String MEETINGROOM_BOOK_BY_SCHEDULE = "/cgi-bin/oa/meetingroom/book_by_schedule";
        public static final String MEETINGROOM_BOOK_BY_MEETING = "/cgi-bin/oa/meetingroom/book_by_meeting";
        public static final String MEETINGROOM_CANCEL_BOOK = "/cgi-bin/oa/meetingroom/cancel_book";
        public static final String MEETINGROOM_BOOKINFO_GET = "/cgi-bin/oa/meetingroom/bookinfo/get";
        public static final String SPACE_CREATE = "/cgi-bin/wedrive/space_create";
        public static final String SPACE_RENAME = "/cgi-bin/wedrive/space_rename";
        public static final String SPACE_DISMISS = "/cgi-bin/wedrive/space_dismiss";
        public static final String SPACE_INFO = "/cgi-bin/wedrive/space_info";
        public static final String SPACE_ACL_ADD = "/cgi-bin/wedrive/space_acl_add";
        public static final String SPACE_ACL_DEL = "/cgi-bin/wedrive/space_acl_del";
        public static final String SPACE_SETTING = "/cgi-bin/wedrive/space_setting";
        public static final String SPACE_SHARE = "/cgi-bin/wedrive/space_share";
        public static final String FILE_LIST = "/cgi-bin/wedrive/file_list";
        public static final String FILE_UPLOAD = "/cgi-bin/wedrive/file_upload";
        public static final String FILE_DOWNLOAD = "/cgi-bin/wedrive/file_download";
        public static final String FILE_RENAME = "/cgi-bin/wedrive/file_rename";
        public static final String FILE_CREATE = "/cgi-bin/wedrive/file_create";
        public static final String FILE_MOVE = "/cgi-bin/wedrive/file_move";
        public static final String FILE_DELETE = "/cgi-bin/wedrive/file_delete";
        public static final String FILE_INFO = "/cgi-bin/wedrive/file_info";
        public static final String FILE_ACL_ADD = "/cgi-bin/wedrive/file_acl_add";
        public static final String FILE_ACL_DEL = "/cgi-bin/wedrive/file_acl_del";
        public static final String FILE_SETTING = "/cgi-bin/wedrive/file_setting";
        public static final String FILE_SHARE = "/cgi-bin/wedrive/file_share";
        public static final String GET_OPEN_APPROVAL_DATA = "/cgi-bin/corp/getopenapprovaldata";
        public static final String WEDOC_CREATE_DOC = "/cgi-bin/wedoc/create_doc";
        public static final String WEDOC_RENAME_DOC = "/cgi-bin/wedoc/rename_doc";
        public static final String WEDOC_DEL_DOC = "/cgi-bin/wedoc/del_doc";
        public static final String WEDOC_GET_DOC_BASE_INFO = "/cgi-bin/wedoc/get_doc_base_info";
        public static final String WEDOC_DOC_SHARE = "/cgi-bin/wedoc/doc_share";
        public static final String WEDOC_DOC_GET_AUTH = "/cgi-bin/wedoc/doc_get_auth";
        public static final String WEDOC_MOD_DOC_JOIN_RULE = "/cgi-bin/wedoc/mod_doc_join_rule";
        public static final String WEDOC_MOD_DOC_MEMBER = "/cgi-bin/wedoc/mod_doc_member";
        public static final String WEDOC_MOD_DOC_SAFETY_SETTING = "/cgi-bin/wedoc/mod_doc_safty_setting";
        public static final String WEDOC_CREATE_FORM = "/cgi-bin/wedoc/create_collect";
        public static final String WEDOC_MODIFY_FORM = "/cgi-bin/wedoc/modify_collect";
        public static final String WEDOC_GET_FORM_INFO = "/cgi-bin/wedoc/get_form_info";
        public static final String WEDOC_GET_FORM_STATISTIC = "/cgi-bin/wedoc/get_form_statistic";
        public static final String WEDOC_GET_FORM_ANSWER = "/cgi-bin/wedoc/get_form_answer";
        public static final String WEDOC_SPREADSHEET_BATCH_UPDATE = "/cgi-bin/wedoc/spreadsheet/batch_update";
        public static final String WEDOC_GET_DOC_DATA = "/cgi-bin/wedoc/get_doc_data";
        public static final String WEDOC_MOD_DOC = "/cgi-bin/wedoc/mod_doc";
        public static final String WEDOC_UPLOAD_DOC_IMAGE = "/cgi-bin/wedoc/upload_doc_image";
        public static final String WEDOC_ADD_ADMIN = "/cgi-bin/wedoc/add_admin";
        public static final String WEDOC_DEL_ADMIN = "/cgi-bin/wedoc/del_admin";
        public static final String WEDOC_GET_ADMIN_LIST = "/cgi-bin/wedoc/get_admin_list";
        public static final String WEDOC_SMARTSHEET_GET_SHEET_AUTH = "/cgi-bin/wedoc/smartsheet/get_sheet_auth";
        public static final String WEDOC_SMARTSHEET_MOD_SHEET_AUTH = "/cgi-bin/wedoc/smartsheet/mod_sheet_auth";
        public static final String WEDOC_SMARTSHEET_GET_SHEET = "/cgi-bin/wedoc/smartsheet/get_sheet";
        public static final String WEDOC_SMARTSHEET_ADD_SHEET = "/cgi-bin/wedoc/smartsheet/add_sheet";
        public static final String WEDOC_SMARTSHEET_DELETE_SHEET = "/cgi-bin/wedoc/smartsheet/delete_sheet";
        public static final String WEDOC_SMARTSHEET_UPDATE_SHEET = "/cgi-bin/wedoc/smartsheet/update_sheet";
        public static final String WEDOC_SMARTSHEET_GET_VIEWS = "/cgi-bin/wedoc/smartsheet/get_views";
        public static final String WEDOC_SMARTSHEET_ADD_VIEW = "/cgi-bin/wedoc/smartsheet/add_view";
        public static final String WEDOC_SMARTSHEET_DELETE_VIEWS = "/cgi-bin/wedoc/smartsheet/delete_views";
        public static final String WEDOC_SMARTSHEET_UPDATE_VIEW = "/cgi-bin/wedoc/smartsheet/update_view";
        public static final String WEDOC_SMARTSHEET_GET_FIELDS = "/cgi-bin/wedoc/smartsheet/get_fields";
        public static final String WEDOC_SMARTSHEET_ADD_FIELDS = "/cgi-bin/wedoc/smartsheet/add_fields";
        public static final String WEDOC_SMARTSHEET_DELETE_FIELDS = "/cgi-bin/wedoc/smartsheet/delete_fields";
        public static final String WEDOC_SMARTSHEET_UPDATE_FIELDS = "/cgi-bin/wedoc/smartsheet/update_fields";
        public static final String WEDOC_SMARTSHEET_GET_RECORDS = "/cgi-bin/wedoc/smartsheet/get_records";
        public static final String WEDOC_SMARTSHEET_ADD_RECORDS = "/cgi-bin/wedoc/smartsheet/add_records";
        public static final String WEDOC_SMARTSHEET_DELETE_RECORDS = "/cgi-bin/wedoc/smartsheet/delete_records";
        public static final String WEDOC_SMARTSHEET_UPDATE_RECORDS = "/cgi-bin/wedoc/smartsheet/update_records";
        public static final String EXMAIL_APP_COMPOSE_SEND = "/cgi-bin/exmail/app/compose_send";
    }

    /** OAuth2 与身份（5 个）。 */
    public static final class OAuth2
    {
        private OAuth2()
        {
        }

        public static final String GET_USER_INFO = "/cgi-bin/user/getuserinfo"; // query: code=%s&agentid=%d
        public static final String GET_SCHOOL_USER_INFO = "/cgi-bin/school/getuserinfo"; // query: code=%s
        public static final String GET_USER_DETAIL = "/cgi-bin/auth/getuserdetail";
        public static final String GET_USER_AUTH_INFO = "/cgi-bin/auth/getuserinfo"; // query: code=%s
        public static final String GET_TFA_INFO = "/cgi-bin/auth/get_tfa_info";
    }

    /** 家校应用（32 个）。 */
    public static final class School
    {
        private School()
        {
        }

        public static final String GET_HEALTH_REPORT_STAT = "/cgi-bin/health/get_health_report_stat";
        public static final String GET_REPORT_JOBIDS = "/cgi-bin/health/get_report_jobids";
        public static final String GET_REPORT_JOB_INFO = "/cgi-bin/health/get_report_job_info";
        public static final String GET_REPORT_ANSWER = "/cgi-bin/health/get_report_answer";
        public static final String GET_HEALTH_QRCODE = "/cgi-bin/school/user/get_health_qrcode";
        public static final String BATCH_CREATE_STUDENT = "/cgi-bin/school/user/batch_create_student";
        public static final String BATCH_DELETE_STUDENT = "/cgi-bin/school/user/batch_delete_student";
        public static final String BATCH_UPDATE_STUDENT = "/cgi-bin/school/user/batch_update_student";
        public static final String BATCH_CREATE_PARENT = "/cgi-bin/school/user/batch_create_parent";
        public static final String BATCH_DELETE_PARENT = "/cgi-bin/school/user/batch_delete_parent";
        public static final String BATCH_UPDATE_PARENT = "/cgi-bin/school/user/batch_update_parent";
        public static final String CREATE_STUDENT = "/cgi-bin/school/user/create_student";
        public static final String DELETE_STUDENT = "/cgi-bin/school/user/delete_student"; // query: userid=
        public static final String UPDATE_STUDENT = "/cgi-bin/school/user/update_student";
        public static final String CREATE_PARENT = "/cgi-bin/school/user/create_parent";
        public static final String UPDATE_PARENT = "/cgi-bin/school/user/update_parent";
        public static final String DELETE_PARENT = "/cgi-bin/school/user/delete_parent"; // query: userid=
        public static final String GET_USER = "/cgi-bin/school/user/get"; // query: userid=
        public static final String GET_USER_LIST = "/cgi-bin/school/user/list"; // query: department_id=%s&fetch_child=%d
        public static final String GET_USER_LIST_PARENT = "/cgi-bin/school/user/list_parent"; // query: department_id=
        public static final String SET_ARCH_SYNC_MODE = "/cgi-bin/school/set_arch_sync_mode";
        public static final String SET_UPGRADE_INFO = "/cgi-bin/school/set_upgrade_info";
        public static final String DEPARTMENT_CREATE = "/cgi-bin/school/department/create";
        public static final String DEPARTMENT_UPDATE = "/cgi-bin/school/department/update";
        public static final String DEPARTMENT_DELETE = "/cgi-bin/school/department/delete"; // query: id=
        public static final String DEPARTMENT_LIST = "/cgi-bin/school/department/list";
        public static final String GET_PAYMENT_RESULT = "/cgi-bin/school/get_payment_result";
        public static final String GET_TRADE = "/cgi-bin/school/get_trade";
        public static final String GET_ALLOW_SCOPE = "/cgi-bin/school/agent/get_allow_scope"; // query: agentid=
        public static final String GET_LIVING_INFO = "/cgi-bin/school/living/get_living_info"; // query: livingid=
        public static final String GET_WATCH_STAT = "/cgi-bin/school/living/get_watch_stat";
        public static final String GET_UNWATCH_STAT = "/cgi-bin/school/living/get_unwatch_stat";
    }

    /** 标签（7 个）。 */
    public static final class Tag
    {
        private Tag()
        {
        }

        public static final String TAG_CREATE = "/cgi-bin/tag/create";
        public static final String TAG_UPDATE = "/cgi-bin/tag/update";
        public static final String TAG_DELETE = "/cgi-bin/tag/delete"; // query: tagid=%s
        public static final String TAG_LIST = "/cgi-bin/tag/list";
        public static final String TAG_GET = "/cgi-bin/tag/get"; // query: tagid=%s
        public static final String TAG_ADD_TAG_USERS = "/cgi-bin/tag/addtagusers";
        public static final String TAG_DEL_TAG_USERS = "/cgi-bin/tag/deltagusers";
    }

    /** 任务卡片（2 个）。 */
    public static final class TaskCard
    {
        private TaskCard()
        {
        }

        public static final String UPDATE_TASK_CARD = "/cgi-bin/message/update_taskcard";
        public static final String UPDATE_TEMPLATE_CARD = "/cgi-bin/message/update_template_card";
    }

    /** 待办（2 个）。 */
    public static final class Todo
    {
        private Todo()
        {
        }

        public static final String TODO_GET = "/cgi-bin/todo/get";
        public static final String TODO_UPDATE = "/cgi-bin/todo/update";
    }

    /** 服务商/第三方代开发（23 个）。 */
    public static final class Tp
    {
        private Tp()
        {
        }

        public static final String JSCODE_TO_SESSION = "/cgi-bin/service/miniprogram/jscode2session";
        public static final String GET_CORP_TOKEN = "/cgi-bin/service/get_corp_token";
        public static final String GET_PERMANENT_CODE = "/cgi-bin/service/get_permanent_code";
        public static final String GET_V2_PERMANENT_CODE = "/cgi-bin/service/v2/get_permanent_code";
        public static final String GET_SUITE_TOKEN = "/cgi-bin/service/get_suite_token";
        public static final String GET_PROVIDER_TOKEN = "/cgi-bin/service/get_provider_token";
        public static final String GET_PREAUTH_CODE = "/cgi-bin/service/get_pre_auth_code";
        public static final String GET_AUTH_INFO = "/cgi-bin/service/get_auth_info";
        public static final String GET_AUTH_CORP_JSAPI_TICKET = "/cgi-bin/get_jsapi_ticket";
        public static final String GET_SUITE_JSAPI_TICKET = "/cgi-bin/ticket/get";
        public static final String GET_USERINFO3RD = "/cgi-bin/service/auth/getuserinfo3rd";
        public static final String GET_USERDETAIL3RD = "/cgi-bin/service/auth/getuserdetail3rd";
        public static final String GET_LOGIN_INFO = "/cgi-bin/service/get_login_info";
        public static final String GET_CUSTOMIZED_AUTH_URL = "/cgi-bin/service/get_customized_auth_url";
        public static final String GET_TEMPLATE_LIST = "/cgi-bin/service/get_template_list";
        public static final String GET_CUSTOMIZED_APP_DETAIL = "/cgi-bin/service/get_customized_app_detail";
        public static final String CONTACT_SEARCH = "/cgi-bin/service/contact/search";
        public static final String GET_ADMIN_LIST = "/cgi-bin/service/get_admin_list";
        public static final String GET_APP_QRCODE = "/cgi-bin/service/get_app_qrcode";
        public static final String CORPID_TO_OPENCORPID = "/cgi-bin/service/corpid_to_opencorpid";
        public static final String GET_ORDER = "/cgi-bin/service/get_order";
        public static final String GET_ORDER_LIST = "/cgi-bin/service/get_order_list";
        public static final String PROLONG_TRY = "/cgi-bin/service/prolong_try";
    }

    /** 成员（19 个）。 */
    public static final class User
    {
        private User()
        {
        }

        public static final String USER_AUTHENTICATE = "/cgi-bin/user/authsucc"; // query: userid=
        public static final String USER_CREATE = "/cgi-bin/user/create";
        public static final String USER_UPDATE = "/cgi-bin/user/update";
        public static final String USER_DELETE = "/cgi-bin/user/delete"; // query: userid=
        public static final String USER_BATCH_DELETE = "/cgi-bin/user/batchdelete";
        public static final String USER_GET = "/cgi-bin/user/get"; // query: userid=
        public static final String USER_LIST = "/cgi-bin/user/list"; // query: department_id=
        public static final String USER_SIMPLE_LIST = "/cgi-bin/user/simplelist"; // query: department_id=
        public static final String BATCH_INVITE = "/cgi-bin/batch/invite";
        public static final String USER_CONVERT_TO_OPENID = "/cgi-bin/user/convert_to_openid";
        public static final String USER_CONVERT_TO_USERID = "/cgi-bin/user/convert_to_userid";
        public static final String GET_USER_ID = "/cgi-bin/user/getuserid";
        public static final String GET_USER_ID_BY_EMAIL = "/cgi-bin/user/get_userid_by_email";
        public static final String GET_EXTERNAL_CONTACT = "/cgi-bin/crm/get_external_contact"; // query: external_userid=
        public static final String GET_JOIN_QR_CODE = "/cgi-bin/corp/get_join_qrcode"; // query: size_type=
        public static final String GET_ACTIVE_STAT = "/cgi-bin/user/get_active_stat";
        public static final String USERID_TO_OPEN_USERID = "/cgi-bin/batch/userid_to_openuserid";
        public static final String OPEN_USERID_TO_USERID = "/cgi-bin/batch/openuserid_to_userid";
        public static final String USER_LIST_ID = "/cgi-bin/user/list_id";
    }

    private WecomApiPaths()
    {
    }
}
