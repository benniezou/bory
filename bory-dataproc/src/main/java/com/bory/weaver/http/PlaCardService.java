
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.placard.params.PlaCardVo;
import com.bory.weaver.pojo.placard.res.PlaCardResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class PlaCardService {
    public PlaCardResultVo allDatas(PlaCardVo plaCardVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", plaCardVo.getAccessToken());
        paramMap.put("userid", plaCardVo.getUserid());
        paramMap.put("pageNo", plaCardVo.getPageNo());
        paramMap.put("datamap", plaCardVo.getDatamap());
        String resJson = HttpUtils.sendPostJson(host + "/api/placard/v1/allDatas", JSONObject.toJSONString(paramMap), headers);
        return (PlaCardResultVo)JSONObject.parseObject((String)resJson, PlaCardResultVo.class);
    }
}

