package com.bory.wecom.auth;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.bory.dataproc.outbound.auth.ApiAuthStrategy;
import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.dataproc.outbound.exec.SigningContext;

/**
 * 企业微信 access_token 鉴权策略（{@code auth_type=WECOM_ACCESS_TOKEN}）。
 *
 * <p>企业微信要求凭证放在 query 而不是 Header，因此本策略通过 {@link #queryParams} 在 URI 定稿前注入，
 * 任务行只保存 {@code credential_key}，发送瞬间才换取 token。
 *
 * @author bory
 */
public class WecomAccessTokenAuthStrategy implements ApiAuthStrategy
{
    private static final Logger log = LoggerFactory.getLogger(WecomAccessTokenAuthStrategy.class);

    public static final String TYPE = "WECOM_ACCESS_TOKEN";

    private final WecomAccessTokenManager tokenManager;
    private final CredentialResolver credentialResolver;

    public WecomAccessTokenAuthStrategy(WecomAccessTokenManager tokenManager, CredentialResolver credentialResolver)
    {
        this.tokenManager = tokenManager;
        this.credentialResolver = credentialResolver;
    }

    @Override
    public String type()
    {
        return TYPE;
    }

    @Override
    public Map<String, Object> queryParams(AuthContext auth)
    {
        requireCredential(auth);
        return Map.of(WecomAccessTokenManager.TOKEN_QUERY_PARAM, tokenManager.getToken(auth.credentialKey()));
    }

    @Override
    public void apply(SigningContext ctx, AuthContext auth)
    {
        // 凭证已经由 queryParams 注入；这里只做 fail-closed 校验，不写 Header
        requireCredential(auth);
    }

    @Override
    public void onAuthFailure(int statusCode, AuthContext auth)
    {
        if (credentialResolver == null || auth.credentialKey() == null)
        {
            return;
        }
        log.info("企业微信 token 失效通知: status={} credentialKey={}", statusCode, auth.credentialKey());
        tokenManager.invalidate(auth.credentialKey(), null);
    }

    private void requireCredential(AuthContext auth)
    {
        if (credentialResolver == null)
        {
            throw new IllegalStateException("未配置 CredentialResolver，无法执行 " + TYPE + " 鉴权（fail-closed）");
        }
        if (auth.credentialKey() == null || auth.credentialKey().isBlank())
        {
            throw new IllegalStateException(TYPE + " 缺少 credential_key（fail-closed）");
        }
    }
}
