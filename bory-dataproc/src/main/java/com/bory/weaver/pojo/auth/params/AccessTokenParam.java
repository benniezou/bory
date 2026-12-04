
package com.bory.weaver.pojo.auth.params;

public class AccessTokenParam {
    private String appKey;
    private String appSecret;
    private String grantType;
    private String code;
    private String refreshToken;

    public AccessTokenParam() {
    }

    public AccessTokenParam(String grantType, String refreshToken) {
        this.grantType = grantType;
        this.refreshToken = refreshToken;
    }

    public AccessTokenParam(String appKey, String appSecret, String grantType, String code) {
        this.appKey = appKey;
        this.appSecret = appSecret;
        this.grantType = grantType;
        this.code = code;
    }

    public String getRefreshToken() {
        return this.refreshToken;
    }

    public void setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }

    public void setAppKey(String appKey) {
        this.appKey = appKey;
    }

    public String getAppKey() {
        return this.appKey;
    }

    public void setAppSecret(String appSecret) {
        this.appSecret = appSecret;
    }

    public String getAppSecret() {
        return this.appSecret;
    }

    public void setGrantType(String grantType) {
        this.grantType = grantType;
    }

    public String getGrantType() {
        return this.grantType;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getCode() {
        return this.code;
    }
}

