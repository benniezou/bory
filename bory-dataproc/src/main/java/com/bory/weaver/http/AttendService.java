
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.attend.params.AttendCheckVo;
import com.bory.weaver.pojo.attend.params.AttendVo;
import com.bory.weaver.pojo.attend.res.AttendCheckResult;
import com.bory.weaver.pojo.attend.res.AttendResult;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class AttendService {
    public MessageResult checkV2(AttendCheckVo attendCheckVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("type", attendCheckVo.getType());
        paramMap.put("longitude", attendCheckVo.getLongitude());
        paramMap.put("latitude", attendCheckVo.getLatitude());
        paramMap.put("checkAddress", attendCheckVo.getCheckAddress());
        paramMap.put("wifiId", attendCheckVo.getWifiId());
        paramMap.put("wifiName", attendCheckVo.getWifiName());
        String resJson = HttpUtils.sendPostJson(host + String.format("/attend/v2/check?access_token=%s&userid=%s", attendCheckVo.getAccessToken(), attendCheckVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public AttendResult getAbsenteeismV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        paramMap.put("onlyNormal", attendVo.getOnlyNormal());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getAbsenteeism", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getAbsenceV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getAbsence", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getHolidayV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getHoliday", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getUncheckedV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        paramMap.put("onlyNormal", attendVo.getOnlyNormal());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getUnchecked", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getLateV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        paramMap.put("onlyNormal", attendVo.getOnlyNormal());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getLate", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getEarlyOutV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        paramMap.put("onlyNormal", attendVo.getOnlyNormal());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getEarlyOut", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getAppealsV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getAppeals", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getWorkDayV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getWorkDay", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getHolidayWorkV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getHolidayWork", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getPlayWorkV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getPlayWork", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getLeaveV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getLeave", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getBusinessTripV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getBusinessTrip", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getOutV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getOut", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getCollectV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getCollect", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getOverTimeV2(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userIds", attendVo.getUserIds());
        paramMap.put("startDate", attendVo.getStartDate());
        paramMap.put("endDate", attendVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/attend/v2/getOverTime", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getVacationBalance(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", attendVo.getAccessToken());
        paramMap.put("userid", attendVo.getUserid());
        String resJson = HttpUtils.sendPostJson(host + "/api/attend/web/open/getVacationBalance", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendCheckResult check(AttendCheckVo attendCheckVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("type", attendCheckVo.getType());
        paramMap.put("longitude", attendCheckVo.getLongitude());
        paramMap.put("latitude", attendCheckVo.getLatitude());
        paramMap.put("checkAddress", attendCheckVo.getCheckAddress());
        paramMap.put("wifiId", attendCheckVo.getWifiId());
        paramMap.put("wifiName", attendCheckVo.getWifiName());
        String resJson = HttpUtils.sendPostJson(host + String.format("/api/attend/web/open/check?access_token=%s&userid=%s", attendCheckVo.getAccessToken(), attendCheckVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendCheckResult.class);
    }

    public AttendResult getSignInData(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("beginDate", attendVo.getBeginDate());
        paramMap.put("endDate", attendVo.getEndDate());
        paramMap.put("empIds", attendVo.getEmpIds());
        String resJson = HttpUtils.sendPostJson(host + String.format("/api/attend/web/open/getSignInData?access_token=%s&userid=%s", attendVo.getAccessToken(), attendVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }

    public AttendResult getSignOutData(AttendVo attendVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("beginDate", attendVo.getBeginDate());
        paramMap.put("endDate", attendVo.getEndDate());
        paramMap.put("empIds", attendVo.getEmpIds());
        String resJson = HttpUtils.sendPostJson(host + String.format("/api/attend/web/open/getSignOutData?access_token=%s&userid=%s", attendVo.getAccessToken(), attendVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, AttendResult.class);
    }
}

