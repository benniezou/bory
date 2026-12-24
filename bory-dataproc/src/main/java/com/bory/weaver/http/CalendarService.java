
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.calendar.params.CalendarRequestVo;
import com.bory.weaver.pojo.calendar.res.*;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class CalendarService {
    public AgendaResultVo queryIndexAgenda(CalendarRequestVo calendarRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", calendarRequestVo.getAccessToken());
        paramMap.put("employeeIds", calendarRequestVo.getEmployeeIds());
        paramMap.put("deptIds", calendarRequestVo.getDeptIds());
        paramMap.put("start", calendarRequestVo.getStart());
        paramMap.put("end", calendarRequestVo.getEnd());
        paramMap.put("simpleEmployee", calendarRequestVo.getSimpleEmployee());
        String resJson = HttpUtils.sendPostJson(host + "/api/calendar/openapi/v1/queryIndexAgenda", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, AgendaResultVo.class);
    }

    public TypeResultVo queryTypes(CalendarRequestVo calendarRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", calendarRequestVo.getAccessToken());
        String resJson = HttpUtils.sendPostJson(host + "/api/calendar/openapi/v1/queryTypes", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, TypeResultVo.class);
    }

    public UrgencyResultVo queryUrgency(CalendarRequestVo calendarRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", calendarRequestVo.getAccessToken());
        String resJson = HttpUtils.sendPostJson(host + "/api/calendar/openapi/v1/queryUrgency", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, UrgencyResultVo.class);
    }

    public CreateCalendarResultVo createAgenda(CalendarRequestVo calendarRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", calendarRequestVo.getAccessToken());
        paramMap.put("name", calendarRequestVo.getName());
        paramMap.put("creator", calendarRequestVo.getCreator());
        paramMap.put("manager", calendarRequestVo.getManager());
        paramMap.put("startDate", calendarRequestVo.getStartDate());
        paramMap.put("endDate", calendarRequestVo.getEndDate());
        paramMap.put("content", calendarRequestVo.getContent());
        paramMap.put("calendarType", calendarRequestVo.getCalendarType());
        paramMap.put("priority", calendarRequestVo.getPriority());
        paramMap.put("secret", calendarRequestVo.getSecret());
        paramMap.put("allDay", calendarRequestVo.isAllDay());
        paramMap.put("permissionEntry", calendarRequestVo.getPermissionEntry());
        paramMap.put("receiptSwitch", calendarRequestVo.getReceiptSwitch());
        paramMap.put("signType", calendarRequestVo.getSignType());
        paramMap.put("signConfig", calendarRequestVo.getSignConfig());
        paramMap.put("placeType", calendarRequestVo.getPlaceType());
        String resJson = HttpUtils.sendPostJson(host + "/api/calendar/openapi/v1/createAgenda", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, CreateCalendarResultVo.class);
    }

    public MessageResult deleteById(CalendarRequestVo calendarRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", calendarRequestVo.getAccessToken());
        paramMap.put("id", calendarRequestVo.getId());
        paramMap.put("userId", calendarRequestVo.getUserId());
        String resJson = HttpUtils.sendPostJson(host + "/api/calendar/openapi/v1/deleteById", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public AgendaQueryResultVo queryById(CalendarRequestVo calendarRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", calendarRequestVo.getAccessToken());
        paramMap.put("id", calendarRequestVo.getId());
        paramMap.put("userId", calendarRequestVo.getUserId());
        String resJson = HttpUtils.sendPostJson(host + "/api/calendar/openapi/v1/queryById", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, AgendaQueryResultVo.class);
    }

    public CalendarResultVo querySearchAgenda(CalendarRequestVo calendarRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", calendarRequestVo.getAccessToken());
        paramMap.put("userId", calendarRequestVo.getUserId());
        paramMap.put("tenantKey", calendarRequestVo.getTenantKey());
        paramMap.put("name", calendarRequestVo.getName());
        paramMap.put("beginDate", calendarRequestVo.getBeginDate());
        paramMap.put("endDate", calendarRequestVo.getEndDate());
        paramMap.put("calendarStatus", calendarRequestVo.getCalendarStatus());
        paramMap.put("page", calendarRequestVo.getPage());
        paramMap.put("pageSize", calendarRequestVo.getPageSize());
        String resJson = HttpUtils.sendPostJson(host + "/api/calendar/openapi/v1/querySearchAgenda", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, CalendarResultVo.class);
    }

    public MessageResult updateById(CalendarRequestVo calendarRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", calendarRequestVo.getAccessToken());
        paramMap.put("userId", calendarRequestVo.getUserId());
        paramMap.put("id", calendarRequestVo.getId());
        paramMap.put("propertyName", calendarRequestVo.getPropertyName());
        paramMap.put("propertyValue", calendarRequestVo.getPropertyValue());
        String resJson = HttpUtils.sendPostJson(host + "/api/calendar/openapi/v1/updateById", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult batchUpdateAgenda(CalendarRequestVo calendarRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", calendarRequestVo.getAccessToken());
        paramMap.put("userId", calendarRequestVo.getUserId());
        paramMap.put("id", calendarRequestVo.getId());
        paramMap.put("keyValMap", calendarRequestVo.getKeyValMap());
        String resJson = HttpUtils.sendPostJson(host + "/api/calendar/openapi/v1/batchUpdateAgenda", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }
}

