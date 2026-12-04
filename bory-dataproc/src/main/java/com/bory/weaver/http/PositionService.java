
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.position.PositionList;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class PositionService {
    public PositionList listPositionV2(String accessToken, Long posnid, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", accessToken);
        paramMap.put("posnid", posnid);
        String resJson = HttpUtils.sendGet(host + "/position/v2/list", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, PositionList.class);
    }
}

