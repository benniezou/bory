package com.bory.wecom.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.wecom.auth.WecomAccessTokenAuthStrategy;
import com.bory.wecom.auth.WecomAccessTokenManager;

/**
 * 企业微信接入 bean 装配。
 *
 * <p>策略 bean 由 {@code ApiAuthRouter} 通过 {@code List<ApiAuthStrategy>} 自动收集，
 * 分类器由 {@code ApiOutboundFacade} 通过 {@code List<OutcomeClassifier>} 自动收集。
 *
 * @author bory
 */
@Configuration
public class WecomConfiguration
{
    @Bean
    public WecomAccessTokenAuthStrategy wecomAccessTokenAuthStrategy(
            WecomAccessTokenManager tokenManager,
            @Autowired(required = false) CredentialResolver credentialResolver)
    {
        return new WecomAccessTokenAuthStrategy(tokenManager, credentialResolver);
    }
}
