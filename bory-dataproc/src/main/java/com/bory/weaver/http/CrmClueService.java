package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.crm.params.CrmVo;
import com.bory.weaver.pojo.crm.res.clue.CrmClueResultVo;
import com.bory.weaver.pojo.crm.res.clue.CrmClueSearchResultVo;
import com.bory.weaver.pojo.crm.res.clue.CrmMangeClueResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class CrmClueService {
    public NormalRes<CrmClueResultVo> createCrmClueV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getClueEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public MessageResult deleteCrmClueV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("id", crmVo.getId());
        String resJson = HttpUtils.sendPost(host + "/crm/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public NormalRes<CrmClueResultVo> getCrmClueV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&id=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), crmVo.getId());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/get", param, headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmClueSearchResultVo> searchCrmClueV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&query=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), JSONObject.toJSONString(crmVo.getQuery()));
        String resJson = HttpUtils.sendGet(host + "/crm/v2/search", param, headers);
        return this.transferSearchResult(resJson);
    }

    public CrmMangeClueResultVo getManagingCluePoolsV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s", crmVo.getAccessToken(), crmVo.getUserid());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/getManagingCluePools", param, headers);
        return JSONObject.parseObject(resJson, CrmMangeClueResultVo.class);
    }

    public  NormalRes<CrmClueSearchResultVo> transferSearchResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject(resJson);
        CrmClueSearchResultVo data = jsonObject.getObject("data", CrmClueSearchResultVo.class);
        NormalResult message = jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmClueSearchResultVo> normalRes = new NormalRes<CrmClueSearchResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }

    public  NormalRes<CrmClueResultVo> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject(resJson);
        CrmClueResultVo data = jsonObject.getObject("data", CrmClueResultVo.class);
        NormalResult message = jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmClueResultVo> normalRes = new NormalRes<CrmClueResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }
}

