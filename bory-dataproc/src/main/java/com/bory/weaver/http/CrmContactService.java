
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.crm.params.CrmVo;
import com.bory.weaver.pojo.crm.params.contact.comment.CrmCommentVo;
import com.bory.weaver.pojo.crm.res.contact.CrmContactResultVo;
import com.bory.weaver.pojo.crm.res.contact.CrmContactSearchResultVo;
import com.bory.weaver.pojo.crm.res.contact.comment.CrmEmployeeCommentResultVo;
import com.bory.weaver.util.HostUtil;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class CrmContactService {
    public CrmEmployeeCommentResultVo employeeComment(CrmCommentVo crmCommentVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmCommentVo.getAccessToken());
        paramMap.put("userid", crmCommentVo.getUserid());
        paramMap.put("modules", crmCommentVo.getModules());
        paramMap.put("permissionType", crmCommentVo.getPermissionType());
        paramMap.put("pageNo", crmCommentVo.getPageNo());
        paramMap.put("pageSize", crmCommentVo.getPageSize());
        paramMap.put("commentFilter", JSONObject.toJSONString(crmCommentVo.getCommentFilter()));
        String resJson = HttpUtils.sendPost(host + "/api/crm/v2/employeeComment", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, CrmEmployeeCommentResultVo.class);
    }

    public NormalRes<CrmContactResultVo> createCrmContactV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public MessageResult deleteCrmV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("id", crmVo.getId());
        String resJson = HttpUtils.sendPost(host + "/crm/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public NormalRes<CrmContactResultVo> updateCrmV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", crmVo.getAccessToken());
        paramMap.put("userid", crmVo.getUserid());
        paramMap.put("module", crmVo.getModule());
        paramMap.put("entity", JSONObject.toJSONString(crmVo.getEntity()));
        String resJson = HttpUtils.sendPost(host + "/crm/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmContactResultVo> getCrmV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&id=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), crmVo.getId());
        String resJson = HttpUtils.sendGet(host + "/crm/v2/get", param, headers);
        return this.transferResult(resJson);
    }

    public NormalRes<CrmContactSearchResultVo> searchCrmV2(CrmVo crmVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&userid=%s&module=%s&query=%s", crmVo.getAccessToken(), crmVo.getUserid(), crmVo.getModule(), JSONObject.toJSONString(crmVo.getQuery()));
        String resJson = HttpUtils.sendGet(host + "/crm/v2/search", param, headers);
        return this.transferSearchResult(resJson);
    }

    public NormalRes<CrmContactSearchResultVo> transferSearchResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject(resJson);
        CrmContactSearchResultVo data = jsonObject.getObject("data", CrmContactSearchResultVo.class);
        NormalResult message = jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmContactSearchResultVo> normalRes = new NormalRes<CrmContactSearchResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }

    public NormalRes<CrmContactResultVo> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject(resJson);
        CrmContactResultVo data = jsonObject.getObject("data", CrmContactResultVo.class);
        NormalResult message = jsonObject.getObject("message", NormalResult.class);
        NormalRes<CrmContactResultVo> normalRes = new NormalRes<CrmContactResultVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }
}

