
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.crm.params.CrmVo;
import com.bory.weaver.pojo.crm.res.production.CrmProductionFieldResultVo;
import com.bory.weaver.pojo.crm.res.production.CrmProductionFormResultVo;
import com.bory.weaver.pojo.crm.res.production.CrmProductionResultVo;
import com.bory.weaver.pojo.crm.res.production.CrmProductionSearchResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class CrmProductionService {
    public NormalRes<CrmProductionResultVo> createCrmProdV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getProductionEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmProductionResultVo> updateCrmProdV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getProductionEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public MessageResult deleteCrmProdV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("id", crmVo.getId());
        String resJson = HttpUtils.sendPost(host + "/crm/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public NormalRes<CrmProductionResultVo> getCrmProdV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&id=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), crmVo.getId());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/get", param, headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmProductionSearchResultVo> searchCrmOrderV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&query=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), JSONObject.toJSONString(crmVo.getQuery()));
        String resJson = HttpUtils.sendGet(host + "/crm/v2/search", param, headers);
        return this.transferSearchResult(resJson);
    }

    public CrmProductionFormResultVo getCustomFormsV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/getCustomForms", param, headers);
        return JSONObject.parseObject(resJson, CrmProductionFormResultVo.class);
    }

    public CrmProductionFieldResultVo getCustomFieldsV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&formId=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), crmVo.getFormId());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/getCustomFields", param, headers);
        return JSONObject.parseObject(resJson, CrmProductionFieldResultVo.class);
    }

    public NormalRes<CrmProductionSearchResultVo> transferSearchResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject(resJson);
        CrmProductionSearchResultVo data = jsonObject.getObject("data", CrmProductionSearchResultVo.class);
        NormalResult message = jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmProductionSearchResultVo> normalRes = new NormalRes<CrmProductionSearchResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }

    public NormalRes<CrmProductionResultVo> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject(resJson);
        CrmProductionResultVo data = jsonObject.getObject("data", CrmProductionResultVo.class);
        NormalResult message = jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmProductionResultVo> normalRes = new NormalRes<CrmProductionResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }
}

