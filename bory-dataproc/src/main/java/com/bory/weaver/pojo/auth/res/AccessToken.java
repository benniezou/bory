
package com.bory.weaver.pojo.auth.res;

import com.bory.weaver.pojo.NormalResult;
import com.fasterxml.jackson.annotation.JsonProperty;

public class AccessToken
extends NormalResult {
    private String accessToken;
    private String acessToken;
    private String refreshToken;
    @JsonProperty("expires_in")
    private int expiresIn;

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public int getExpiresIn() {
        return this.expiresIn;
    }

    public void setExpiresIn(int expiresIn) {
        this.expiresIn = expiresIn;
    }

    public void setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }

    public String getRefreshToken() {
        return this.refreshToken;
    }

    public String getAcessToken() {
        return this.acessToken;
    }

    public void setAcessToken(String acessToken) {
        this.acessToken = acessToken;
    }
}

