/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.hutool.http.HttpRequest
 *  com.alibaba.fastjson.JSONObject
 */
package com.bory.weaver.http;


import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.ApiResult;
import com.bory.weaver.pojo.odoc.parms.OdocVo;
import com.bory.weaver.pojo.odoc.res.OdocDataVo;
import com.bory.weaver.util.HostUtil;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
@Service
public class OdocService {
    public ApiResult<OdocDataVo> getCustomlistData(OdocVo odocVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", odocVo.getAccessToken());
        paramMap.put("userid", odocVo.getUserid());
        paramMap.put("listId", odocVo.getListId());
        paramMap.put("tabId", odocVo.getTabId());
        paramMap.put("pageNum", odocVo.getPageNum());
        paramMap.put("pageSize", odocVo.getPageSize());
        String resJson = HttpUtils.sendPost(host + "/api/odoc/list/getCustomlistData", JSONObject.toJSONString(paramMap), headers);
        return this.transferResult(resJson);
    }

    public ApiResult<OdocDataVo> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        OdocDataVo data = (OdocDataVo)jsonObject.getObject("data", OdocDataVo.class);
        String code = (String)jsonObject.getObject("code", String.class);
        String msg = (String)jsonObject.getObject("msg", String.class);
        boolean status = (Boolean)jsonObject.getObject("status", Boolean.class);
        boolean fail = (Boolean)jsonObject.getObject("fail", Boolean.class);
        ApiResult<OdocDataVo> normalRes = new ApiResult<OdocDataVo>();
        normalRes.setData(data);
        normalRes.setCode(code);
        normalRes.setMsg(msg);
        normalRes.setStatus(status);
        normalRes.setFail(fail);
        return normalRes;
    }
}

