
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.eb.params.table.EbTableVo;
import com.bory.weaver.pojo.eb.res.table.EbTableResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class EbTableService {
    public EbTableResultVo getSearchFilters(EbTableVo tableVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", tableVo.getAccessToken());
        paramMap.put("userid", tableVo.getUserid());
        paramMap.put("listId", tableVo.getListId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, EbTableResultVo.class);
    }

    public EbTableResultVo listInit(EbTableVo tableVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", tableVo.getAccessToken());
        paramMap.put("userid", tableVo.getUserid());
        paramMap.put("listId", tableVo.getListId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/formcfg/list/v1/listInit", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, EbTableResultVo.class);
    }

    public EbTableResultVo getListPermission(EbTableVo tableVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", tableVo.getAccessToken());
        paramMap.put("userid", tableVo.getUserid());
        paramMap.put("listId", tableVo.getListId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/formcfg/list/permission/v1/getList", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, EbTableResultVo.class);
    }

    public EbTableResultVo getListDatas(EbTableVo tableVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", tableVo.getAccessToken());
        paramMap.put("userid", tableVo.getUserid());
        paramMap.put("listId", tableVo.getListId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/formcfg/list/v1/getListDatas", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, EbTableResultVo.class);
    }
}

