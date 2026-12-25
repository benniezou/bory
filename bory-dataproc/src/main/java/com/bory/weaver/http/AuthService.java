package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.auth.params.AccessTokenParam;
import com.bory.weaver.pojo.auth.params.CodeParam;
import com.bory.weaver.pojo.auth.res.AccessToken;
import com.bory.weaver.util.HostUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * E10 统一认证中心 OAuth2.0 客户端。
 *
 * <p>接口地址与参数对齐 E10 官方文档「业务系统通过 OAuth2 接入 E10」：
 * GET /papi/sso/oauth2.0/authorize、POST /papi/sso/oauth2.0/accessToken、
 * POST /papi/sso/oauth2.0/profile。授权码由浏览器完成登录后回调 redirect_uri 携带，
 * 服务端不直接请求 authorize 地址。</p>
 */
@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** 请求用户授权接口地址（浏览器 302 跳转） */
    public static final String AUTHORIZE_PATH = "/papi/sso/oauth2.0/authorize";
    /** 获取授权 Token 接口地址 */
    public static final String ACCESS_TOKEN_PATH = "/papi/sso/oauth2.0/accessToken";
    /** 获取用户信息接口地址 */
    public static final String PROFILE_PATH = "/papi/sso/oauth2.0/profile";

    /** 生成 E10 OAuth2 授权跳转地址，由浏览器访问完成 E10 登录与授权 */
    public String buildAuthorizeUrl(CodeParam code, String host) {
        String baseUrl = HostUtil.beforeRequestCheckHeaders(host, null, null);
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("response_type", code.getResponseType());
        paramMap.put("client_id", code.getClientId());
        paramMap.put("redirect_uri", code.getRedirectUri());
        return baseUrl + AUTHORIZE_PATH + "?" + HttpUtils.buildUrlParams(paramMap);
    }

    /** 从 OAuth2 授权回调地址中提取一次性授权码 code */
    public String parseAuthCode(String callbackUrl) {
        if (StringUtils.isBlank(callbackUrl)) {
            return null;
        }
        try {
            URI uri = new URI(callbackUrl);
            String rawQuery = uri.getRawQuery();
            if (StringUtils.isBlank(rawQuery)) {
                return null;
            }
            for (String pair : rawQuery.split("&")) {
                int eq = pair.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = decode(pair.substring(0, eq));
                if ("code".equals(key)) {
                    return decode(pair.substring(eq + 1));
                }
            }
        } catch (URISyntaxException e) {
            log.warn("解析 E10 OAuth2 回调地址失败：{}", e.getMessage(), e);
        }
        return null;
    }

    /** 用授权码换取 E10 访问令牌 */
    public AccessToken getAuthAccessToken(AccessTokenParam tokenParam, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("grant_type", tokenParam.getGrantType());
        paramMap.put("client_id", tokenParam.getClientId());
        paramMap.put("client_secret", tokenParam.getClientSecret());
        paramMap.put("code", tokenParam.getCode());
        paramMap.put("redirect_uri", tokenParam.getRedirectUri());
        String resJson = HttpUtils.sendPost(
                host + ACCESS_TOKEN_PATH + "?" + HttpUtils.buildUrlParams(paramMap), "", headers);
        return E10JsonParser.parseE10Json(resJson, "获取 E10 访问令牌").toJavaObject(AccessToken.class);
    }

    /** 使用访问令牌获取 E10 当前登录用户信息 */
    public JSONObject getProfile(String accessToken, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", accessToken);
        String resJson = HttpUtils.sendPost(
                host + PROFILE_PATH + "?" + HttpUtils.buildUrlParams(paramMap), "", headers);
        return E10JsonParser.parseE10Json(resJson, "获取 E10 用户信息");
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("UTF-8 不可用", e);
        }
    }
}
