
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.auth.params.AccessTokenParam;
import com.bory.weaver.pojo.auth.params.CodeParam;
import com.bory.weaver.pojo.auth.res.AccessToken;
import com.bory.weaver.pojo.auth.res.Code;
import com.bory.weaver.util.HostUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    public Code getAuthCode(CodeParam code, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        log.info("getAuthCode: {}", host);
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("corpid", code.getCorpId());
        paramMap.put("response_type", code.getResponseType());
        paramMap.put("state", code.getState());
        String resJson = HttpUtils.sendGet(host + "/oauth2/authorize", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, Code.class);
    }

    public AccessToken getAuthAccessToken(AccessTokenParam tokenParam, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("app_key", tokenParam.getAppKey());
        paramMap.put("app_secret", tokenParam.getAppSecret());
        paramMap.put("grant_type", tokenParam.getGrantType());
        paramMap.put("code", tokenParam.getCode());
        String resJson = HttpUtils.sendPost(host + "/oauth2/access_token", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, AccessToken.class);
    }

    public AccessToken refreshAccessToken(AccessTokenParam tokenParam, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("grant_type", tokenParam.getGrantType());
        paramMap.put("refresh_token", tokenParam.getRefreshToken());
        String resJson = HttpUtils.sendPostJson(host + "/oauth2/refresh_token", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, AccessToken.class);
    }
}

