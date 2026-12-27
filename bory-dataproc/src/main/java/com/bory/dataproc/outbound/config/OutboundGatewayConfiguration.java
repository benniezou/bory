package com.bory.dataproc.outbound.config;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import com.bory.common.event.BoryDomainEventBus;
import com.bory.dataproc.outbound.auth.ApiAuthRouter;
import com.bory.dataproc.outbound.auth.ApiAuthStrategy;
import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.dataproc.outbound.auth.EnvironmentCredentialResolver;
import com.bory.dataproc.outbound.auth.HmacSha256AuthStrategy;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiGuard;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.dataproc.outbound.exec.OutboundBulkhead;
import com.bory.dataproc.outbound.event.SpringOutboxEventPublisher;
import com.bory.dataproc.outbound.policy.AllowlistTargetPolicy;
import com.bory.dataproc.outbound.policy.TargetPolicy;
import com.bory.dataproc.outbound.policy.TenantAllowlistSource;
import com.bory.dataproc.outbound.policy.TenantQuotaGuard;
import com.bory.dataproc.outbound.policy.UrlSecurityValidator;
import com.bory.dataproc.outbound.service.OutboxRelay;

/**
 * 外呼网关 bean 装配。
 *
 * <p>放在业务模块内部而不是改启动类/共享配置：本仓的 {@code application*.yml} 与
 * {@code BoryApplication} 是多会话共享文件，改它们会与其他并行工作冲突。
 * {@link OutboundProperties} 自带 {@code @Component}，缺配置时全部走代码级默认值，
 * 应用照样能起来（配置漂移是 P-07 的根因，不能再用「缺 key 就启动失败」去掩盖它）。
 *
 * <p>默认装配 {@link EnvironmentCredentialResolver}（可用部署侧自定义
 * {@link CredentialResolver} bean 覆盖）与 {@link SpringOutboxEventPublisher}
 * （可用部署侧自定义 {@code OutboxPublisher} bean 覆盖）；可选协作者仍保持
 * {@code @Autowired(required = false)} 语义，即便被显式排除也不会阻断启动，但一旦有任务
 * 真用 HMAC 或事件投递就会在发送前 fail-closed 报错 —— 让外部来源成为部署决策，
 * 而不是让启动成败取决于它。
 *
 * @author bory
 */
@Configuration
public class OutboundGatewayConfiguration
{
    private static final Logger log = LoggerFactory.getLogger(OutboundGatewayConfiguration.class);

    /**
     * 默认凭据解析器：从 Spring Environment 按优先级读取，不写死任何密钥。
     * 部署侧自定义 {@link CredentialResolver} bean 时本 bean 自动退让。
     */
    @Bean
    @ConditionalOnMissingBean(CredentialResolver.class)
    public CredentialResolver outboundCredentialResolver(Environment environment)
    {
        return new EnvironmentCredentialResolver(environment);
    }

    /**
     * 默认 Outbox 投递通道：把事件发布到 Spring 领域事件总线（{@link BoryDomainEventBus}）。
     * 部署侧可用自定义 {@code OutboxPublisher} bean 覆盖（例如桥接 MQ/Redis 跨实例通知）。
     */
    @Bean
    @ConditionalOnMissingBean(OutboxRelay.OutboxPublisher.class)
    public OutboxRelay.OutboxPublisher outboundOutboxPublisher(BoryDomainEventBus eventBus)
    {
        return new SpringOutboxEventPublisher(eventBus);
    }

    @Bean
    public CanonicalJson outboundCanonicalJson()
    {
        return new CanonicalJson();
    }

    @Bean
    public UrlSecurityValidator outboundUrlSecurityValidator(OutboundProperties props)
    {
        UrlSecurityValidator v = new UrlSecurityValidator(props.getHttp());
        log.info("外呼地址校验就绪：deny 网段 {} 条，允许协议 {}，允许端口 {}",
                v.denyCidrCount(), props.getHttp().getAllowedSchemes(), props.getHttp().getAllowedPorts());
        return v;
    }

    /**
     * 白名单两层来源：动态层（api_outbound_allowlist + 缓存）优先，YAML 兜底。
     *
     * <p>动态层没有实现（比如只引了本模块没引管理端点）时不报错 —— 行为退回纯 YAML，
     * 但会留一行 warn：放开出网目标本来是要审的，「以为能改表其实改不动」必须看得出来。
     */
    @Bean
    public TargetPolicy outboundTargetPolicy(OutboundProperties props, UrlSecurityValidator validator,
                                            @Autowired(required = false) TenantAllowlistSource allowlistSource)
    {
        if (allowlistSource == null)
        {
            log.warn("未提供 TenantAllowlistSource：外呼白名单只读 {} 的 {} 项，改表不生效",
                    "bory.outbound.policy.tenant-allowlist", props.getPolicy().getTenantAllowlist().size());
        }
        else if (!props.getPolicy().isDynamicEnabled())
        {
            log.info("动态白名单已登记但 policy.dynamic-enabled=false，判定仍只走 YAML 兜底");
        }
        return new AllowlistTargetPolicy(props, validator, allowlistSource);
    }

    @Bean
    public TenantQuotaGuard outboundTenantQuotaGuard(OutboundProperties props)
    {
        return new TenantQuotaGuard(props);
    }

    @Bean
    public OutboundBulkhead outboundBulkhead(OutboundProperties props)
    {
        return new OutboundBulkhead(props.getBulkhead());
    }

    /**
     * 执行器是单例（内部持有 HttpClient 与虚拟线程执行器）；
     * {@code destroyMethod} 让容器关闭时释放连接池，避免优雅停机挂住非守护线程。
     */
    @Bean(destroyMethod = "close")
    public OutboundApiExecutor outboundApiExecutor(OutboundProperties props, UrlSecurityValidator validator,
                                                   CanonicalJson json, ApiAuthRouter authRouter)
    {
        List<OutboundApiExecutor.RequestDecorator> decorators = new ArrayList<>();
        decorators.add(authRouter);
        // 同一个路由同时承担 URI 定稿前的查询参数注入（企业微信 access_token 等）
        return new OutboundApiExecutor(props, validator, json, decorators, List.of(authRouter));
    }

    @Bean
    public HmacSha256AuthStrategy outboundHmacSha256AuthStrategy(
            @Autowired(required = false) CredentialResolver credentialResolver)
    {
        if (credentialResolver == null)
        {
            log.warn("未提供 CredentialResolver：auth_type=HMAC_SHA256 的任务将在发送前失败（fail-closed），"
                    + "请确认默认 Environment 凭据解析器未被排除，或接入自定义密钥来源 bean 后重启");
        }
        return new HmacSha256AuthStrategy(credentialResolver);
    }

    @Bean
    public ApiAuthRouter outboundApiAuthRouter(List<ApiAuthStrategy> strategies)
    {
        return new ApiAuthRouter(strategies);
    }

    /**
     * 对外机器接入层的鉴权闸门。
     *
     * <p>放在模块内而不是 bory-admin：鉴权与限流是可复算的安全判定，测试基础设施
     * （{@code OutboundTestHarness}）在本模块；web 层只负责把表头读进来、把拒绝写成 problem+json。
     */
    @Bean
    public OutboundOpenApiGuard outboundOpenApiGuard(OutboundProperties props)
    {
        return new OutboundOpenApiGuard(props);
    }
}
