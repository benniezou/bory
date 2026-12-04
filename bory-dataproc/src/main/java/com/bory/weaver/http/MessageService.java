
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.ApiResult;
import com.bory.weaver.pojo.message.params.MessageVo;
import com.bory.weaver.pojo.message.res.WatchResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class MessageService {
    public ApiResult<String> sendMsg(MessageVo messageVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", messageVo.getAccessToken());
        paramMap.put("text", messageVo.getText());
        paramMap.put("title", messageVo.getTitle());
        paramMap.put("sender", messageVo.getSender());
        paramMap.put("eventId", messageVo.getEventId());
        paramMap.put("moduleId", messageVo.getModuleId());
        paramMap.put("recivers", messageVo.getRecivers());
        paramMap.put("entity", messageVo.getEntity());
        String resJson = HttpUtils.sendPostJson(host + "/api/mc/msg/sendMsg", JSONObject.toJSONString(paramMap), headers);
        return this.transferResult(resJson);
    }

    public ApiResult<String> deleteMsg(MessageVo messageVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", messageVo.getAccessToken());
        paramMap.put("operator", messageVo.getOperator());
        paramMap.put("msgId", messageVo.getMsgId());
        String resJson = HttpUtils.sendPostJson(host + "/api/mc/msg/sendMsg", JSONObject.toJSONString(paramMap), headers);
        return this.transferResult(resJson);
    }

    public ApiResult<String> markMsg(MessageVo messageVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", messageVo.getAccessToken());
        paramMap.put("operator", messageVo.getOperator());
        paramMap.put("msgIds", messageVo.getMsgIds());
        paramMap.put("flag", messageVo.getFlag());
        paramMap.put("entityId", messageVo.getEntityId());
        String resJson = HttpUtils.sendPostJson(host + "/api/mc/msg/markMsg", JSONObject.toJSONString(paramMap), headers);
        return this.transferResult(resJson);
    }

    public ApiResult<WatchResultVo> queryAllWatch(MessageVo messageVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", messageVo.getAccessToken());
        paramMap.put("pageSize", messageVo.getPageSize());
        paramMap.put("pageNo", messageVo.getPageNo());
        paramMap.put("nodeId", messageVo.getNodeId());
        paramMap.put("s_time_tamp", messageVo.getS_time_tamp());
        paramMap.put("e_time_tamp", messageVo.getE_time_tamp());
        paramMap.put("modules", messageVo.getModules());
        paramMap.put("name", messageVo.getName());
        paramMap.put("orderType", messageVo.getOrderType());
        paramMap.put("creater", messageVo.getCreater());
        paramMap.put("importances", messageVo.getImportances());
        String resJson = HttpUtils.sendPostJson(host + "/api/my/watch/queryAllWatch", JSONObject.toJSONString(paramMap), headers);
        return this.transferWatchResult(resJson);
    }

    public ApiResult<WatchResultVo> queryWorkWaitList(MessageVo messageVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", messageVo.getAccessToken());
        paramMap.put("creator", messageVo.getCreator());
        paramMap.put("modules", messageVo.getModules());
        paramMap.put("statue", messageVo.getStatue());
        paramMap.put("joinType", messageVo.getJoinType());
        paramMap.put("orderType", messageVo.getOrderType());
        paramMap.put("name", messageVo.getName());
        paramMap.put("pageSize", messageVo.getPageSize());
        paramMap.put("pageNo", messageVo.getPageNo());
        paramMap.put("dealStatue", messageVo.getDealStatue());
        paramMap.put("templateId", messageVo.getTemplateId());
        paramMap.put("s_time", messageVo.getS_time());
        paramMap.put("e_time", messageVo.getE_time());
        String resJson = HttpUtils.sendPostJson(host + "/api/my/workWait/queryWorkWaitList", JSONObject.toJSONString(paramMap), headers);
        return this.transferWatchResult(resJson);
    }

    public ApiResult batchAddWatch(MessageVo messageVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", messageVo.getAccessToken());
        paramMap.put("entityIds", messageVo.getEntityIds());
        paramMap.put("module", messageVo.getModule());
        paramMap.put("userid", messageVo.getUserid());
        paramMap.put("watchNodeId", messageVo.getWatchNodeId());
        paramMap.put("title", messageVo.getTitle());
        paramMap.put("importance", messageVo.getImportance());
        String resJson = HttpUtils.sendPostJson(host + "/api/my/watch/batchAddWatch", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, ApiResult.class);
    }

    public ApiResult batchCancelWatch(MessageVo messageVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", messageVo.getAccessToken());
        paramMap.put("entityIds", messageVo.getEntityIds());
        paramMap.put("module", messageVo.getModule());
        paramMap.put("userid", messageVo.getUserid());
        String resJson = HttpUtils.sendPostJson(host + "/api/my/watch/batchCancelWatch", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, ApiResult.class);
    }

    public ApiResult<String> sendMarketingSms(MessageVo messageVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", messageVo.getAccessToken());
        paramMap.put("moduleId", messageVo.getModuleId());
        paramMap.put("eventId", messageVo.getEventId());
        paramMap.put("sender", messageVo.getSender());
        paramMap.put("dynamicParams", messageVo.getDynamicParams());
        paramMap.put("sysContent", messageVo.getSysContent());
        paramMap.put("phones", messageVo.getPhones());
        String resJson = HttpUtils.sendPostJson(host + "/api/mc/msg/sendMarketingSms", JSONObject.toJSONString(paramMap), headers);
        return this.transferResult(resJson);
    }

    public ApiResult<String> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        String data = (String)jsonObject.getObject("data", String.class);
        String code = (String)jsonObject.getObject("code", String.class);
        String msg = (String)jsonObject.getObject("msg", String.class);
        boolean status = (Boolean)jsonObject.getObject("status", Boolean.class);
        boolean fail = (Boolean)jsonObject.getObject("fail", Boolean.class);
        ApiResult<String> normalRes = new ApiResult<String>();
        normalRes.setData(data);
        normalRes.setCode(code);
        normalRes.setMsg(msg);
        normalRes.setStatus(status);
        normalRes.setFail(fail);
        return normalRes;
    }

    public ApiResult<WatchResultVo> transferWatchResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        WatchResultVo data = (WatchResultVo)jsonObject.getObject("data", WatchResultVo.class);
        String code = (String)jsonObject.getObject("code", String.class);
        String msg = (String)jsonObject.getObject("msg", String.class);
        boolean status = (Boolean)jsonObject.getObject("status", Boolean.class);
        boolean fail = (Boolean)jsonObject.getObject("fail", Boolean.class);
        ApiResult<WatchResultVo> normalRes = new ApiResult<WatchResultVo>();
        normalRes.setData(data);
        normalRes.setCode(code);
        normalRes.setMsg(msg);
        normalRes.setStatus(status);
        normalRes.setFail(fail);
        return normalRes;
    }
}

