
package com.bory.weaver.http;

import com.bory.common.json.BoryJson;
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
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters", BoryJson.wire().toJson(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "获取查询过滤项").toJavaObject(EbTableResultVo.class);
    }

    public EbTableResultVo listInit(EbTableVo tableVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", tableVo.getAccessToken());
        paramMap.put("userid", tableVo.getUserid());
        paramMap.put("listId", tableVo.getListId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/formcfg/list/v1/listInit", BoryJson.wire().toJson(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "初始化列表").toJavaObject(EbTableResultVo.class);
    }

    public EbTableResultVo getListPermission(EbTableVo tableVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", tableVo.getAccessToken());
        paramMap.put("userid", tableVo.getUserid());
        paramMap.put("listId", tableVo.getListId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/formcfg/list/permission/v1/getList", BoryJson.wire().toJson(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "获取列表权限").toJavaObject(EbTableResultVo.class);
    }

    public EbTableResultVo getListDatas(EbTableVo tableVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", tableVo.getAccessToken());
        paramMap.put("userid", tableVo.getUserid());
        paramMap.put("listId", tableVo.getListId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/formcfg/list/v1/getListDatas", BoryJson.wire().toJson(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "获取列表数据").toJavaObject(EbTableResultVo.class);
    }
}

