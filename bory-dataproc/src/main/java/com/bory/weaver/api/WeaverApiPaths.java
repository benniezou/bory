package com.bory.weaver.api;

import java.util.Map;
import java.util.Set;

/**
 * 泛微 E10 / E9 服务端 API 路径常量目录。
 *
 * <p>配套：{@link WeaverApiSpec}（目录项）、{@link WeaverApiCatalog}（检索）、
 * {@code bory-dataproc/docs/weaver-api-paths.md}（清单文档）。口径与
 * {@code com.bory.wecom.api.WecomApiPaths} 一致：<b>只固化纯路径</b>，
 * 查询串已剥离并列入 {@link #queryHint(String)}，路径内 {@code %s} 占位符段已剥离。
 *
 * <p>数据来源：{@code com.bory.weaver.http} 下 33 个 Service 的真实路径字面量，
 * 共 302 条唯一路径 / 30 个分类。<b>纯增量目录，不修改任何现有调用方</b>。
 *
 * <p>前缀体系（{@link PrefixKind}）：SDK 约定 host 为 {@code {baseUrl}/papi/openapi}，
 * 调用方以 {@code host + path} 拼接；{@code SSO}/{@code OPENAPI} 为绝对路径，
 * {@code API_RELATIVE}/{@code LEGACY} 为相对 host 的路径。完整 URL 与凭证注入
 * 仍由各 Service 自行处理（Body 顶层 {@code access_token} + {@code ebbusinessid} header），
 * 本目录不接管 HTTP 发送。
 *
 * @author bory
 */
public final class WeaverApiPaths
{
    /** 统一认证中心（用户级 TGT）前缀 */
    public static final String PREFIX_SSO = "/papi/sso/";
    /** OpenAPI 调用凭证体系前缀 */
    public static final String PREFIX_OPENAPI = "/papi/openapi/";
    /** SDK 风格相对路径前缀（host 已含 /papi/openapi） */
    public static final String PREFIX_API_RELATIVE = "/api/";
    /**
     * SDK / Java 调用示例传入的 host 前缀（由台账 §0 反查）：{@code host = {baseUrl}/papi/openapi}。
     * 仅用于目录层的「E10 风格归一视图」，<b>不代表这些归一路径是官方 E10 接口</b>。
     */
    public static final String E10_HOST_PREFIX = "/papi/openapi";

    /** 路径所属前缀体系。 */
    public enum PrefixKind { SSO, OPENAPI, API_RELATIVE, LEGACY }

    /** 目录固化的 HTTP method（来源：各 Service 的 {@code HttpUtils.sendPostJson/sendPost/sendGet} 真实调用）。 */
    public enum HttpMethod { GET, POST }

    /** 有 E10 官方文档支撑、但以相对路径形态存在的 6 条（L1–L4、F1、P1，台账 §1）。 */
    private static final Set<String> E10_DOCUMENTED_RELATIVE = Set.of(
            "/api/ebuilder/form/formcfg/list/v1/listInit",
            "/api/ebuilder/form/formcfg/list/permission/v1/getList",
            "/api/ebuilder/form/formcfg/list/v1/getListDatas",
            "/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters",
            "/api/ebuilder/form/dataset/v1/getFields",
            "/api/ebuilder/form/dataset/v1/getDetail");

    /** 302 条路径的 HTTP method，按代码真实调用反查固化；与台账 §1 文档「请求方式」交叉校验一致。 */
    private static final Map<String, HttpMethod> METHODS = Map.ofEntries(
            Map.entry("/api/architecture/v1/external/query/employee/list", HttpMethod.POST),
            Map.entry("/api/architecture/v1/external/query/link/log", HttpMethod.POST),
            Map.entry("/api/architecture/v1/external/query/url/meaning", HttpMethod.POST),
            Map.entry("/api/attend/web/open/check", HttpMethod.POST),
            Map.entry("/api/attend/web/open/getSignInData", HttpMethod.POST),
            Map.entry("/api/attend/web/open/getSignOutData", HttpMethod.POST),
            Map.entry("/api/attend/web/open/getVacationBalance", HttpMethod.POST),
            Map.entry("/api/basicserver/v1/login/findAccount", HttpMethod.POST),
            Map.entry("/api/basicserver/v1/logincheck/checkAccount", HttpMethod.POST),
            Map.entry("/api/calendar/openapi/v1/batchUpdateAgenda", HttpMethod.POST),
            Map.entry("/api/calendar/openapi/v1/createAgenda", HttpMethod.POST),
            Map.entry("/api/calendar/openapi/v1/deleteById", HttpMethod.POST),
            Map.entry("/api/calendar/openapi/v1/queryById", HttpMethod.POST),
            Map.entry("/api/calendar/openapi/v1/queryIndexAgenda", HttpMethod.POST),
            Map.entry("/api/calendar/openapi/v1/querySearchAgenda", HttpMethod.POST),
            Map.entry("/api/calendar/openapi/v1/queryTypes", HttpMethod.POST),
            Map.entry("/api/calendar/openapi/v1/queryUrgency", HttpMethod.POST),
            Map.entry("/api/calendar/openapi/v1/updateById", HttpMethod.POST),
            Map.entry("/api/crm/v2/employeeComment", HttpMethod.POST),
            Map.entry("/api/doc/document/v2/addDocumentLog", HttpMethod.POST),
            Map.entry("/api/doc/document/v2/checkEditLock", HttpMethod.POST),
            Map.entry("/api/doc/document/v2/create", HttpMethod.POST),
            Map.entry("/api/doc/document/v2/destory", HttpMethod.POST),
            Map.entry("/api/doc/document/v2/docCount", HttpMethod.POST),
            Map.entry("/api/doc/document/v2/folderDocList", HttpMethod.POST),
            Map.entry("/api/doc/document/v2/info", HttpMethod.GET),
            Map.entry("/api/doc/document/v2/invalidate", HttpMethod.POST),
            Map.entry("/api/doc/document/v2/logs", HttpMethod.GET),
            Map.entry("/api/doc/document/v2/property", HttpMethod.GET),
            Map.entry("/api/doc/document/v2/saveDoc", HttpMethod.POST),
            Map.entry("/api/doc/document/v2/tabInfo", HttpMethod.GET),
            Map.entry("/api/doc/document/v2/versions", HttpMethod.GET),
            Map.entry("/api/doc/documents/list/all", HttpMethod.POST),
            Map.entry("/api/doc/documents/list/getAllCount", HttpMethod.POST),
            Map.entry("/api/doc/documents/list/mine", HttpMethod.POST),
            Map.entry("/api/doc/folder/list", HttpMethod.POST),
            Map.entry("/api/doc/folder/tree/rootNodes", HttpMethod.POST),
            Map.entry("/api/doc/folder/tree/subNodes", HttpMethod.POST),
            Map.entry("/api/doc/v2/attList", HttpMethod.GET),
            Map.entry("/api/eb/open/hrm/v1/bindUser", HttpMethod.GET),
            Map.entry("/api/eb/open/hrm/v1/getEmployeeIdByThirdUserId", HttpMethod.GET),
            Map.entry("/api/eb/open/hrm/v1/getThirdUserByOaEmployeeId", HttpMethod.GET),
            Map.entry("/api/eb/open/hrm/v1/unBindUser", HttpMethod.GET),
            Map.entry("/api/eb/open/thirdapi/v1/getAccessToken", HttpMethod.GET),
            Map.entry("/api/ebuilder/coms/common/getConfig", HttpMethod.GET),
            Map.entry("/api/ebuilder/coms/navmenu/getData", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/dataset/v1/getDetail", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/dataset/v1/getFields", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/formcfg/list/permission/v1/getList", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/formcfg/list/v1/getListDatas", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/formcfg/list/v1/listInit", HttpMethod.POST),
            Map.entry("/api/file/v2/common/download/", HttpMethod.GET),
            Map.entry("/api/file/v2/common/download/e9", HttpMethod.GET),
            Map.entry("/api/file/v2/common/file/getFileVersion", HttpMethod.POST),
            Map.entry("/api/file/v2/common/file/queryFileInfo", HttpMethod.POST),
            Map.entry("/api/file/v2/common/upload", HttpMethod.POST),
            Map.entry("/api/file/v2/common/upload/base64", HttpMethod.POST),
            Map.entry("/api/fna/workflow/core/paService/v1/getWorkflowRequest", HttpMethod.GET),
            Map.entry("/api/fna/workflow/core/paService/v1/saveFormData", HttpMethod.POST),
            Map.entry("/api/formdatareport/v2/getFieldOption", HttpMethod.GET),
            Map.entry("/api/hrm/restful/disableDepartment", HttpMethod.POST),
            Map.entry("/api/hrm/restful/enableDepartment", HttpMethod.POST),
            Map.entry("/api/hrm/restful/queryEmployee", HttpMethod.POST),
            Map.entry("/api/hrm/restful/rehireEmployee", HttpMethod.POST),
            Map.entry("/api/intiascore/v1/doSync", HttpMethod.POST),
            Map.entry("/api/mc/msg/markMsg", HttpMethod.POST),
            Map.entry("/api/mc/msg/sendMarketingSms", HttpMethod.POST),
            Map.entry("/api/mc/msg/sendMsg", HttpMethod.POST),
            Map.entry("/api/meeting/meetingOpenApi/addMeeting", HttpMethod.POST),
            Map.entry("/api/meeting/meetingOpenApi/cancelMeeting", HttpMethod.POST),
            Map.entry("/api/meeting/meetingOpenApi/changeMeeting", HttpMethod.POST),
            Map.entry("/api/meeting/meetingOpenApi/getGatewayNewMeetingPortal", HttpMethod.POST),
            Map.entry("/api/meeting/meetingOpenApi/getMeetingInfoList", HttpMethod.POST),
            Map.entry("/api/meeting/meetingOpenApi/meetingChkRoom", HttpMethod.POST),
            Map.entry("/api/my/watch/batchAddWatch", HttpMethod.POST),
            Map.entry("/api/my/watch/batchCancelWatch", HttpMethod.POST),
            Map.entry("/api/my/watch/queryAllWatch", HttpMethod.POST),
            Map.entry("/api/my/workWait/queryWorkWaitList", HttpMethod.POST),
            Map.entry("/api/odoc/list/getCustomlistData", HttpMethod.POST),
            Map.entry("/api/placard/v1/allDatas", HttpMethod.POST),
            Map.entry("/api/task/v3/create", HttpMethod.POST),
            Map.entry("/api/task/v3/status/changeableList", HttpMethod.POST),
            Map.entry("/api/task/v3/update", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/addSignOperator", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/agreeRejectApply", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/batchManualAgent", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/circulate", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/consul", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/consulBack", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/consulOver", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/consulReply", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/consulTurnTodo", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/deleteRequest", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/doCirculateBack", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/doCreateRequest", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/doForceDrawBack", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/doForceOver", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/doForwardBack", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/doIntervenor", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/doTurnTodo", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/dynamicCreateFreeNode", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/forward", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getCirculateBackListData", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getConsulBackList", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getFieldOption", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getForwardBackListData", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getMainRequestBySubRequestId", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getNodeNotOperator", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getParallelRequestBySubRequestId", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getRequestFlowChart", HttpMethod.GET),
            Map.entry("/api/workflow/core/paService/v1/getRequestInfo", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getRequestLog", HttpMethod.GET),
            Map.entry("/api/workflow/core/paService/v1/getRequestNextOperator", HttpMethod.GET),
            Map.entry("/api/workflow/core/paService/v1/getRequestOperatorInfo", HttpMethod.GET),
            Map.entry("/api/workflow/core/paService/v1/getRequestStatus", HttpMethod.GET),
            Map.entry("/api/workflow/core/paService/v1/getSubRequestByMainRequestId", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getSubRequestSetByWorkflowId", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/getWorkflowRequest", HttpMethod.GET),
            Map.entry("/api/workflow/core/paService/v1/manualAgentRequest", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/manualCC", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/newAgent", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/refuseRejectApply", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/rejectApply", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/rejectRequest", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/requestSupervise", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/saveFormData", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/saveRequestLog", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/submitRequest", HttpMethod.POST),
            Map.entry("/api/workflow/core/paService/v1/withdrawRequest", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/addRequestShare", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getAllWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getAllWorkflowRequestList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getBeRejectWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getBeRejectWorkflowRequestList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getCcWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getCcWorkflowRequestList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getComingListData", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getCreateWorkflowCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getCreateWorkflowList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getCreateWorkflowTypeList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getDoingWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getDoingWorkflowRequestList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getForwardWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getForwardWorkflowRequestList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getHandledWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getHandledWorkflowRequestList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getMonitorWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getMonitorWorkflowRequestList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getMyWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getMyWorkflowRequestList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getProcessedWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getProcessedWorkflowRequestList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getToBeReadWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getToBeReadWorkflowRequestList", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getToDoWorkflowRequestCount", HttpMethod.POST),
            Map.entry("/api/workflow/list/paService/v1/getToDoWorkflowRequestList", HttpMethod.POST),
            Map.entry("/attend/v2/check", HttpMethod.POST),
            Map.entry("/attend/v2/getAbsence", HttpMethod.POST),
            Map.entry("/attend/v2/getAbsenteeism", HttpMethod.POST),
            Map.entry("/attend/v2/getAppeals", HttpMethod.POST),
            Map.entry("/attend/v2/getBusinessTrip", HttpMethod.POST),
            Map.entry("/attend/v2/getCollect", HttpMethod.POST),
            Map.entry("/attend/v2/getEarlyOut", HttpMethod.POST),
            Map.entry("/attend/v2/getHoliday", HttpMethod.POST),
            Map.entry("/attend/v2/getHolidayWork", HttpMethod.POST),
            Map.entry("/attend/v2/getLate", HttpMethod.POST),
            Map.entry("/attend/v2/getLeave", HttpMethod.POST),
            Map.entry("/attend/v2/getOut", HttpMethod.POST),
            Map.entry("/attend/v2/getOverTime", HttpMethod.POST),
            Map.entry("/attend/v2/getPlayWork", HttpMethod.POST),
            Map.entry("/attend/v2/getUnchecked", HttpMethod.POST),
            Map.entry("/attend/v2/getWorkDay", HttpMethod.POST),
            Map.entry("/blog/v2/createBlog", HttpMethod.POST),
            Map.entry("/blog/v2/queryBlog", HttpMethod.POST),
            Map.entry("/blog/v2/queryBlogStatistic", HttpMethod.POST),
            Map.entry("/blog/v2/queryDateBlog", HttpMethod.POST),
            Map.entry("/blog/v2/updateBlog", HttpMethod.POST),
            Map.entry("/crm/v2/addPayment", HttpMethod.POST),
            Map.entry("/crm/v2/create", HttpMethod.POST),
            Map.entry("/crm/v2/delete", HttpMethod.POST),
            Map.entry("/crm/v2/deletePayment", HttpMethod.POST),
            Map.entry("/crm/v2/divertCapital", HttpMethod.POST),
            Map.entry("/crm/v2/get", HttpMethod.GET),
            Map.entry("/crm/v2/getChanged", HttpMethod.GET),
            Map.entry("/crm/v2/getCustomFields", HttpMethod.GET),
            Map.entry("/crm/v2/getCustomForms", HttpMethod.GET),
            Map.entry("/crm/v2/getManagingCluePools", HttpMethod.GET),
            Map.entry("/crm/v2/getPayment", HttpMethod.POST),
            Map.entry("/crm/v2/rechargeCapital", HttpMethod.POST),
            Map.entry("/crm/v2/search", HttpMethod.GET),
            Map.entry("/crm/v2/searchPayment", HttpMethod.POST),
            Map.entry("/crm/v2/update", HttpMethod.POST),
            Map.entry("/crm/v2/updatePayment", HttpMethod.POST),
            Map.entry("/department/v2/create", HttpMethod.POST),
            Map.entry("/department/v2/findUpdateDepartment", HttpMethod.POST),
            Map.entry("/department/v2/get", HttpMethod.POST),
            Map.entry("/department/v2/list", HttpMethod.GET),
            Map.entry("/department/v2/update", HttpMethod.POST),
            Map.entry("/form/v2/back", HttpMethod.POST),
            Map.entry("/form/v2/classify", HttpMethod.GET),
            Map.entry("/form/v2/create", HttpMethod.POST),
            Map.entry("/form/v2/createDataReportByJson", HttpMethod.POST),
            Map.entry("/form/v2/delete", HttpMethod.POST),
            Map.entry("/form/v2/getDataInfoByIDAndParam", HttpMethod.POST),
            Map.entry("/form/v2/getFieldById", HttpMethod.GET),
            Map.entry("/form/v2/getFinfishData", HttpMethod.GET),
            Map.entry("/form/v2/getFormByCategoryId", HttpMethod.GET),
            Map.entry("/form/v2/getInfoByID", HttpMethod.GET),
            Map.entry("/form/v2/getInfoByIDAndParam", HttpMethod.GET),
            Map.entry("/form/v2/getTodoData", HttpMethod.GET),
            Map.entry("/form/v2/queryChangedForms", HttpMethod.GET),
            Map.entry("/form/v2/queryChangedFormsByType", HttpMethod.GET),
            Map.entry("/form/v2/queryChangedReportsByFormId", HttpMethod.GET),
            Map.entry("/form/v2/queryChangedReportsByType", HttpMethod.GET),
            Map.entry("/form/v2/queryDataReportById", HttpMethod.GET),
            Map.entry("/form/v2/update", HttpMethod.POST),
            Map.entry("/form/v3/createDataReportByIdVal", HttpMethod.POST),
            Map.entry("/form/v3/queryDataReportById", HttpMethod.GET),
            Map.entry("/grade/v2/list", HttpMethod.GET),
            Map.entry("/mainline/v2/create", HttpMethod.POST),
            Map.entry("/mainline/v2/delete", HttpMethod.POST),
            Map.entry("/mainline/v2/info", HttpMethod.GET),
            Map.entry("/mainline/v2/mineInfo", HttpMethod.POST),
            Map.entry("/mainline/v2/queryFormInfoByMainlineGroup", HttpMethod.GET),
            Map.entry("/mainline/v2/queryMainlineCategories", HttpMethod.GET),
            Map.entry("/mainline/v2/queryMainlineRelevances", HttpMethod.POST),
            Map.entry("/mainline/v2/queryMainlineTasks", HttpMethod.POST),
            Map.entry("/mainline/v2/queryMainlines", HttpMethod.POST),
            Map.entry("/mainline/v2/queryUpdateMainlines", HttpMethod.POST),
            Map.entry("/mainline/v2/update", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/deleteData", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/getAllData", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/getAllDataCount", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/getDataById", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/saveFormData", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/updateFormData", HttpMethod.POST),
            Map.entry("/papi/openapi/api/hrm/restful/syncDepartment", HttpMethod.POST),
            Map.entry("/papi/sso/oauth2.0/accessToken", HttpMethod.POST),
            Map.entry("/papi/sso/oauth2.0/authorize", HttpMethod.GET),
            Map.entry("/papi/sso/oauth2.0/profile", HttpMethod.POST),
            Map.entry("/position/v2/list", HttpMethod.GET),
            Map.entry("/room/v2/createRoom", HttpMethod.POST),
            Map.entry("/room/v2/queryEvents", HttpMethod.POST),
            Map.entry("/room/v2/queryRooms", HttpMethod.POST),
            Map.entry("/room/v2/softDeleteRoom", HttpMethod.POST),
            Map.entry("/room/v2/updateRoom", HttpMethod.POST),
            Map.entry("/task/v2/create", HttpMethod.POST),
            Map.entry("/task/v2/delete", HttpMethod.POST),
            Map.entry("/task/v2/deleteRealWorkingTimes", HttpMethod.POST),
            Map.entry("/task/v2/fillRealWorkingTimes", HttpMethod.POST),
            Map.entry("/task/v2/info", HttpMethod.GET),
            Map.entry("/task/v2/mineInfo", HttpMethod.POST),
            Map.entry("/task/v2/queryFormInfoByTaskType", HttpMethod.GET),
            Map.entry("/task/v2/queryRealWorkingTimes", HttpMethod.POST),
            Map.entry("/task/v2/queryTaskTypes", HttpMethod.GET),
            Map.entry("/task/v2/queryTasks", HttpMethod.POST),
            Map.entry("/task/v2/queryUpdateTasks", HttpMethod.POST),
            Map.entry("/task/v2/update", HttpMethod.POST),
            Map.entry("/user/v2/delete", HttpMethod.POST),
            Map.entry("/user/v2/updateUser", HttpMethod.POST),
            Map.entry("/user/v3/createUser", HttpMethod.POST),
            Map.entry("/user/v3/departmentUsers", HttpMethod.GET),
            Map.entry("/user/v3/findAllPermanentlyDeleteUsers", HttpMethod.GET),
            Map.entry("/user/v3/findAllUsers", HttpMethod.GET),
            Map.entry("/user/v3/findUpdateUser", HttpMethod.GET),
            Map.entry("/user/v3/findUser", HttpMethod.GET),
            Map.entry("/user/v3/findUserByWechatUserId", HttpMethod.GET),
            Map.entry("/user/v3/get", HttpMethod.GET),
            Map.entry("/user/v3/updateUser", HttpMethod.POST),
            Map.entry("/user/v4/createUser", HttpMethod.POST),
            Map.entry("/user/v4/queryUserInfoFields", HttpMethod.GET),
            Map.entry("/workflow/v2/approve", HttpMethod.POST),
            Map.entry("/workflow/v2/classify", HttpMethod.GET),
            Map.entry("/workflow/v2/create", HttpMethod.POST),
            Map.entry("/workflow/v2/destroy", HttpMethod.POST),
            Map.entry("/workflow/v2/getAllById", HttpMethod.GET),
            Map.entry("/workflow/v2/getFieldById", HttpMethod.GET),
            Map.entry("/workflow/v2/getFinfishData", HttpMethod.GET),
            Map.entry("/workflow/v2/getFormByCategoryId", HttpMethod.GET),
            Map.entry("/workflow/v2/getInfoByID", HttpMethod.GET),
            Map.entry("/workflow/v2/getTodoData", HttpMethod.GET),
            Map.entry("/workflow/v2/queryChangedFlowsAllType", HttpMethod.POST),
            Map.entry("/workflow/v2/queryChangedFlowsByType", HttpMethod.POST),
            Map.entry("/workflow/v2/queryChangedFormsAllType", HttpMethod.POST),
            Map.entry("/workflow/v2/queryChangedFormsByType", HttpMethod.POST),
            Map.entry("/workflow/v2/queryFlowFinishedByUsers", HttpMethod.POST),
            Map.entry("/workflow/v2/queryFlowInfoByFlowIds", HttpMethod.POST),
            Map.entry("/workflow/v2/queryFlowTodoByUsers", HttpMethod.POST),
            Map.entry("/workflow/v2/queryFormFieldByFormIds", HttpMethod.POST),
            Map.entry("/workflow/v2/queryStatCountAllType", HttpMethod.POST),
            Map.entry("/workflow/v2/queryStatCountByType", HttpMethod.POST),
            Map.entry("/workflow/v2/queryStatFlowByFormIds", HttpMethod.POST),
            Map.entry("/workflow/v2/queryStatFormDatasForFlow", HttpMethod.POST),
            Map.entry("/workflow/v2/update", HttpMethod.POST),
            Map.entry("/workflow/v3/approve", HttpMethod.POST),
            Map.entry("/workflow/v3/create", HttpMethod.POST),
            Map.entry("/workflow/v3/getAllById", HttpMethod.GET),
            Map.entry("/workreport/v2/createWorkreport", HttpMethod.POST),
            Map.entry("/workreport/v2/queryWorkreport", HttpMethod.POST),
            Map.entry("/workreport/v2/queryWorkreportSta", HttpMethod.POST),
            Map.entry("/workreport/v2/updateWorkreport", HttpMethod.POST)
    );

    private static final Map<String, String> QUERY_HINTS = Map.ofEntries(
            Map.entry("/api/attend/web/open/check", "access_token=%s&userid=%s"),
            Map.entry("/api/attend/web/open/getSignInData", "access_token=%s&userid=%s"),
            Map.entry("/api/attend/web/open/getSignOutData", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/document/v2/addDocumentLog", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/document/v2/checkEditLock", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/document/v2/create", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/document/v2/destory", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/document/v2/docCount", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/document/v2/folderDocList", "access_token=%s"),
            Map.entry("/api/doc/document/v2/info", "access_token=%s&id=%s&userid=%s"),
            Map.entry("/api/doc/document/v2/property", "access_token=%s&id=%s&userid=%s"),
            Map.entry("/api/doc/document/v2/saveDoc", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/document/v2/tabInfo", "access_token=%s"),
            Map.entry("/api/doc/documents/list/all", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/documents/list/getAllCount", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/documents/list/mine", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/folder/list", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/folder/tree/rootNodes", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/folder/tree/subNodes", "access_token=%s&userid=%s"),
            Map.entry("/api/doc/v2/attList", "access_token=%s&userid=%s"),
            Map.entry("/api/hrm/restful/disableDepartment", "access_token="),
            Map.entry("/api/hrm/restful/enableDepartment", "access_token="),
            Map.entry("/attend/v2/check", "access_token=%s&userid=%s")
    );

    private WeaverApiPaths() {}

    /** 判定路径所属前缀体系。 */
    public static PrefixKind prefixKindOf(String path)
    {
        if (path == null) { throw new IllegalArgumentException("path 不能为空"); }
        if (path.startsWith(PREFIX_SSO)) { return PrefixKind.SSO; }
        if (path.startsWith(PREFIX_OPENAPI)) { return PrefixKind.OPENAPI; }
        if (path.startsWith(PREFIX_API_RELATIVE)) { return PrefixKind.API_RELATIVE; }
        return PrefixKind.LEGACY;
    }

    /** 返回被剥离的查询参数提示；无查询串时返回空串。 */
    public static String queryHint(String path)
    {
        return QUERY_HINTS.getOrDefault(path, "");
    }

    /**
     * 目录层「E10 风格归一视图」：把相对 host 的路径补上 {@link #E10_HOST_PREFIX}，
     * 得到与台账 §1 写法一致的绝对路径形态；{@code /papi/} 开头的绝对路径原样返回。
     *
     * <p>依据台账 §0 由 Java SDK 示例反查的调用约定（{@code host = {baseUrl}/papi/openapi}，
     * 调用方以 {@code host + path} 拼接），等价于现有拼 URL 结果。
     * <b>这是展示/检索层的字符串归一，不是新造接口，也不代表 E10 官方提供该服务</b>；
     * E9 遗留路径的真实升级仍需对应 E10 接口文档。
     */
    public static String e10Absolute(String path)
    {
        if (path == null || !path.startsWith("/"))
        {
            throw new IllegalArgumentException("非法的路径: " + path);
        }
        if (path.startsWith("/papi/"))
        {
            return path;
        }
        return E10_HOST_PREFIX + path;
    }

    /** 该路径是否已有 E10 官方文档支撑（SSO/OpenAPI 绝对路径，或 L1–L4/F1/P1 六条相对路径）。 */
    public static boolean isE10Documented(String path)
    {
        PrefixKind kind = prefixKindOf(path);
        return kind == PrefixKind.SSO || kind == PrefixKind.OPENAPI
                || E10_DOCUMENTED_RELATIVE.contains(path);
    }

    /** 返回该路径固化的 HTTP method；未收录路径抛异常（不凭经验推断）。 */
    public static HttpMethod methodOf(String path)
    {
        if (path == null)
        {
            throw new IllegalArgumentException("路径未固化 HTTP method: null");
        }
        HttpMethod method = METHODS.get(path);
        if (method == null)
        {
            throw new IllegalArgumentException("路径未固化 HTTP method: " + path);
        }
        return method;
    }

    /** Architecture 类接口（3 条）。 */
    public static final class Architecture
    {
        private Architecture() {}

        public static final String LIST = "/api/architecture/v1/external/query/employee/list";
        public static final String LOG = "/api/architecture/v1/external/query/link/log";
        public static final String MEANING = "/api/architecture/v1/external/query/url/meaning";
    }

    /** Attend 类接口（20 条）。 */
    public static final class Attend
    {
        private Attend() {}

        public static final String CHECK = "/api/attend/web/open/check"; // query: access_token=%s&userid=%s
        public static final String GET_SIGN_IN_DATA = "/api/attend/web/open/getSignInData"; // query: access_token=%s&userid=%s
        public static final String GET_SIGN_OUT_DATA = "/api/attend/web/open/getSignOutData"; // query: access_token=%s&userid=%s
        public static final String GET_VACATION_BALANCE = "/api/attend/web/open/getVacationBalance";
        public static final String V2_CHECK = "/attend/v2/check"; // query: access_token=%s&userid=%s
        public static final String GET_ABSENCE = "/attend/v2/getAbsence";
        public static final String GET_ABSENTEEISM = "/attend/v2/getAbsenteeism";
        public static final String GET_APPEALS = "/attend/v2/getAppeals";
        public static final String GET_BUSINESS_TRIP = "/attend/v2/getBusinessTrip";
        public static final String GET_COLLECT = "/attend/v2/getCollect";
        public static final String GET_EARLY_OUT = "/attend/v2/getEarlyOut";
        public static final String GET_HOLIDAY = "/attend/v2/getHoliday";
        public static final String GET_HOLIDAY_WORK = "/attend/v2/getHolidayWork";
        public static final String GET_LATE = "/attend/v2/getLate";
        public static final String GET_LEAVE = "/attend/v2/getLeave";
        public static final String GET_OUT = "/attend/v2/getOut";
        public static final String GET_OVER_TIME = "/attend/v2/getOverTime";
        public static final String GET_PLAY_WORK = "/attend/v2/getPlayWork";
        public static final String GET_UNCHECKED = "/attend/v2/getUnchecked";
        public static final String GET_WORK_DAY = "/attend/v2/getWorkDay";
    }

    /** Basicserver 类接口（2 条）。 */
    public static final class Basicserver
    {
        private Basicserver() {}

        public static final String FIND_ACCOUNT = "/api/basicserver/v1/login/findAccount";
        public static final String CHECK_ACCOUNT = "/api/basicserver/v1/logincheck/checkAccount";
    }

    /** Blog 类接口（5 条）。 */
    public static final class Blog
    {
        private Blog() {}

        public static final String CREATE_BLOG = "/blog/v2/createBlog";
        public static final String QUERY_BLOG = "/blog/v2/queryBlog";
        public static final String QUERY_BLOG_STATISTIC = "/blog/v2/queryBlogStatistic";
        public static final String QUERY_DATE_BLOG = "/blog/v2/queryDateBlog";
        public static final String UPDATE_BLOG = "/blog/v2/updateBlog";
    }

    /** Calendar 类接口（9 条）。 */
    public static final class Calendar
    {
        private Calendar() {}

        public static final String BATCH_UPDATE_AGENDA = "/api/calendar/openapi/v1/batchUpdateAgenda";
        public static final String CREATE_AGENDA = "/api/calendar/openapi/v1/createAgenda";
        public static final String DELETE_BY_ID = "/api/calendar/openapi/v1/deleteById";
        public static final String QUERY_BY_ID = "/api/calendar/openapi/v1/queryById";
        public static final String QUERY_INDEX_AGENDA = "/api/calendar/openapi/v1/queryIndexAgenda";
        public static final String QUERY_SEARCH_AGENDA = "/api/calendar/openapi/v1/querySearchAgenda";
        public static final String QUERY_TYPES = "/api/calendar/openapi/v1/queryTypes";
        public static final String QUERY_URGENCY = "/api/calendar/openapi/v1/queryUrgency";
        public static final String UPDATE_BY_ID = "/api/calendar/openapi/v1/updateById";
    }

    /** Crm 类接口（17 条）。 */
    public static final class Crm
    {
        private Crm() {}

        public static final String EMPLOYEE_COMMENT = "/api/crm/v2/employeeComment";
        public static final String ADD_PAYMENT = "/crm/v2/addPayment";
        public static final String V2_CREATE = "/crm/v2/create";
        public static final String DELETE = "/crm/v2/delete";
        public static final String DELETE_PAYMENT = "/crm/v2/deletePayment";
        public static final String DIVERT_CAPITAL = "/crm/v2/divertCapital";
        public static final String GET = "/crm/v2/get";
        public static final String GET_CHANGED = "/crm/v2/getChanged";
        public static final String GET_CUSTOM_FIELDS = "/crm/v2/getCustomFields";
        public static final String GET_CUSTOM_FORMS = "/crm/v2/getCustomForms";
        public static final String GET_MANAGING_CLUE_POOLS = "/crm/v2/getManagingCluePools";
        public static final String GET_PAYMENT = "/crm/v2/getPayment";
        public static final String RECHARGE_CAPITAL = "/crm/v2/rechargeCapital";
        public static final String SEARCH = "/crm/v2/search";
        public static final String SEARCH_PAYMENT = "/crm/v2/searchPayment";
        public static final String V2_UPDATE = "/crm/v2/update";
        public static final String UPDATE_PAYMENT = "/crm/v2/updatePayment";
    }

    /** Department 类接口（5 条）。 */
    public static final class Department
    {
        private Department() {}

        public static final String DEPARTMENT_CREATE = "/department/v2/create";
        public static final String FIND_UPDATE_DEPARTMENT = "/department/v2/findUpdateDepartment";
        public static final String V2_GET = "/department/v2/get";
        public static final String V2_LIST = "/department/v2/list";
        public static final String DEPARTMENT_UPDATE = "/department/v2/update";
    }

    /** Doc 类接口（20 条）。 */
    public static final class Doc
    {
        private Doc() {}

        public static final String ADD_DOCUMENT_LOG = "/api/doc/document/v2/addDocumentLog"; // query: access_token=%s&userid=%s
        public static final String CHECK_EDIT_LOCK = "/api/doc/document/v2/checkEditLock"; // query: access_token=%s&userid=%s
        public static final String CREATE = "/api/doc/document/v2/create"; // query: access_token=%s&userid=%s
        public static final String DESTORY = "/api/doc/document/v2/destory"; // query: access_token=%s&userid=%s
        public static final String DOC_COUNT = "/api/doc/document/v2/docCount"; // query: access_token=%s&userid=%s
        public static final String FOLDER_DOC_LIST = "/api/doc/document/v2/folderDocList"; // query: access_token=%s
        public static final String INFO = "/api/doc/document/v2/info"; // query: access_token=%s&id=%s&userid=%s
        public static final String INVALIDATE = "/api/doc/document/v2/invalidate";
        public static final String LOGS = "/api/doc/document/v2/logs";
        public static final String PROPERTY = "/api/doc/document/v2/property"; // query: access_token=%s&id=%s&userid=%s
        public static final String SAVE_DOC = "/api/doc/document/v2/saveDoc"; // query: access_token=%s&userid=%s
        public static final String TAB_INFO = "/api/doc/document/v2/tabInfo"; // query: access_token=%s
        public static final String VERSIONS = "/api/doc/document/v2/versions";
        public static final String ALL = "/api/doc/documents/list/all"; // query: access_token=%s&userid=%s
        public static final String GET_ALL_COUNT = "/api/doc/documents/list/getAllCount"; // query: access_token=%s&userid=%s
        public static final String MINE = "/api/doc/documents/list/mine"; // query: access_token=%s&userid=%s
        public static final String FOLDER_LIST = "/api/doc/folder/list"; // query: access_token=%s&userid=%s
        public static final String ROOT_NODES = "/api/doc/folder/tree/rootNodes"; // query: access_token=%s&userid=%s
        public static final String SUB_NODES = "/api/doc/folder/tree/subNodes"; // query: access_token=%s&userid=%s
        public static final String S = "/api/doc/v2/attList"; // query: access_token=%s&userid=%s // 原字面量含路径内 %s 占位符，已剥离
    }

    /** Eb 类接口（5 条）。 */
    public static final class Eb
    {
        private Eb() {}

        public static final String BIND_USER = "/api/eb/open/hrm/v1/bindUser";
        public static final String GET_EMPLOYEE_ID_BY_THIRD_USER_ID = "/api/eb/open/hrm/v1/getEmployeeIdByThirdUserId";
        public static final String GET_THIRD_USER_BY_OA_EMPLOYEE_ID = "/api/eb/open/hrm/v1/getThirdUserByOaEmployeeId";
        public static final String UN_BIND_USER = "/api/eb/open/hrm/v1/unBindUser";
        public static final String GET_ACCESS_TOKEN = "/api/eb/open/thirdapi/v1/getAccessToken";
    }

    /** Ebuilder 类接口（14 条）。 */
    public static final class Ebuilder
    {
        private Ebuilder() {}

        public static final String GET_CONFIG = "/api/ebuilder/coms/common/getConfig";
        public static final String GET_DATA = "/api/ebuilder/coms/navmenu/getData";
        public static final String GET_DETAIL = "/api/ebuilder/form/dataset/v1/getDetail";
        public static final String GET_FIELDS = "/api/ebuilder/form/dataset/v1/getFields";
        public static final String GET_SEARCH_FILTERS = "/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters";
        public static final String GET_LIST = "/api/ebuilder/form/formcfg/list/permission/v1/getList";
        public static final String GET_LIST_DATAS = "/api/ebuilder/form/formcfg/list/v1/getListDatas";
        public static final String LIST_INIT = "/api/ebuilder/form/formcfg/list/v1/listInit";
        public static final String DELETE_DATA = "/papi/openapi/api/ebuilder/form/dataset/v2/deleteData";
        public static final String GET_ALL_DATA = "/papi/openapi/api/ebuilder/form/dataset/v2/getAllData";
        public static final String GET_ALL_DATA_COUNT = "/papi/openapi/api/ebuilder/form/dataset/v2/getAllDataCount";
        public static final String GET_DATA_BY_ID = "/papi/openapi/api/ebuilder/form/dataset/v2/getDataById";
        public static final String V2_SAVE_FORM_DATA = "/papi/openapi/api/ebuilder/form/dataset/v2/saveFormData";
        public static final String UPDATE_FORM_DATA = "/papi/openapi/api/ebuilder/form/dataset/v2/updateFormData";
    }

    /** File 类接口（6 条）。 */
    public static final class File
    {
        private File() {}

        public static final String DOWNLOAD = "/api/file/v2/common/download/";
        public static final String E9 = "/api/file/v2/common/download/e9";
        public static final String GET_FILE_VERSION = "/api/file/v2/common/file/getFileVersion";
        public static final String QUERY_FILE_INFO = "/api/file/v2/common/file/queryFileInfo";
        public static final String UPLOAD = "/api/file/v2/common/upload";
        public static final String BASE64 = "/api/file/v2/common/upload/base64";
    }

    /** Fna 类接口（2 条）。 */
    public static final class Fna
    {
        private Fna() {}

        public static final String GET_WORKFLOW_REQUEST = "/api/fna/workflow/core/paService/v1/getWorkflowRequest";
        public static final String SAVE_FORM_DATA = "/api/fna/workflow/core/paService/v1/saveFormData";
    }

    /** Form 类接口（20 条）。 */
    public static final class Form
    {
        private Form() {}

        public static final String BACK = "/form/v2/back";
        public static final String CLASSIFY = "/form/v2/classify";
        public static final String FORM_CREATE = "/form/v2/create";
        public static final String CREATE_DATA_REPORT_BY_JSON = "/form/v2/createDataReportByJson";
        public static final String V2_DELETE = "/form/v2/delete";
        public static final String GET_DATA_INFO_BY_IDAND_PARAM = "/form/v2/getDataInfoByIDAndParam";
        public static final String GET_FIELD_BY_ID = "/form/v2/getFieldById";
        public static final String GET_FINFISH_DATA = "/form/v2/getFinfishData";
        public static final String GET_FORM_BY_CATEGORY_ID = "/form/v2/getFormByCategoryId";
        public static final String GET_INFO_BY_ID = "/form/v2/getInfoByID";
        public static final String GET_INFO_BY_IDAND_PARAM = "/form/v2/getInfoByIDAndParam";
        public static final String GET_TODO_DATA = "/form/v2/getTodoData";
        public static final String QUERY_CHANGED_FORMS = "/form/v2/queryChangedForms";
        public static final String QUERY_CHANGED_FORMS_BY_TYPE = "/form/v2/queryChangedFormsByType";
        public static final String QUERY_CHANGED_REPORTS_BY_FORM_ID = "/form/v2/queryChangedReportsByFormId";
        public static final String QUERY_CHANGED_REPORTS_BY_TYPE = "/form/v2/queryChangedReportsByType";
        public static final String QUERY_DATA_REPORT_BY_ID = "/form/v2/queryDataReportById";
        public static final String FORM_UPDATE = "/form/v2/update";
        public static final String CREATE_DATA_REPORT_BY_ID_VAL = "/form/v3/createDataReportByIdVal";
        public static final String V3_QUERY_DATA_REPORT_BY_ID = "/form/v3/queryDataReportById";
    }

    /** Formdatareport 类接口（1 条）。 */
    public static final class Formdatareport
    {
        private Formdatareport() {}

        public static final String GET_FIELD_OPTION = "/api/formdatareport/v2/getFieldOption";
    }

    /** Grade 类接口（1 条）。 */
    public static final class Grade
    {
        private Grade() {}

        public static final String GRADE_LIST = "/grade/v2/list";
    }

    /** Hrm 类接口（5 条）。 */
    public static final class Hrm
    {
        private Hrm() {}

        public static final String DISABLE_DEPARTMENT = "/api/hrm/restful/disableDepartment"; // query: access_token=
        public static final String ENABLE_DEPARTMENT = "/api/hrm/restful/enableDepartment"; // query: access_token=
        public static final String QUERY_EMPLOYEE = "/api/hrm/restful/queryEmployee";
        public static final String REHIRE_EMPLOYEE = "/api/hrm/restful/rehireEmployee";
        public static final String SYNC_DEPARTMENT = "/papi/openapi/api/hrm/restful/syncDepartment";
    }

    /** Intiascore 类接口（1 条）。 */
    public static final class Intiascore
    {
        private Intiascore() {}

        public static final String DO_SYNC = "/api/intiascore/v1/doSync";
    }

    /** Mainline 类接口（11 条）。 */
    public static final class Mainline
    {
        private Mainline() {}

        public static final String MAINLINE_CREATE = "/mainline/v2/create";
        public static final String MAINLINE_DELETE = "/mainline/v2/delete";
        public static final String V2_INFO = "/mainline/v2/info";
        public static final String MINE_INFO = "/mainline/v2/mineInfo";
        public static final String QUERY_FORM_INFO_BY_MAINLINE_GROUP = "/mainline/v2/queryFormInfoByMainlineGroup";
        public static final String QUERY_MAINLINE_CATEGORIES = "/mainline/v2/queryMainlineCategories";
        public static final String QUERY_MAINLINE_RELEVANCES = "/mainline/v2/queryMainlineRelevances";
        public static final String QUERY_MAINLINE_TASKS = "/mainline/v2/queryMainlineTasks";
        public static final String QUERY_MAINLINES = "/mainline/v2/queryMainlines";
        public static final String QUERY_UPDATE_MAINLINES = "/mainline/v2/queryUpdateMainlines";
        public static final String MAINLINE_UPDATE = "/mainline/v2/update";
    }

    /** Mc 类接口（3 条）。 */
    public static final class Mc
    {
        private Mc() {}

        public static final String MARK_MSG = "/api/mc/msg/markMsg";
        public static final String SEND_MARKETING_SMS = "/api/mc/msg/sendMarketingSms";
        public static final String SEND_MSG = "/api/mc/msg/sendMsg";
    }

    /** Meeting 类接口（6 条）。 */
    public static final class Meeting
    {
        private Meeting() {}

        public static final String ADD_MEETING = "/api/meeting/meetingOpenApi/addMeeting";
        public static final String CANCEL_MEETING = "/api/meeting/meetingOpenApi/cancelMeeting";
        public static final String CHANGE_MEETING = "/api/meeting/meetingOpenApi/changeMeeting";
        public static final String GET_GATEWAY_NEW_MEETING_PORTAL = "/api/meeting/meetingOpenApi/getGatewayNewMeetingPortal";
        public static final String GET_MEETING_INFO_LIST = "/api/meeting/meetingOpenApi/getMeetingInfoList";
        public static final String MEETING_CHK_ROOM = "/api/meeting/meetingOpenApi/meetingChkRoom";
    }

    /** My 类接口（4 条）。 */
    public static final class My
    {
        private My() {}

        public static final String BATCH_ADD_WATCH = "/api/my/watch/batchAddWatch";
        public static final String BATCH_CANCEL_WATCH = "/api/my/watch/batchCancelWatch";
        public static final String QUERY_ALL_WATCH = "/api/my/watch/queryAllWatch";
        public static final String QUERY_WORK_WAIT_LIST = "/api/my/workWait/queryWorkWaitList";
    }

    /** Odoc 类接口（1 条）。 */
    public static final class Odoc
    {
        private Odoc() {}

        public static final String GET_CUSTOMLIST_DATA = "/api/odoc/list/getCustomlistData";
    }

    /** Placard 类接口（1 条）。 */
    public static final class Placard
    {
        private Placard() {}

        public static final String ALL_DATAS = "/api/placard/v1/allDatas";
    }

    /** Position 类接口（1 条）。 */
    public static final class Position
    {
        private Position() {}

        public static final String POSITION_LIST = "/position/v2/list";
    }

    /** Room 类接口（5 条）。 */
    public static final class Room
    {
        private Room() {}

        public static final String CREATE_ROOM = "/room/v2/createRoom";
        public static final String QUERY_EVENTS = "/room/v2/queryEvents";
        public static final String QUERY_ROOMS = "/room/v2/queryRooms";
        public static final String SOFT_DELETE_ROOM = "/room/v2/softDeleteRoom";
        public static final String UPDATE_ROOM = "/room/v2/updateRoom";
    }

    /** SsoOAuth2 类接口（3 条）。 */
    public static final class SsoOAuth2
    {
        private SsoOAuth2() {}

        public static final String ACCESS_TOKEN = "/papi/sso/oauth2.0/accessToken";
        public static final String AUTHORIZE = "/papi/sso/oauth2.0/authorize";
        public static final String PROFILE = "/papi/sso/oauth2.0/profile";
    }

    /** Task 类接口（15 条）。 */
    public static final class Task
    {
        private Task() {}

        public static final String V3_CREATE = "/api/task/v3/create";
        public static final String CHANGEABLE_LIST = "/api/task/v3/status/changeableList";
        public static final String UPDATE = "/api/task/v3/update";
        public static final String TASK_CREATE = "/task/v2/create";
        public static final String TASK_DELETE = "/task/v2/delete";
        public static final String DELETE_REAL_WORKING_TIMES = "/task/v2/deleteRealWorkingTimes";
        public static final String FILL_REAL_WORKING_TIMES = "/task/v2/fillRealWorkingTimes";
        public static final String TASK_INFO = "/task/v2/info";
        public static final String V2_MINE_INFO = "/task/v2/mineInfo";
        public static final String QUERY_FORM_INFO_BY_TASK_TYPE = "/task/v2/queryFormInfoByTaskType";
        public static final String QUERY_REAL_WORKING_TIMES = "/task/v2/queryRealWorkingTimes";
        public static final String QUERY_TASK_TYPES = "/task/v2/queryTaskTypes";
        public static final String QUERY_TASKS = "/task/v2/queryTasks";
        public static final String QUERY_UPDATE_TASKS = "/task/v2/queryUpdateTasks";
        public static final String TASK_UPDATE = "/task/v2/update";
    }

    /** User 类接口（13 条）。 */
    public static final class User
    {
        private User() {}

        public static final String USER_DELETE = "/user/v2/delete";
        public static final String UPDATE_USER = "/user/v2/updateUser";
        public static final String CREATE_USER = "/user/v3/createUser";
        public static final String DEPARTMENT_USERS = "/user/v3/departmentUsers";
        public static final String FIND_ALL_PERMANENTLY_DELETE_USERS = "/user/v3/findAllPermanentlyDeleteUsers";
        public static final String FIND_ALL_USERS = "/user/v3/findAllUsers";
        public static final String FIND_UPDATE_USER = "/user/v3/findUpdateUser";
        public static final String FIND_USER = "/user/v3/findUser";
        public static final String FIND_USER_BY_WECHAT_USER_ID = "/user/v3/findUserByWechatUserId";
        public static final String V3_GET = "/user/v3/get";
        public static final String V3_UPDATE_USER = "/user/v3/updateUser";
        public static final String V4_CREATE_USER = "/user/v4/createUser";
        public static final String QUERY_USER_INFO_FIELDS = "/user/v4/queryUserInfoFields";
    }

    /** Workflow 类接口（99 条）。 */
    public static final class Workflow
    {
        private Workflow() {}

        public static final String ADD_SIGN_OPERATOR = "/api/workflow/core/paService/v1/addSignOperator";
        public static final String AGREE_REJECT_APPLY = "/api/workflow/core/paService/v1/agreeRejectApply";
        public static final String BATCH_MANUAL_AGENT = "/api/workflow/core/paService/v1/batchManualAgent";
        public static final String CIRCULATE = "/api/workflow/core/paService/v1/circulate";
        public static final String CONSUL = "/api/workflow/core/paService/v1/consul";
        public static final String CONSUL_BACK = "/api/workflow/core/paService/v1/consulBack";
        public static final String CONSUL_OVER = "/api/workflow/core/paService/v1/consulOver";
        public static final String CONSUL_REPLY = "/api/workflow/core/paService/v1/consulReply";
        public static final String CONSUL_TURN_TODO = "/api/workflow/core/paService/v1/consulTurnTodo";
        public static final String DELETE_REQUEST = "/api/workflow/core/paService/v1/deleteRequest";
        public static final String DO_CIRCULATE_BACK = "/api/workflow/core/paService/v1/doCirculateBack";
        public static final String DO_CREATE_REQUEST = "/api/workflow/core/paService/v1/doCreateRequest";
        public static final String DO_FORCE_DRAW_BACK = "/api/workflow/core/paService/v1/doForceDrawBack";
        public static final String DO_FORCE_OVER = "/api/workflow/core/paService/v1/doForceOver";
        public static final String DO_FORWARD_BACK = "/api/workflow/core/paService/v1/doForwardBack";
        public static final String DO_INTERVENOR = "/api/workflow/core/paService/v1/doIntervenor";
        public static final String DO_TURN_TODO = "/api/workflow/core/paService/v1/doTurnTodo";
        public static final String DYNAMIC_CREATE_FREE_NODE = "/api/workflow/core/paService/v1/dynamicCreateFreeNode";
        public static final String FORWARD = "/api/workflow/core/paService/v1/forward";
        public static final String GET_CIRCULATE_BACK_LIST_DATA = "/api/workflow/core/paService/v1/getCirculateBackListData";
        public static final String GET_CONSUL_BACK_LIST = "/api/workflow/core/paService/v1/getConsulBackList";
        public static final String V1_GET_FIELD_OPTION = "/api/workflow/core/paService/v1/getFieldOption";
        public static final String GET_FORWARD_BACK_LIST_DATA = "/api/workflow/core/paService/v1/getForwardBackListData";
        public static final String GET_MAIN_REQUEST_BY_SUB_REQUEST_ID = "/api/workflow/core/paService/v1/getMainRequestBySubRequestId";
        public static final String GET_NODE_NOT_OPERATOR = "/api/workflow/core/paService/v1/getNodeNotOperator";
        public static final String GET_PARALLEL_REQUEST_BY_SUB_REQUEST_ID = "/api/workflow/core/paService/v1/getParallelRequestBySubRequestId";
        public static final String GET_REQUEST_FLOW_CHART = "/api/workflow/core/paService/v1/getRequestFlowChart";
        public static final String GET_REQUEST_INFO = "/api/workflow/core/paService/v1/getRequestInfo";
        public static final String GET_REQUEST_LOG = "/api/workflow/core/paService/v1/getRequestLog";
        public static final String GET_REQUEST_NEXT_OPERATOR = "/api/workflow/core/paService/v1/getRequestNextOperator";
        public static final String GET_REQUEST_OPERATOR_INFO = "/api/workflow/core/paService/v1/getRequestOperatorInfo";
        public static final String GET_REQUEST_STATUS = "/api/workflow/core/paService/v1/getRequestStatus";
        public static final String GET_SUB_REQUEST_BY_MAIN_REQUEST_ID = "/api/workflow/core/paService/v1/getSubRequestByMainRequestId";
        public static final String GET_SUB_REQUEST_SET_BY_WORKFLOW_ID = "/api/workflow/core/paService/v1/getSubRequestSetByWorkflowId";
        public static final String V1_GET_WORKFLOW_REQUEST = "/api/workflow/core/paService/v1/getWorkflowRequest";
        public static final String MANUAL_AGENT_REQUEST = "/api/workflow/core/paService/v1/manualAgentRequest";
        public static final String MANUAL_CC = "/api/workflow/core/paService/v1/manualCC";
        public static final String NEW_AGENT = "/api/workflow/core/paService/v1/newAgent";
        public static final String REFUSE_REJECT_APPLY = "/api/workflow/core/paService/v1/refuseRejectApply";
        public static final String REJECT_APPLY = "/api/workflow/core/paService/v1/rejectApply";
        public static final String REJECT_REQUEST = "/api/workflow/core/paService/v1/rejectRequest";
        public static final String REQUEST_SUPERVISE = "/api/workflow/core/paService/v1/requestSupervise";
        public static final String V1_SAVE_FORM_DATA = "/api/workflow/core/paService/v1/saveFormData";
        public static final String SAVE_REQUEST_LOG = "/api/workflow/core/paService/v1/saveRequestLog";
        public static final String SUBMIT_REQUEST = "/api/workflow/core/paService/v1/submitRequest";
        public static final String WITHDRAW_REQUEST = "/api/workflow/core/paService/v1/withdrawRequest";
        public static final String ADD_REQUEST_SHARE = "/api/workflow/list/paService/v1/addRequestShare";
        public static final String GET_ALL_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getAllWorkflowRequestCount";
        public static final String GET_ALL_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getAllWorkflowRequestList";
        public static final String GET_BE_REJECT_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getBeRejectWorkflowRequestCount";
        public static final String GET_BE_REJECT_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getBeRejectWorkflowRequestList";
        public static final String GET_CC_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getCcWorkflowRequestCount";
        public static final String GET_CC_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getCcWorkflowRequestList";
        public static final String GET_COMING_LIST_DATA = "/api/workflow/list/paService/v1/getComingListData";
        public static final String GET_CREATE_WORKFLOW_COUNT = "/api/workflow/list/paService/v1/getCreateWorkflowCount";
        public static final String GET_CREATE_WORKFLOW_LIST = "/api/workflow/list/paService/v1/getCreateWorkflowList";
        public static final String GET_CREATE_WORKFLOW_TYPE_LIST = "/api/workflow/list/paService/v1/getCreateWorkflowTypeList";
        public static final String GET_DOING_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getDoingWorkflowRequestCount";
        public static final String GET_DOING_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getDoingWorkflowRequestList";
        public static final String GET_FORWARD_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getForwardWorkflowRequestCount";
        public static final String GET_FORWARD_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getForwardWorkflowRequestList";
        public static final String GET_HANDLED_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getHandledWorkflowRequestCount";
        public static final String GET_HANDLED_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getHandledWorkflowRequestList";
        public static final String GET_MONITOR_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getMonitorWorkflowRequestCount";
        public static final String GET_MONITOR_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getMonitorWorkflowRequestList";
        public static final String GET_MY_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getMyWorkflowRequestCount";
        public static final String GET_MY_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getMyWorkflowRequestList";
        public static final String GET_PROCESSED_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getProcessedWorkflowRequestCount";
        public static final String GET_PROCESSED_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getProcessedWorkflowRequestList";
        public static final String GET_TO_BE_READ_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getToBeReadWorkflowRequestCount";
        public static final String GET_TO_BE_READ_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getToBeReadWorkflowRequestList";
        public static final String GET_TO_DO_WORKFLOW_REQUEST_COUNT = "/api/workflow/list/paService/v1/getToDoWorkflowRequestCount";
        public static final String GET_TO_DO_WORKFLOW_REQUEST_LIST = "/api/workflow/list/paService/v1/getToDoWorkflowRequestList";
        public static final String APPROVE = "/workflow/v2/approve";
        public static final String V2_CLASSIFY = "/workflow/v2/classify";
        public static final String WORKFLOW_CREATE = "/workflow/v2/create";
        public static final String DESTROY = "/workflow/v2/destroy";
        public static final String GET_ALL_BY_ID = "/workflow/v2/getAllById";
        public static final String V2_GET_FIELD_BY_ID = "/workflow/v2/getFieldById";
        public static final String V2_GET_FINFISH_DATA = "/workflow/v2/getFinfishData";
        public static final String V2_GET_FORM_BY_CATEGORY_ID = "/workflow/v2/getFormByCategoryId";
        public static final String V2_GET_INFO_BY_ID = "/workflow/v2/getInfoByID";
        public static final String V2_GET_TODO_DATA = "/workflow/v2/getTodoData";
        public static final String QUERY_CHANGED_FLOWS_ALL_TYPE = "/workflow/v2/queryChangedFlowsAllType";
        public static final String QUERY_CHANGED_FLOWS_BY_TYPE = "/workflow/v2/queryChangedFlowsByType";
        public static final String QUERY_CHANGED_FORMS_ALL_TYPE = "/workflow/v2/queryChangedFormsAllType";
        public static final String V2_QUERY_CHANGED_FORMS_BY_TYPE = "/workflow/v2/queryChangedFormsByType";
        public static final String QUERY_FLOW_FINISHED_BY_USERS = "/workflow/v2/queryFlowFinishedByUsers";
        public static final String QUERY_FLOW_INFO_BY_FLOW_IDS = "/workflow/v2/queryFlowInfoByFlowIds";
        public static final String QUERY_FLOW_TODO_BY_USERS = "/workflow/v2/queryFlowTodoByUsers";
        public static final String QUERY_FORM_FIELD_BY_FORM_IDS = "/workflow/v2/queryFormFieldByFormIds";
        public static final String QUERY_STAT_COUNT_ALL_TYPE = "/workflow/v2/queryStatCountAllType";
        public static final String QUERY_STAT_COUNT_BY_TYPE = "/workflow/v2/queryStatCountByType";
        public static final String QUERY_STAT_FLOW_BY_FORM_IDS = "/workflow/v2/queryStatFlowByFormIds";
        public static final String QUERY_STAT_FORM_DATAS_FOR_FLOW = "/workflow/v2/queryStatFormDatasForFlow";
        public static final String WORKFLOW_UPDATE = "/workflow/v2/update";
        public static final String V3_APPROVE = "/workflow/v3/approve";
        public static final String X_CREATE = "/workflow/v3/create";
        public static final String V3_GET_ALL_BY_ID = "/workflow/v3/getAllById";
    }

    /** Workreport 类接口（4 条）。 */
    public static final class Workreport
    {
        private Workreport() {}

        public static final String CREATE_WORKREPORT = "/workreport/v2/createWorkreport";
        public static final String QUERY_WORKREPORT = "/workreport/v2/queryWorkreport";
        public static final String QUERY_WORKREPORT_STA = "/workreport/v2/queryWorkreportSta";
        public static final String UPDATE_WORKREPORT = "/workreport/v2/updateWorkreport";
    }

}
