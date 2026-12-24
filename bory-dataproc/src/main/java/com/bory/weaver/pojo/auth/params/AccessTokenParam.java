package com.bory.weaver.pojo.auth.params;

import java.io.Serializable;

/**
 * E10 统一认证中心 OAuth2.0 换取访问令牌参数（POST /papi/sso/oauth2.0/accessToken）。
 *
 * <p>字段严格对齐 E10 官方文档「业务系统通过 OAuth2 接入 E10」的获取 Access Token 接口参数表：
 * grant_type、client_id、client_secret、code、redirect_uri。该协议不提供 refresh_token 接口。</p>
 */
public class AccessTokenParam
implements Serializable {
    private static final long serialVersionUID = 1L;

    /** E10 认证应用管理中注册的应用标识 */
    private String clientId;
    /** E10 认证应用管理中注册的应用密钥 */
    private String clientSecret;
    /** 授权类型，固定为 authorization_code */
    private String grantType;
    /** 浏览器授权回调携带的一次性授权码 */
    private String code;
    /** 回调地址，须与获取授权码及认证应用注册的地址一致 */
    private String redirectUri;

    public AccessTokenParam() {
    }

    public AccessTokenParam(String clientId, String clientSecret, String grantType, String code, String redirectUri) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.grantType = grantType;
        this.code = code;
        this.redirectUri = redirectUri;
    }

    public String getClientId() {
        return this.clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getClientSecret() {
        return this.clientSecret;
    }

    public void setClientSecret(String clientSecret) {
        this.clientSecret = clientSecret;
    }

    public String getGrantType() {
        return this.grantType;
    }

    public void setGrantType(String grantType) {
        this.grantType = grantType;
    }

    public String getCode() {
        return this.code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getRedirectUri() {
        return this.redirectUri;
    }

    public void setRedirectUri(String redirectUri) {
        this.redirectUri = redirectUri;
    }
}
