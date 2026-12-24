package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.crm.params.CrmVo;
import com.bory.weaver.pojo.crm.res.capital.CrmCapitalResultVo;
import com.bory.weaver.pojo.crm.res.capital.CrmCapitalSearchResultVo;
import com.bory.weaver.pojo.crm.res.capital.RechargeCapitalResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class CrmCapitalService {
    public NormalRes<CrmCapitalResultVo> createCrmCapitalV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getCapitalEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public MessageResult deleteCrmCapitalV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("id", crmVo.getId());
        String resJson = HttpUtils.sendPost(host + "/crm/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public NormalRes<CrmCapitalResultVo> updateCrmCapitalV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getCapitalEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmCapitalResultVo> getCrmCapitalV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&id=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), crmVo.getId());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/get", param, headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmCapitalSearchResultVo> searchCrmcapitalV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&query=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), JSONObject.toJSONString(crmVo.getQuery()));
        String resJson = HttpUtils.sendGet(host + "/crm/v2/search", param, headers);
        return this.transferSearchResult(resJson);
    }

    public RechargeCapitalResultVo rechargeCapitalV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getCapitalEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/rechargeCapital", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, RechargeCapitalResultVo.class);
    }

    public RechargeCapitalResultVo divertCapitalV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getCapitalEntity()));
        paramMap.put("capital", crmVo.getUserid());
        paramMap.put("capitalCustomer", crmVo.getUserid());
        paramMap.put("capitalAccount", crmVo.getUserid());
        paramMap.put("accountAmount", crmVo.getUserid());
        paramMap.put("accountOperTime", crmVo.getUserid());
        paramMap.put("accountDescription", crmVo.getUserid());
        String resJson = HttpUtils.sendPost(host + "/crm/v2/divertCapital", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, RechargeCapitalResultVo.class);
    }

    public NormalRes<CrmCapitalSearchResultVo> transferSearchResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject(resJson);
        CrmCapitalSearchResultVo data = jsonObject.getObject("data", CrmCapitalSearchResultVo.class);
        NormalResult message = jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmCapitalSearchResultVo> normalRes = new NormalRes<CrmCapitalSearchResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }

    public NormalRes<CrmCapitalResultVo> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject(resJson);
        CrmCapitalResultVo data = jsonObject.getObject("data", CrmCapitalResultVo.class);
        NormalResult message = jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmCapitalResultVo> normalRes = new NormalRes<CrmCapitalResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }
}

