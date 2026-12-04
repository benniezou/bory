
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.ApiResult;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.task.params.TaskVo;
import com.bory.weaver.pojo.task.res.TaskResultVo;
import com.bory.weaver.pojo.task.res.vo.BatchOpResultVo;
import com.bory.weaver.pojo.task.res.vo.BatchResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class TaskService {
    public TaskResultVo createTaskV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("userid", taskVo.getUserid());
        paramMap.put("name", taskVo.getName());
        paramMap.put("content", taskVo.getContent());
        paramMap.put("group", taskVo.getGroup());
        paramMap.put("commonFormData", taskVo.getCommonFormData());
        paramMap.put("formId", taskVo.getFormId());
        paramMap.put("taskTypeFormData", taskVo.getTaskTypeFormData());
        paramMap.put("parentId", taskVo.getParentId());
        String resJson = HttpUtils.sendPost(host + "/task/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, TaskResultVo.class);
    }

    public MessageResult deleteTaskV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("userid", taskVo.getUserid());
        paramMap.put("id", taskVo.getId());
        paramMap.put("deleteType", taskVo.getDeleteType());
        String resJson = HttpUtils.sendPost(host + "/task/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult updateTaskV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("userid", taskVo.getUserid());
        paramMap.put("id", taskVo.getId());
        paramMap.put("propertyName", taskVo.getPropertyName());
        paramMap.put("propertyValue", taskVo.getPropertyValue());
        String resJson = HttpUtils.sendPost(host + "/task/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public TaskResultVo queryTaskInfoV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("id", taskVo.getId());
        paramMap.put("containsSub", taskVo.isContainsSub());
        String resJson = HttpUtils.sendGet(host + "/task/v2/info", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, TaskResultVo.class);
    }

    public TaskResultVo queryTasksV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("beginDateStr", taskVo.getBeginDateStr());
        paramMap.put("endDateStr", taskVo.getEndDateStr());
        String resJson = HttpUtils.sendPost(host + "/task/v2/queryTasks", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, TaskResultVo.class);
    }

    public TaskResultVo queryMineInfoV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("userid", taskVo.getUserid());
        paramMap.put("type", taskVo.getType());
        paramMap.put("queryParams", taskVo.getQueryParams());
        String resJson = HttpUtils.sendPost(host + "/task/v2/mineInfo", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, TaskResultVo.class);
    }

    public TaskResultVo queryTaskTypesV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", taskVo.getAccessToken());
        String resJson = HttpUtils.sendGet(host + "/task/v2/queryTaskTypes", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, TaskResultVo.class);
    }

    public TaskResultVo queryFormInfoByTaskTypeV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("taskTypeId", taskVo.getTaskTypeId());
        String resJson = HttpUtils.sendGet(host + "/task/v2/queryFormInfoByTaskType", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, TaskResultVo.class);
    }

    public TaskResultVo queryUpdateTasksV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("startTime", taskVo.getStartTime());
        paramMap.put("endTime", taskVo.getEndTime());
        String resJson = HttpUtils.sendPost(host + "/task/v2/queryUpdateTasks", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, TaskResultVo.class);
    }

    public TaskResultVo queryRealWorkingTimesV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("startTime", taskVo.getStartTime());
        paramMap.put("endTime", taskVo.getEndTime());
        paramMap.put("dateType", taskVo.getDateType());
        paramMap.put("bmFollowParent", taskVo.getBmFollowParent());
        paramMap.put("workingTimeDate", taskVo.getWorkingTimeDate());
        paramMap.put("taskId", taskVo.getTaskId());
        paramMap.put("userId", taskVo.getUserId());
        String resJson = HttpUtils.sendPost(host + "/task/v2/queryRealWorkingTimes", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, TaskResultVo.class);
    }

    public TaskResultVo fillRealWorkingTimesV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("fillRecords", JSONObject.toJSONString(taskVo.getFillRecords()));
        String resJson = HttpUtils.sendPost(host + "/task/v2/fillRealWorkingTimes", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, TaskResultVo.class);
    }

    public TaskResultVo updateRealWorkingTimesV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("userId", taskVo.getUserId());
        paramMap.put("fillRecords", JSONObject.toJSONString(taskVo.getFillRecords()));
        String resJson = HttpUtils.sendPost(host + "/task/v2/fillRealWorkingTimes", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, TaskResultVo.class);
    }

    public MessageResult deleteRealWorkingTimesV2(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("userId", taskVo.getUserId());
        paramMap.put("fillRecordIds", JSONObject.toJSONString(taskVo.getFillRecordIds()));
        String resJson = HttpUtils.sendPost(host + "/task/v2/deleteRealWorkingTimes", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public ApiResult<BatchResultVo> createTaskV3(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("userid", taskVo.getUserid());
        paramMap.put("propertyDataList", taskVo.getPropertyDataList());
        String resJson = HttpUtils.sendPostJson(host + "/api/task/v3/create", JSON.toJSONString(paramMap), headers);
        return this.transferResult(resJson);
    }

    public ApiResult<BatchOpResultVo> updateTaskV3(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("userid", taskVo.getUserid());
        paramMap.put("propertyDataList", taskVo.getPropertyDataList());
        String resJson = HttpUtils.sendPostJson(host + "/api/task/v3/update", JSON.toJSONString(paramMap), headers);
        return this.transferListResult(resJson);
    }

    public ApiResult<BatchOpResultVo> changeableListV3(TaskVo taskVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", taskVo.getAccessToken());
        paramMap.put("userid", taskVo.getUserid());
        paramMap.put("propertyDataList", taskVo.getPropertyDataList());
        paramMap.put("id", taskVo.getId());
        String resJson = HttpUtils.sendPostJson(host + "/api/task/v3/status/changeableList", JSON.toJSONString(paramMap), headers);
        return this.transferListResult(resJson);
    }

    public ApiResult<BatchResultVo> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        BatchResultVo data = (BatchResultVo)jsonObject.getObject("data", BatchResultVo.class);
        String code = (String)jsonObject.getObject("code", String.class);
        String msg = (String)jsonObject.getObject("msg", String.class);
        boolean status = (Boolean)jsonObject.getObject("status", Boolean.class);
        boolean fail = (Boolean)jsonObject.getObject("fail", Boolean.class);
        ApiResult<BatchResultVo> normalRes = new ApiResult<BatchResultVo>();
        normalRes.setData(data);
        normalRes.setCode(code);
        normalRes.setMsg(msg);
        normalRes.setStatus(status);
        normalRes.setFail(fail);
        return normalRes;
    }

    public ApiResult<BatchOpResultVo> transferListResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        BatchOpResultVo data = (BatchOpResultVo)jsonObject.getObject("data", BatchOpResultVo.class);
        String code = (String)jsonObject.getObject("code", String.class);
        String msg = (String)jsonObject.getObject("msg", String.class);
        boolean status = (Boolean)jsonObject.getObject("status", Boolean.class);
        boolean fail = (Boolean)jsonObject.getObject("fail", Boolean.class);
        ApiResult<BatchOpResultVo> normalRes = new ApiResult<BatchOpResultVo>();
        normalRes.setData(data);
        normalRes.setCode(code);
        normalRes.setMsg(msg);
        normalRes.setStatus(status);
        normalRes.setFail(fail);
        return normalRes;
    }
}

