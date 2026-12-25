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
 * <p>JS-SDK 签名、扫码回传、回调事件等支撑件均为带 {@code @ConditionalOnProperty} 的
 * {@code @Component}，由开关自行注册，这里不新增必需 bean，避免影响既有装配测试。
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
