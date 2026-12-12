package com.bory.framework.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import com.bory.common.utils.StringUtils;

import jakarta.annotation.PostConstruct;

/**
 * BORY-12-0071：生产档 Redis 口令 fail-fast 校验。
 * <p>
 * 会话（login_tokens）整体存放于 Redis 且键可写，未认证即可读写会话的实例等于把
 * 身份伪造面直接暴露。application.yml 的 {@code password: ${REDIS_PASSWORD:}} 带空默认值
 * 以兼容本机开发；本守卫保证生产（激活 prod 档）下 REDIS_PASSWORD 缺失或为空串时
 * 应用拒绝启动，而不是静默连上无认证 Redis。
 * 运行栈侧的 requirepass/ACL 配置属 deploy（不入本仓版本控制），由运维按工单清单执行。
 */
@Component
public class RedisPasswordGuard
{
    /** 需要强制 Redis 口令的 profile（与 application-prod.yml 的激活档一致） */
    static final String REQUIRED_PROFILE = "prod";

    private final Environment environment;

    @Value("${spring.data.redis.password:}")
    private String redisPassword;

    public RedisPasswordGuard(Environment environment)
    {
        this.environment = environment;
    }

    @PostConstruct
    public void validate()
    {
        validate(environment.acceptsProfiles(org.springframework.core.env.Profiles.of(REQUIRED_PROFILE)),
                redisPassword);
    }

    /**
     * 纯逻辑入口，供单测直接调用。
     *
     * @param prodActive 是否激活生产档
     * @param password   解析后的 spring.data.redis.password
     */
    static void validate(boolean prodActive, String password)
    {
        if (prodActive && StringUtils.isBlank(password))
        {
            throw new IllegalStateException("生产档 Redis 口令缺失：请通过环境变量 REDIS_PASSWORD 注入非空密码"
                    + "（spring.data.redis.password）。Redis 无认证时 login_tokens 会话可被任意读写，等同身份伪造。");
        }
    }
}
