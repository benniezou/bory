package com.bory.weaver.pojo.auth.res;

import com.alibaba.fastjson2.annotation.JSONField;
import com.bory.weaver.pojo.NormalResult;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * E10 统一认证中心 OAuth2.0 获取 Access Token 响应（/papi/sso/oauth2.0/accessToken）。
 *
 * <p>典型成功响应：{"msg":"SUCCESS","access_token":"TGT-...","code":"0","expire":7200,"status":200}；
 * 失败响应：{"msg":"参数client_id不能为空","code":"1002","status":400}。
 * code/msg 继承自 {@link NormalResult}，其中 code 为字符串错误码（"0" 表示成功）。</p>
 */
public class AccessToken
extends NormalResult {
    /** 授权令牌 */
    @JSONField(name = "access_token")
    @JsonProperty("access_token")
    private String accessToken;

    /** 授权令牌有效期（秒），E10 返回字段为 expire */
    @JSONField(name = "expire")
    @JsonProperty("expire")
    private int expiresIn;

    /** HTTP 状态码：成功 200，失败 400 */
    @JSONField(name = "status")
    @JsonProperty("status")
    private Integer status;

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public int getExpiresIn() {
        return this.expiresIn;
    }

    public void setExpiresIn(int expiresIn) {
        this.expiresIn = expiresIn;
    }

    public Integer getStatus() {
        return this.status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
