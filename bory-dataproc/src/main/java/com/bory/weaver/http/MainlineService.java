
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.mainline.params.MainlineVo;
import com.bory.weaver.pojo.mainline.res.MainlineResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class MainlineService {
    public MainlineResultVo createMainlineV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", mainlineVo.getAccessToken());
        paramMap.put("userid", mainlineVo.getUserid());
        paramMap.put("name", mainlineVo.getName());
        paramMap.put("description", mainlineVo.getDescription());
        paramMap.put("startTime", mainlineVo.getStartTime());
        paramMap.put("endTime", mainlineVo.getEndTime());
        paramMap.put("commonFormData", mainlineVo.getCommonFormData());
        paramMap.put("formId", mainlineVo.getFormId());
        paramMap.put("mainlineGroupFormData", mainlineVo.getMainlineGroupFormData());
        String resJson = HttpUtils.sendPost(host + "/mainline/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MainlineResultVo.class);
    }

    public MessageResult deleteMainlineV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", mainlineVo.getAccessToken());
        paramMap.put("userid", mainlineVo.getUserid());
        paramMap.put("id", mainlineVo.getId());
        String resJson = HttpUtils.sendPost(host + "/mainline/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult updateMainlineV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", mainlineVo.getAccessToken());
        paramMap.put("userid", mainlineVo.getUserid());
        paramMap.put("id", mainlineVo.getId());
        paramMap.put("propertyName", mainlineVo.getPropertyName());
        paramMap.put("propertyValue", mainlineVo.getPropertyValue());
        String resJson = HttpUtils.sendPost(host + "/mainline/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MainlineResultVo getMainlineInfoV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", mainlineVo.getAccessToken());
        paramMap.put("id", mainlineVo.getId());
        String resJson = HttpUtils.sendGet(host + "/mainline/v2/info", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MainlineResultVo.class);
    }

    public MainlineResultVo queryMainlinesV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", mainlineVo.getAccessToken());
        paramMap.put("beginDateStr", mainlineVo.getBeginDateStr());
        paramMap.put("endDateStr", mainlineVo.getEndDateStr());
        String resJson = HttpUtils.sendPost(host + "/mainline/v2/queryMainlines", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MainlineResultVo.class);
    }

    public MainlineResultVo queryMineInfoV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", mainlineVo.getAccessToken());
        paramMap.put("userid", mainlineVo.getUserid());
        String resJson = HttpUtils.sendPost(host + "/mainline/v2/mineInfo", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MainlineResultVo.class);
    }

    public MainlineResultVo queryMainlineTasksV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", mainlineVo.getAccessToken());
        paramMap.put("id", mainlineVo.getId());
        paramMap.put("containFinished", mainlineVo.isContainFinished());
        String resJson = HttpUtils.sendPost(host + "/mainline/v2/queryMainlineTasks", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MainlineResultVo.class);
    }

    public MainlineResultVo queryMainlineRelevancesV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", mainlineVo.getAccessToken());
        paramMap.put("id", mainlineVo.getId());
        paramMap.put("linkModule", mainlineVo.getLinkModule());
        String resJson = HttpUtils.sendPost(host + "/mainline/v2/queryMainlineRelevances", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MainlineResultVo.class);
    }

    public MainlineResultVo queryMainlineCategoriesV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = "access_token=" + mainlineVo.getAccessToken();
        String resJson = HttpUtils.sendGet(host + "/mainline/v2/queryMainlineCategories", param, headers);
        return JSONObject.parseObject(resJson, MainlineResultVo.class);
    }

    public MainlineResultVo queryFormInfoByMainlineGroupV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", mainlineVo.getAccessToken());
        paramMap.put("groupId", mainlineVo.getGroupId());
        String resJson = HttpUtils.sendGet(host + "/mainline/v2/queryFormInfoByMainlineGroup", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MainlineResultVo.class);
    }

    public MainlineResultVo queryUpdateMainlinesV2(MainlineVo mainlineVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", mainlineVo.getAccessToken());
        paramMap.put("startTime", mainlineVo.getStartTime());
        paramMap.put("endTime", mainlineVo.getEndTime());
        String resJson = HttpUtils.sendPost(host + "/mainline/v2/queryUpdateMainlines", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MainlineResultVo.class);
    }
}

