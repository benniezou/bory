
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.basicserver.params.BasicVo;
import com.bory.weaver.pojo.basicserver.res.BasicResultVo;
import com.bory.weaver.util.HostUtil;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class BasicService {
    public BasicResultVo checkAccount(BasicVo basicVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", basicVo.getAccessToken());
        paramMap.put("param1", basicVo.getParam1());
        paramMap.put("param2", basicVo.getParam2());
        String resJson = HttpUtils.sendPostJson(host + "/api/basicserver/v1/logincheck/checkAccount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, BasicResultVo.class);
    }

    public BasicResultVo findAccount(BasicVo basicVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", basicVo.getAccessToken());
        paramMap.put("userid", basicVo.getUserid());
        String resJson = HttpUtils.sendPostJson(host + "/api/basicserver/v1/login/findAccount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, BasicResultVo.class);
    }
}

