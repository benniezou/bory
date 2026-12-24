package com.bory.weaver.pojo.auth.params;

import java.io.Serializable;

/**
 * E10 统一认证中心 OAuth2.0 获取授权码参数（GET /papi/sso/oauth2.0/authorize）。
 *
 * <p>字段严格对齐 E10 官方文档「业务系统通过 OAuth2 接入 E10」的授权接口参数表：
 * response_type、client_id、redirect_uri。授权码由浏览器登录后 302 回调携带，
 * 不由服务端直接请求该地址获取。</p>
 */
public class CodeParam
implements Serializable {
    private static final long serialVersionUID = 1L;

    /** E10 认证应用管理中注册的应用标识，即 client_id */
    private String clientId;
    /** 授权类型，固定为 code */
    private String responseType;
    /** 成功授权后的回调地址，须与认证应用注册的业务系统 URL 一致且不含 # 路由 */
    private String redirectUri;

    public CodeParam() {
    }

    public CodeParam(String clientId, String responseType, String redirectUri) {
        this.clientId = clientId;
        this.responseType = responseType;
        this.redirectUri = redirectUri;
    }

    public String getClientId() {
        return this.clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getResponseType() {
        return this.responseType;
    }

    public void setResponseType(String responseType) {
        this.responseType = responseType;
    }

    public String getRedirectUri() {
        return this.redirectUri;
    }

    public void setRedirectUri(String redirectUri) {
        this.redirectUri = redirectUri;
    }
}
