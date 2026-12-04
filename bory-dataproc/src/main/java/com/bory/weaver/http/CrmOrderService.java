
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.crm.params.CrmVo;
import com.bory.weaver.pojo.crm.res.order.*;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class CrmOrderService {
    public NormalRes<CrmOrderResultVo> createCrmOrderV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getOrderEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmOrderResultVo> updateCrmOrderV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getOrderEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public MessageResult deleteCrmOrderV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("id", crmVo.getId());
        String resJson = HttpUtils.sendPost(host + "/crm/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public NormalRes<CrmOrderResultVo> getCrmOrderV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&id=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), crmVo.getId());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/get", param, headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmOrderSearchResultVo> searchCrmOrderV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&query=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), JSONObject.toJSONString(crmVo.getQuery()));
        String resJson = HttpUtils.sendGet(host + "/crm/v2/search", param, headers);
        return this.transferSearchResult(resJson);
    }

    public CrmOrderFormResultVo getCustomFormsV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/getCustomForms", param, headers);
        return JSONObject.parseObject(resJson, CrmOrderFormResultVo.class);
    }

    public CrmOrderFieldResultVo getCustomFieldsV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&formId=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), crmVo.getFormId());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/getCustomFields", param, headers);
        return JSONObject.parseObject(resJson, CrmOrderFieldResultVo.class);
    }

    public NormalRes<CrmOrderSearchResultVo> getChangedV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&query=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), JSONObject.toJSONString(crmVo.getQuery()));
        String resJson = HttpUtils.sendGet(host + "/crm/v2/getChanged", param, headers);
        return this.transferSearchResult(resJson);
    }

    public CrmOrderPaymentResultVo addPaymentV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getPaymentEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/addPayment", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, CrmOrderPaymentResultVo.class);
    }

    public CrmOrderPaymentResultVo updatePaymentV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getPaymentEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/updatePayment", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, CrmOrderPaymentResultVo.class);
    }

    public MessageResult deletePaymentV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("id", crmVo.getId());
        String resJson = HttpUtils.sendPost(host + "/crm/v2/deletePayment", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public CrmOrderPaymentResultVo getPaymentV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("id", crmVo.getId());
        String resJson = HttpUtils.sendPost(host + "/crm/v2/getPayment", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, CrmOrderPaymentResultVo.class);
    }

    public NormalRes<CrmOrderPaymentSearchResultVo> searchPaymentV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("query", JSONObject.toJSONString(crmVo.getQuery()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/searchPayment", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferSearchPaymentResult(resJson);
    }

    public NormalRes<CrmOrderPaymentSearchResultVo> transferSearchPaymentResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        CrmOrderPaymentSearchResultVo data = (CrmOrderPaymentSearchResultVo)jsonObject.getObject("data", CrmOrderPaymentSearchResultVo.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmOrderPaymentSearchResultVo> normalRes = new NormalRes<CrmOrderPaymentSearchResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }

    public NormalRes<CrmOrderSearchResultVo> transferSearchResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        CrmOrderSearchResultVo data = (CrmOrderSearchResultVo)jsonObject.getObject("data", CrmOrderSearchResultVo.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmOrderSearchResultVo> normalRes = new NormalRes<CrmOrderSearchResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }

    public NormalRes<CrmOrderResultVo> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        CrmOrderResultVo data = (CrmOrderResultVo)jsonObject.getObject("data", CrmOrderResultVo.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmOrderResultVo> normalRes = new NormalRes<CrmOrderResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }
}

