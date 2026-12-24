
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.crm.params.CrmVo;
import com.bory.weaver.pojo.crm.res.customer.CrmCustomerResultVo;
import com.bory.weaver.pojo.crm.res.customer.CrmCustomerSearchResultVo;
import com.bory.weaver.util.HostUtil;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
@Service
public class CrmCustomerService {
    public NormalRes<CrmCustomerResultVo> createCrmCustomerV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getCustomerEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public MessageResult deleteCrmCustomerV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("id", crmVo.getId());
        String resJson = HttpUtils.sendPost(host + "/crm/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public NormalRes<CrmCustomerResultVo> updateCrmCustomerV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getCustomerEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmCustomerResultVo> getCrmCustomerV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&id=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), crmVo.getId());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/get", param, headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmCustomerSearchResultVo> searchCrmCustomerV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&query=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), JSONObject.toJSONString(crmVo.getQuery()));
        String resJson = HttpUtils.sendGet(host + "/crm/v2/search", param, headers);
        return this.transferSearchResult(resJson);
    }

    public NormalRes<CrmCustomerResultVo> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        CrmCustomerResultVo data = (CrmCustomerResultVo)jsonObject.getObject("data", CrmCustomerResultVo.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmCustomerResultVo> normalRes = new NormalRes<CrmCustomerResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }

    public NormalRes<CrmCustomerSearchResultVo> transferSearchResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        CrmCustomerSearchResultVo data = (CrmCustomerSearchResultVo)jsonObject.getObject("data", CrmCustomerSearchResultVo.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmCustomerSearchResultVo> normalRes = new NormalRes<CrmCustomerSearchResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }
}

