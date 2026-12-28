package com.bory.framework.config;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * BORY-00.02.01.07 START-04-01：生产档配置守卫。
 * <p>
 * application-prod.yml 已显式关闭接口文档、Druid 监控台与热部署；本守卫用于兜底
 * profile 组合错误（如 prod 与 dev 同时激活）或外部覆盖把开发便利开关重新打开，
 * 发现即拒绝启动，避免生产暴露调试/文档入口。
 * </p>
 */
@Component
public class ProductionConfigGuard
{
    static final String PROD_PROFILE = "prod";
    static final String DEV_PROFILE = "dev";

    private final Environment environment;

    public ProductionConfigGuard(Environment environment)
    {
        this.environment = environment;
    }

    @PostConstruct
    public void validate()
    {
        validate(
                environment.acceptsProfiles(Profiles.of(PROD_PROFILE)),
                environment.acceptsProfiles(Profiles.of(DEV_PROFILE)),
                environment.getProperty("bory.security.public-docs-enabled", Boolean.class, false),
                environment.getProperty("spring.datasource.druid.statViewServlet.enabled", Boolean.class, false),
                environment.getProperty("spring.datasource.druid.webStatFilter.enabled", Boolean.class, false),
                environment.getProperty("springdoc.api-docs.enabled", Boolean.class, false)
                        || environment.getProperty("springdoc.swagger-ui.enabled", Boolean.class, false),
                environment.getProperty("spring.devtools.restart.enabled", Boolean.class, false));
    }

    /**
     * 纯逻辑入口，供单测直接调用。
     */
    static void validate(boolean prodActive, boolean devActive, boolean publicDocsEnabled,
            boolean druidConsoleEnabled, boolean druidWebStatFilterEnabled, boolean springdocEnabled,
            boolean devtoolsRestartEnabled)
    {
        if (!prodActive)
        {
            return;
        }
        if (devActive)
        {
            throw new IllegalStateException("生产档配置非法：prod 与 dev 档不得同时激活");
        }
        if (publicDocsEnabled)
        {
            throw new IllegalStateException(
                    "生产档配置非法：bory.security.public-docs-enabled 必须为 false，接口文档/Druid 控制台不得匿名放行");
        }
        if (druidConsoleEnabled)
        {
            throw new IllegalStateException(
                    "生产档配置非法：spring.datasource.druid.statViewServlet.enabled 必须为 false，Druid 监控台不得暴露");
        }
        if (druidWebStatFilterEnabled)
        {
            throw new IllegalStateException(
                    "生产档配置非法：spring.datasource.druid.webStatFilter.enabled 必须为 false，"
                            + "Druid Web 监控过滤器不得在生产开启");
        }
        if (springdocEnabled)
        {
            throw new IllegalStateException(
                    "生产档配置非法：springdoc（api-docs/swagger-ui）必须关闭，避免生产暴露接口文档");
        }
        if (devtoolsRestartEnabled)
        {
            throw new IllegalStateException(
                    "生产档配置非法：spring.devtools.restart.enabled 必须为 false，生产不得开启热部署");
        }
    }
}
