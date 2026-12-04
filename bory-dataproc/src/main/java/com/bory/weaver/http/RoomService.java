
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.ApiResult;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.room.params.RoomVo;
import com.bory.weaver.pojo.room.res.RoomResultVo;
import com.bory.weaver.pojo.room.res.vo.MeetingData;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RoomService {
    public RoomResultVo createRoomV2(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("userid", roomVo.getUserid());
        paramMap.put("name", roomVo.getName());
        paramMap.put("place", roomVo.getPlace());
        paramMap.put("galleryful", roomVo.getGalleryful());
        paramMap.put("projector", roomVo.isProjector());
        paramMap.put("remarks", roomVo.getRemarks());
        paramMap.put("locked", roomVo.isLocked());
        String resJson = HttpUtils.sendPost(host + "/room/v2/createRoom", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, RoomResultVo.class);
    }

    public RoomResultVo updateRoomV2(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("userid", roomVo.getUserid());
        paramMap.put("id", roomVo.getId());
        paramMap.put("propertyName", roomVo.getPropertyName());
        paramMap.put("propertyValue", roomVo.getPropertyValue());
        String resJson = HttpUtils.sendPost(host + "/room/v2/updateRoom", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, RoomResultVo.class);
    }

    public MessageResult softDeleteRoomV2(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("userid", roomVo.getUserid());
        paramMap.put("id", roomVo.getId());
        String resJson = HttpUtils.sendPost(host + "/room/v2/softDeleteRoom", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public RoomResultVo queryRoomsV2(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("userid", roomVo.getUserid());
        paramMap.put("id", roomVo.getId());
        paramMap.put("name", roomVo.getName());
        paramMap.put("place", roomVo.getPlace());
        paramMap.put("galleryful", roomVo.getGalleryful());
        paramMap.put("projector", roomVo.isProjector());
        paramMap.put("remarks", roomVo.getRemarks());
        paramMap.put("locked", roomVo.isLocked());
        String resJson = HttpUtils.sendPost(host + "/room/v2/queryRooms", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, RoomResultVo.class);
    }

    public RoomResultVo queryEventsV2(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("userid", roomVo.getUserid());
        paramMap.put("start", roomVo.getStart());
        paramMap.put("end", roomVo.getEnd());
        String resJson = HttpUtils.sendPost(host + "/room/v2/queryEvents", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, RoomResultVo.class);
    }

    public ApiResult<MeetingData> addMeeting(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("creator", roomVo.getCreator());
        paramMap.put("name", roomVo.getName());
        paramMap.put("beginDatetime", roomVo.getBeginDatetime());
        paramMap.put("endDatetime", roomVo.getEndDatetime());
        paramMap.put("caller", roomVo.getCaller());
        paramMap.put("contacter", roomVo.getContacter());
        paramMap.put("mtDesc", roomVo.getMtDesc());
        paramMap.put("hrmMembers", roomVo.getHrmMembers());
        paramMap.put("address", roomVo.getAddress());
        paramMap.put("customizeAddress", roomVo.getCustomizeAddress());
        paramMap.put("orgMembers", roomVo.getOrgMembers());
        paramMap.put("remindType", roomVo.getRemindType());
        paramMap.put("remindImmediately", roomVo.getRemindImmediately());
        paramMap.put("remindBeforeStart", roomVo.getRemindBeforeStart());
        paramMap.put("remindBeforeEnd", roomVo.getRemindBeforeEnd());
        paramMap.put("remindHoursBeforeStart", roomVo.getRemindHoursBeforeStart());
        paramMap.put("remindTimesBeforeStart", roomVo.getRemindTimesBeforeStart());
        paramMap.put("remindHoursBeforeEnd", roomVo.getRemindHoursBeforeEnd());
        paramMap.put("remindTimesBeforeEnd", roomVo.getRemindTimesBeforeEnd());
        String resJson = HttpUtils.sendPostJson(host + "/api/meeting/meetingOpenApi/addMeeting", JSONObject.toJSONString(paramMap), headers);
        return this.transferResult(resJson);
    }

    public ApiResult<List<MeetingData>> getGatewayNewMeetingPortal(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("userid", roomVo.getUserid());
        paramMap.put("selectUser", roomVo.getSelectUser());
        paramMap.put("current", roomVo.getCurrent());
        paramMap.put("pageSize", roomVo.getPageSize());
        String resJson = HttpUtils.sendPostJson(host + "/api/meeting/meetingOpenApi/getGatewayNewMeetingPortal", JSONObject.toJSONString(paramMap), headers);
        return this.transferMeetingResult(resJson);
    }

    public ApiResult<List<MeetingData>> getMeetingInfoList(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("userid", roomVo.getUserid());
        paramMap.put("name", roomVo.getName());
        paramMap.put("mtStatus", roomVo.getMtStatus());
        paramMap.put("beginDate", roomVo.getBeginDate());
        paramMap.put("endDate", roomVo.getEndDate());
        paramMap.put("current", roomVo.getCurrent());
        paramMap.put("pageSize", roomVo.getPageSize());
        String resJson = HttpUtils.sendPostJson(host + "/api/meeting/meetingOpenApi/getMeetingInfoList", JSONObject.toJSONString(paramMap), headers);
        return this.transferMeetingResult(resJson);
    }

    public ApiResult changeMeeting(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("id", roomVo.getId());
        paramMap.put("creator", roomVo.getCreator());
        paramMap.put("name", roomVo.getName());
        paramMap.put("beginDatetime", roomVo.getBeginDatetime());
        paramMap.put("endDatetime", roomVo.getEndDatetime());
        paramMap.put("caller", roomVo.getCaller());
        paramMap.put("contacter", roomVo.getContacter());
        paramMap.put("mtDesc", roomVo.getMtDesc());
        paramMap.put("hrmMembers", roomVo.getHrmMembers());
        paramMap.put("address", roomVo.getAddress());
        paramMap.put("customizeAddress", roomVo.getCustomizeAddress());
        paramMap.put("orgMembers", roomVo.getOrgMembers());
        paramMap.put("remindType", roomVo.getRemindType());
        paramMap.put("remindImmediately", roomVo.getRemindImmediately());
        paramMap.put("remindBeforeStart", roomVo.getRemindBeforeStart());
        paramMap.put("remindBeforeEnd", roomVo.getRemindBeforeEnd());
        paramMap.put("remindHoursBeforeStart", roomVo.getRemindHoursBeforeStart());
        paramMap.put("remindTimesBeforeStart", roomVo.getRemindTimesBeforeStart());
        paramMap.put("remindHoursBeforeEnd", roomVo.getRemindHoursBeforeEnd());
        paramMap.put("remindTimesBeforeEnd", roomVo.getRemindTimesBeforeEnd());
        String resJson = HttpUtils.sendPostJson(host + "/api/meeting/meetingOpenApi/changeMeeting", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, ApiResult.class);
    }

    public ApiResult cancelMeeting(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("id", roomVo.getId());
        paramMap.put("creator", roomVo.getCreator());
        String resJson = HttpUtils.sendPostJson(host + "/api/meeting/meetingOpenApi/cancelMeeting", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, ApiResult.class);
    }

    public ApiResult<MeetingData> meetingChkRoom(RoomVo roomVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", roomVo.getAccessToken());
        paramMap.put("mtId", roomVo.getMtId());
        paramMap.put("creator", roomVo.getCreator());
        paramMap.put("address", roomVo.getAddress());
        paramMap.put("beginDatetime", roomVo.getBeginDatetime());
        paramMap.put("endDatetime", roomVo.getEndDatetime());
        String resJson = HttpUtils.sendPostJson(host + "/api/meeting/meetingOpenApi/meetingChkRoom", JSONObject.toJSONString(paramMap), headers);
        return this.transferResult(resJson);
    }

    public ApiResult<MeetingData> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        MeetingData data = (MeetingData)jsonObject.getObject("data", MeetingData.class);
        String code = (String)jsonObject.getObject("code", String.class);
        String msg = (String)jsonObject.getObject("msg", String.class);
        boolean status = (Boolean)jsonObject.getObject("status", Boolean.class);
        boolean fail = (Boolean)jsonObject.getObject("fail", Boolean.class);
        ApiResult<MeetingData> normalRes = new ApiResult<MeetingData>();
        normalRes.setData(data);
        normalRes.setCode(code);
        normalRes.setMsg(msg);
        normalRes.setStatus(status);
        normalRes.setFail(fail);
        return normalRes;
    }

    public ApiResult<List<MeetingData>> transferMeetingResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        List data = jsonObject.getJSONArray("data").toJavaList(MeetingData.class);
        String code = (String)jsonObject.getObject("code", String.class);
        String msg = (String)jsonObject.getObject("msg", String.class);
        boolean status = (Boolean)jsonObject.getObject("status", Boolean.class);
        boolean fail = (Boolean)jsonObject.getObject("fail", Boolean.class);
        ApiResult<List<MeetingData>> normalRes = new ApiResult<List<MeetingData>>();
        normalRes.setData(data);
        normalRes.setCode(code);
        normalRes.setMsg(msg);
        normalRes.setStatus(status);
        normalRes.setFail(fail);
        return normalRes;
    }
}

