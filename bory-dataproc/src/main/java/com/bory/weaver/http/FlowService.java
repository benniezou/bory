package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.params.FlowVo;
import com.bory.weaver.pojo.flow.res.*;
import com.bory.weaver.pojo.flow.res.vo.FlowBasicInfoResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class FlowService {
    public FlowResultVo createFlowV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("id", flowVo.getId());
        paramMap.put("datamap", flowVo.getDatamap());
        paramMap.put("flowName", flowVo.getFlowName());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo createFlowV3(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("id", flowVo.getId());
        paramMap.put("datamap", flowVo.getDatamap());
        paramMap.put("flowName", flowVo.getFlowName());
        String resJson = HttpUtils.sendPost(host + "/workflow/v3/create", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo destroyFlowV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("id", flowVo.getId());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/destroy", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo updateFlowV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("id", flowVo.getId());
        paramMap.put("datamap", flowVo.getDatamap());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo approveFlowV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("id", flowVo.getId());
        paramMap.put("datamap", flowVo.getDatamap());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/approve", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo approveFlowV3(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("id", flowVo.getId());
        paramMap.put("datamap", flowVo.getDatamap());
        String resJson = HttpUtils.sendPost(host + "/workflow/v3/approve", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo classifyFlowV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s", flowVo.getAccessToken(), flowVo.getUserid());
        String resJson = HttpUtils.sendGet(host + "/workflow/v2/classify", param, headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo getFormByCategoryIdV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&categoryId=%s", flowVo.getAccessToken(), flowVo.getUserid(), flowVo.getCategoryId());
        String resJson = HttpUtils.sendGet(host + "/workflow/v2/getFormByCategoryId", param, headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo getFieldByIdV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&id=%s", flowVo.getAccessToken(), flowVo.getUserid(), flowVo.getId());
        String resJson = HttpUtils.sendGet(host + "/workflow/v2/getFieldById", param, headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo getInfoByIDV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&id=%s", flowVo.getAccessToken(), flowVo.getUserid(), flowVo.getId());
        String resJson = HttpUtils.sendGet(host + "/workflow/v2/getInfoByID", param, headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo getAllByIdV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&id=%s&pageNo=%s&pageSize=%s", flowVo.getAccessToken(), flowVo.getUserid(), flowVo.getId(), flowVo.getPageNo(), flowVo.getPageSize());
        String resJson = HttpUtils.sendGet(host + "/workflow/v2/getAllById", param, headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo getTodoDataV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&pageNo=%s&pageSize=%s", flowVo.getAccessToken(), flowVo.getUserid(), flowVo.getPageNo(), flowVo.getPageSize());
        String resJson = HttpUtils.sendGet(host + "/workflow/v2/getTodoData", param, headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo getFinfishDataV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&pageNo=%s&pageSize=%s", flowVo.getAccessToken(), flowVo.getUserid(), flowVo.getPageNo(), flowVo.getPageSize());
        String resJson = HttpUtils.sendGet(host + "/workflow/v2/getFinfishData", param, headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo queryStatFormDatasForFlowV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("formId", flowVo.getFormId());
        paramMap.put("param", flowVo.getParam());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryStatFormDatasForFlow", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowOperateResultVo queryChangedFormsByTypeV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("type", flowVo.getType());
        paramMap.put("datamap", flowVo.getDatamap());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryChangedFormsByType", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowOperateResultVo.class);
    }

    public FlowOperateResultVo queryChangedFormsAllTypeV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("datamap", flowVo.getDatamap());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryChangedFormsAllType", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowOperateResultVo.class);
    }

    public FlowResultVo queryChangedFlowsByTypeV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("formId", flowVo.getFormId());
        paramMap.put("type", flowVo.getType());
        paramMap.put("datamap", flowVo.getDatamap());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryChangedFlowsByType", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo queryChangedFlowsAllTypeV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("formId", flowVo.getFormId());
        paramMap.put("datamap", flowVo.getDatamap());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryChangedFlowsAllType", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo queryFormFieldByFormIdsV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("formIds", flowVo.getFormIds());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryFormFieldByFormIds", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo queryFlowInfoByFlowIdsV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("flowIds", flowVo.getFlowIds());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryFlowInfoByFlowIds", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo queryStatFlowByFormIdsV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("formIds", flowVo.getFormIds());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryStatFlowByFormIds", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo queryFlowTodoByUsersV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("userIds", flowVo.getUserIds());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryFlowTodoByUsers", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo queryFlowFinishedByUsersV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("userIds", flowVo.getUserIds());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryFlowFinishedByUsers", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo queryStatCountByTypeV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("formIds", flowVo.getFormIds());
        paramMap.put("type", flowVo.getType());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryStatCountByType", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo queryStatCountAllTypeV2(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("formIds", flowVo.getFormIds());
        String resJson = HttpUtils.sendPost(host + "/workflow/v2/queryStatCountAllType", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }


    public FlowRequestResultVo withdrawRequestV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("isremind", flowVo.getIsremind());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/withdrawRequest", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowRequestResultVo.class);
    }

    public FlowRequestResultVo rejectRequestV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("otherParams", flowVo.getOtherParams());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/rejectRequest", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowRequestResultVo.class);
    }

    public FlowResultVo getAllWorkflowRequestCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getAllWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowListResultVo getAllWorkflowRequestListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getAllWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowResultVo getToDoWorkflowRequestCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getToDoWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowListResultVo getToDoWorkflowRequestListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getToDoWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowResultVo getHandledWorkflowRequestCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getHandledWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowListResultVo getHandledWorkflowRequestListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getHandledWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowResultVo getMyWorkflowRequestCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getMyWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowListResultVo getMyWorkflowRequestListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getMyWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowResultVo getCreateWorkflowCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("wfpCode", flowVo.getWfpCode());
        paramMap.put("flowStatusList", flowVo.getFlowStatusList());
        paramMap.put("filterHide", flowVo.getFilterHide());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getCreateWorkflowCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public CreateWorkFlowListResultVo getCreateWorkflowListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("wfpCode", flowVo.getWfpCode());
        paramMap.put("flowStatusList", flowVo.getFlowStatusList());
        paramMap.put("filterHide", flowVo.getFilterHide());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getCreateWorkflowList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, CreateWorkFlowListResultVo.class);
    }

    public FlowRequestResultVo doCreateRequestV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestname", flowVo.getRequestname());
        paramMap.put("workflowId", flowVo.getWorkflowId());
        paramMap.put("requestlevel", flowVo.getRequestlevel());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("formData", flowVo.getFormData());
        paramMap.put("otherParams", flowVo.getOtherParams());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/doCreateRequest", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowRequestResultVo.class);
    }

    public FlowRequestResultVo submitRequestV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("formData", flowVo.getFormData());
        paramMap.put("otherParams", flowVo.getOtherParams());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/submitRequest", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowRequestResultVo.class);
    }

    public FlowResultVo deleteRequestV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("otherParams", flowVo.getOtherParams());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/deleteRequest", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo doForceDrawBackV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("otherParams", flowVo.getOtherParams());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/doForceDrawBack", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowResultVo doForceOverV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("otherParams", flowVo.getOtherParams());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/doForceOver", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowRequestResultVo doIntervenorV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("Intervenorid", flowVo.getIntervenorid());
        paramMap.put("submitNodeId", flowVo.getSubmitNodeId());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("SignType", flowVo.getSignType());
        paramMap.put("enableIntervenor", flowVo.getEnableIntervenor());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/doIntervenor", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowRequestResultVo.class);
    }

    public FlowResultVo saveRequestLogV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("remark", flowVo.getRemark());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/saveRequestLog", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowPathResultVo getRequestOperatorInfoV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("otherParams", flowVo.getOtherParams());
        String resJson = HttpUtils.sendGet(host + "/api/workflow/core/paService/v1/getRequestOperatorInfo", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowPathResultVo.class);
    }

    public FlowSignResultVo getRequestLogV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("otherParams", flowVo.getOtherParams());
        String resJson = HttpUtils.sendGet(host + "/api/workflow/core/paService/v1/getRequestLog", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowSignResultVo.class);
    }

    public WorkFlowRequestInfoResultVo getWorkflowRequestV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        String resJson = HttpUtils.sendGet(host + "/api/workflow/core/paService/v1/getWorkflowRequest", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, WorkFlowRequestInfoResultVo.class);
    }

    public WorkFlowRequestStatusResultVo getRequestStatusV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        String resJson = HttpUtils.sendGet(host + "/api/workflow/core/paService/v1/getRequestStatus", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, WorkFlowRequestStatusResultVo.class);
    }

    public RequestFlowChartResultVo getRequestFlowChartV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        String resJson = HttpUtils.sendGet(host + "/api/workflow/core/paService/v1/getRequestFlowChart", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, RequestFlowChartResultVo.class);
    }

    public FlowResultVo getToBeReadWorkflowRequestCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getToBeReadWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowListResultVo getToBeReadWorkflowRequestListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getToBeReadWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowResultVo getForwardWorkflowRequestCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getForwardWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowListResultVo getForwardWorkflowRequestListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getForwardWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowResultVo getDoingWorkflowRequestCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getDoingWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowListResultVo getDoingWorkflowRequestListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getDoingWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowResultVo getCcWorkflowRequestCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getCcWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowListResultVo getCcWorkflowRequestListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getCcWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowResultVo getBeRejectWorkflowRequestCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getBeRejectWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public FlowListResultVo getBeRejectWorkflowRequestListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getBeRejectWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowListResultVo getProcessedWorkflowRequestListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getProcessedWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowResultVo getProcessedWorkflowRequestCountV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getProcessedWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public WorkFlowNextOperatorResultVo getRequestNextOperatorV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        String resJson = HttpUtils.sendGet(host + "/api/workflow/core/paService/v1/getRequestNextOperator", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, WorkFlowNextOperatorResultVo.class);
    }

    public FlowResultVo getAllByIdV3(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("id", flowVo.getId());
        paramMap.put("param", flowVo.getParam());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        String resJson = HttpUtils.sendGet(host + "/workflow/v3/getAllById", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowResultVo.class);
    }

    public WorkflowTypeResultVo getCreateWorkflowTypeListV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("wfpCode", flowVo.getWfpCode());
        paramMap.put("flowStatusList", flowVo.getFlowStatusList());
        paramMap.put("filterHide", flowVo.getFilterHide());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getCreateWorkflowTypeList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, WorkflowTypeResultVo.class);
    }

    public FlowListResultVo getMonitorWorkflowRequestList(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getMonitorWorkflowRequestList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }

    public FlowMonitorCountResultVo getMonitorWorkflowRequestCount(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("pageNo", flowVo.getPageNo());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("condition", flowVo.getCondition());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getMonitorWorkflowRequestCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowMonitorCountResultVo.class);
    }

    public MessageResult dynamicCreateFreeNode(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("currentNodeId", flowVo.getCurrentNodeId());
        paramMap.put("workflowId", flowVo.getWorkflowId());
        paramMap.put("addSignAndSubmit", flowVo.isAddSignAndSubmit());
        paramMap.put("nextNodeEditPurview", flowVo.getNextNodeEditPurview());
        paramMap.put("isModifiable", flowVo.getIsModifiable());
        paramMap.put("nodeType", flowVo.getNodeType());
        paramMap.put("mergeType", flowVo.getMergeType());
        paramMap.put("mergeValue", flowVo.getMergeValue());
        paramMap.put("isParallel", flowVo.getIsParallel());
        paramMap.put("operatorIds", flowVo.getOperatorIds());
        paramMap.put("signType", flowVo.getSignType());
        paramMap.put("ccOperators", flowVo.getCcOperators());
        paramMap.put("ccSignType", flowVo.getCcSignType());
        paramMap.put("addFreeNodeData", flowVo.getAddFreeNodeData());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/dynamicCreateFreeNode", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult doTurnTodo(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("receiveOperators", flowVo.getFlowReceiveOperators());
        paramMap.put("otherParam", flowVo.getFlowOtherParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/doTurnTodo", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult requestSupervise(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("otherParam", flowVo.getFlowOtherParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/requestSupervise", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult manualAgentRequest(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("agentUserId", flowVo.getAgentUserId());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/manualAgentRequest", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult consul(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("receiveOperators", flowVo.getFlowReceiveOperators());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("otherParam", flowVo.getFlowOtherParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/consul", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult circulate(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("receiveOperators", flowVo.getFlowReceiveOperators());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("otherParam", flowVo.getFlowOtherParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/circulate", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult forward(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("receiveOperators", flowVo.getFlowReceiveOperators());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("otherParam", flowVo.getFlowOtherParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/forward", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult manualCC(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("receiveOperators", flowVo.getFlowReceiveOperators());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("otherParam", flowVo.getFlowOtherParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/manualCC", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult addSignOperator(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("receiveOperators", flowVo.getFlowReceiveOperators());
        paramMap.put("remark", flowVo.getRemark());
        paramMap.put("otherParam", flowVo.getFlowOtherParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/addSignOperator", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public FlowPageResultVo getForwardBackListData(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("current", flowVo.getCurrent());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/getForwardBackListData", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowPageResultVo.class);
    }

    public MessageResult doForwardBack(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("backParam", flowVo.getBackParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/doForwardBack", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public FlowPageResultVo getCirculateBackListData(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("current", flowVo.getCurrent());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/getCirculateBackListData", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowPageResultVo.class);
    }

    public MessageResult doCirculateBack(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("backParam", flowVo.getBackParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/doCirculateBack", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult rejectApply(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("remark", flowVo.getRemark());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/rejectApply", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult refuseRejectApply(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/refuseRejectApply", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult agreeRejectApply(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/agreeRejectApply", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult consulOver(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/consulOver", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public FlowPageResultVo getConsulBackList(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("current", flowVo.getCurrent());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/getConsulBackList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowPageResultVo.class);
    }

    public MessageResult consulBack(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("backConsulType", flowVo.getBackConsulType());
        paramMap.put("backConsulParam", flowVo.getBackConsulParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/consulBack", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult consulTurnTodo(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("receiveOperators", flowVo.getFlowReceiveOperators());
        paramMap.put("remark", flowVo.getRemark());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/consulTurnTodo", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult consulReply(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("remark", flowVo.getRemark());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/consulReply", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public FlowNodeOperatorResultVo getNodeNotOperator(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userId", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("userCurrentNodeId", flowVo.getUserCurrentNodeId());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/getNodeNotOperator", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowNodeOperatorResultVo.class);
    }

    public SubFlowListResultVo getSubRequestByMainRequestId(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userIdStr", flowVo.getUserIdStr());
        paramMap.put("mainRequestId", flowVo.getMainRequestId());
        paramMap.put("delete", flowVo.isDelete());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/getSubRequestByMainRequestId", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, SubFlowListResultVo.class);
    }

    public SubFlowResultVo getMainRequestBySubRequestId(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userIdStr", flowVo.getUserIdStr());
        paramMap.put("subRequestId", flowVo.getSubRequestId());
        paramMap.put("delete", flowVo.isDelete());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/getMainRequestBySubRequestId", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, SubFlowResultVo.class);
    }

    public SubFlowListResultVo getParallelRequestBySubRequestId(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userIdStr", flowVo.getUserIdStr());
        paramMap.put("subRequestId", flowVo.getSubRequestId());
        paramMap.put("delete", flowVo.isDelete());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/getParallelRequestBySubRequestId", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, SubFlowListResultVo.class);
    }

    public SubFlowListResultVo getSubRequestSetByWorkflowId(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userIdStr", flowVo.getUserIdStr());
        paramMap.put("workflowId", flowVo.getWorkflowId());
        paramMap.put("enable", flowVo.isEnable());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/getSubRequestSetByWorkflowId", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, SubFlowListResultVo.class);
    }

    public MessageResult saveFormData(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("workflowId", flowVo.getWorkflowId());
        paramMap.put("userCurrentNodeId", flowVo.getUserCurrentNodeId());
        paramMap.put("formData", flowVo.getFlowFormData());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/saveFormData", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public FlowPageResultVo getFieldOption(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("fieldId", flowVo.getFieldId());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("pageNo", flowVo.getPageNo());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/getFieldOption", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowPageResultVo.class);
    }

    public FlowBasicInfoResultVo getRequestInfo(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/getRequestInfo", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowBasicInfoResultVo.class);
    }

    public AddShareResultVo addRequestShare(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("addShareDto", flowVo.getAddShareDto());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/addRequestShare", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, AddShareResultVo.class);
    }

    public AgentResultVo newAgent(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("agentUserId", flowVo.getAgentUserId());
        paramMap.put("agentExplain", flowVo.getAgentExplain());
        paramMap.put("beginDateTime", flowVo.getBeginDateTime());
        paramMap.put("endDateTime", flowVo.getEndDateTime());
        paramMap.put("rangeType", flowVo.getRangeType());
        paramMap.put("rangeObjects", flowVo.getRangeObjects());
        paramMap.put("isAgentCreate", flowVo.getIsAgentCreate());
        paramMap.put("isAgentCreateSubWf", flowVo.getIsAgentCreateSubWf());
        paramMap.put("isAgentDeal", flowVo.getIsAgentDeal());
        paramMap.put("isAgentPendingWf", flowVo.getIsAgentPendingWf());
        paramMap.put("operateType", flowVo.getOperateType());
        paramMap.put("operateObjects", flowVo.getOperateObjects());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/newAgent", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, AgentResultVo.class);
    }

    public FlowPageResultVo batchManualAgent(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("agentUserId", flowVo.getAgentUserId());
        paramMap.put("requestIds", flowVo.getRequestIds());
        paramMap.put("remark", flowVo.getRemark());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/core/paService/v1/batchManualAgent", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowPageResultVo.class);
    }

    public FlowListResultVo getComingListData(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("pageSize", flowVo.getPageSize());
        paramMap.put("current", flowVo.getCurrent());
        paramMap.put("params", flowVo.getFlowParam());
        String resJson = HttpUtils.sendPostJson(host + "/api/workflow/list/paService/v1/getComingListData", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, FlowListResultVo.class);
    }
}