package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.crm.params.CrmVo;
import com.bory.weaver.pojo.crm.res.sale.CrmSaleResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class CrmSaleService {
    public CrmSaleResultVo createCrmSaleV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getSaleEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, CrmSaleResultVo.class);
    }

    public CrmSaleResultVo updateCrmSaleV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getSaleEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, CrmSaleResultVo.class);
    }

    public MessageResult deleteCrmSaleV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("id", crmVo.getId());
        String resJson = HttpUtils.sendPost(host + "/crm/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public CrmSaleResultVo getCrmSaleV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&id=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), crmVo.getId());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/get", param, headers);
        return JSONObject.parseObject(resJson, CrmSaleResultVo.class);
    }
}

