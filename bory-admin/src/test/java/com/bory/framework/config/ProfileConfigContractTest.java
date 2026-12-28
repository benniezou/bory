package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;

/**
 * BORY-00.02.01.07 START-04：配置分层契约。
 * <p>
 * 基础 application.yml 必须保持中性安全；开发便利项只在 application-dev.yml；
 * 生产档显式关闭 docs/druid 控制台/热部署并保持日志 info；默认路径与数据源不得指向
 * 个人目录或生产库 aerps。
 * </p>
 */
class ProfileConfigContractTest
{
    @Test
    void baseConfigIsNeutralAndSafe() throws IOException
    {
        Map<String, String> base = load("application.yml");

        assertFalse("debug".equals(value(base, "logging.level.com.bory")),
                "基础档不得默认 debug 日志");
        assertEquals("false", value(base, "spring.devtools.restart.enabled"));
        assertEquals("false", value(base, "springdoc.api-docs.enabled"));
        assertEquals("false", value(base, "springdoc.swagger-ui.enabled"));
        assertEquals("false", value(base, "spring.datasource.druid.statViewServlet.enabled"));
        assertEquals("false", value(base, "spring.datasource.druid.webStatFilter.enabled"));
        assertTrue(isDefaultFalse(value(base, "bory.security.public-docs-enabled")),
                "基础档接口文档/Druid 匿名入口默认必须为 false");
        assertEquals("druid", value(base, "spring.profiles.group.dev"));
        assertEquals("druid", value(base, "spring.profiles.group.prod"));

        String profilePath = value(base, "bory.profile");
        assertFalse(profilePath.contains("bennie.zou"), "默认上传目录不得写入个人路径");
        assertFalse(profilePath.contains("aerps"), "默认路径不得指向 aerps");
        assertTrue(profilePath.contains("BORY_PROFILE"), "默认上传目录应可由环境变量覆盖");
    }

    @Test
    void devProfileHostsDeveloperConveniences() throws IOException
    {
        Map<String, String> dev = load("application-dev.yml");

        assertEquals("true", value(dev, "bory.security.public-docs-enabled"),
                "开发档应显式开启接口文档/Druid 匿名入口");
        assertEquals("true", value(dev, "spring.datasource.druid.statViewServlet.enabled"));
        String allow = value(dev, "spring.datasource.druid.statViewServlet.allow").trim();
        assertFalse(allow.isEmpty(),
                "开发档监控页 allow 不得留空（留空即放行任意来源），须默认限定本机并可由 DRUID_STAT_ALLOW 覆盖");
        assertTrue(allow.contains("127.0.0.1"), "开发档监控页默认白名单须含本机：" + allow);
        assertEquals("true", value(dev, "spring.datasource.druid.webStatFilter.enabled"));
        assertEquals("true", value(dev, "springdoc.api-docs.enabled"));
        assertEquals("true", value(dev, "springdoc.swagger-ui.enabled"));
        assertEquals("true", value(dev, "spring.devtools.restart.enabled"));
        assertTrue(value(dev, "logging.level.com.bory").contains("debug"));
    }

    @Test
    void prodProfileExplicitlyDisablesDebugSurfaces() throws IOException
    {
        Map<String, String> prod = load("application-prod.yml");

        assertEquals("false", value(prod, "bory.security.public-docs-enabled"));
        assertEquals("false", value(prod, "spring.datasource.druid.statViewServlet.enabled"));
        assertEquals("false", value(prod, "spring.datasource.druid.webStatFilter.enabled"));
        assertTrue(isDefaultFalse(value(prod, "springdoc.api-docs.enabled")));
        assertTrue(isDefaultFalse(value(prod, "springdoc.swagger-ui.enabled")));
        assertEquals("false", value(prod, "spring.devtools.restart.enabled"));
        assertTrue(value(prod, "logging.level.com.bory").contains("info"));
    }

    @Test
    void prodProfileExplicitlyDeclaresOutboundGatewaySafeDefaults() throws IOException
    {
        Map<String, String> prod = load("application-prod.yml");

        assertEquals("${BORY_OUTBOUND_ENABLED:false}", value(prod, "bory.outbound.enabled").trim(),
                "生产档必须显式声明外呼网关总开关，默认关闭");
        assertEquals("${BORY_OUTBOUND_DYNAMIC_ENABLED:true}",
                value(prod, "bory.outbound.policy.dynamic-enabled").trim(),
                "生产档必须显式声明动态白名单层开关");
        assertEquals("${BORY_OUTBOUND_REFRESH_INTERVAL:30s}",
                value(prod, "bory.outbound.policy.refresh-interval").trim(),
                "生产档必须显式声明白名单刷新间隔");
        assertEquals("GET,POST,PUT,PATCH,DELETE", value(prod, "bory.outbound.policy.allowed-methods").trim(),
                "生产档必须显式声明允许的外呼方法");
        assertTrue(prod.containsKey("bory.outbound.policy.tenant-allowlist"),
                "生产档必须显式声明静态兜底白名单（默认空，fail-closed）");
        assertEquals("${BORY_OUTBOUND_OPENAPI_ENABLED:false}",
                value(prod, "bory.outbound.openapi.enabled").trim(),
                "生产档必须显式关闭对外机器接入层");
        assertEquals("${BORY_OUTBOUND_OPENAPI_RATE:120}",
                value(prod, "bory.outbound.openapi.rate-per-minute").trim(),
                "生产档必须显式声明对外机器接入限流");
        assertTrue(prod.containsKey("bory.outbound.openapi.clients"),
                "生产档必须显式声明机器接入客户端摘要映射（默认空）");
        assertEquals("${BORY_OUTBOUND_OPENAPI_CLIENT_SEED:}",
                value(prod, "bory.outbound.openapi.client-seed").trim(),
                "生产档必须显式声明机器接入客户端摘要种子入口");
    }

    @Test
    void druidDefaultsAvoidProductionDatabaseAndRootDefault() throws IOException
    {
        Map<String, String> druid = load("application-druid.yml");

        String masterUrl = value(druid, "spring.datasource.druid.master.url");
        assertFalse(masterUrl.contains("/aerps"), "主库默认 URL 不得指向生产库 aerps");
        assertEquals("${DB_USERNAME}", value(druid, "spring.datasource.druid.master.username").trim());
        assertEquals("${DB_PASSWORD}", value(druid, "spring.datasource.druid.master.password").trim());

        String slaveUrl = value(druid, "spring.datasource.druid.slave.url");
        assertFalse(slaveUrl.contains("/aerps"), "从库默认 URL 不得指向生产库 aerps");
    }

    @Test
    void envExampleDocumentsDeploymentVariablesWithoutSecrets() throws IOException
    {
        Path example = locate("../.env.example");
        String text = Files.readString(example);

        assertTrue(text.contains("MYSQL_ROOT_PASSWORD="), "缺少 compose MySQL root 口令变量");
        assertTrue(text.contains("MYSQL_DB="), "缺少 compose MySQL 数据库变量");
        assertTrue(text.contains("MYSQL_USER="), "缺少 compose MySQL 用户变量");
        assertTrue(text.contains("MYSQL_PASSWORD="), "缺少 compose MySQL 口令变量");
        assertTrue(text.contains("BORY_FILE_ROOT="), "缺少统一文件存储根目录变量");
        assertTrue(text.contains("DRUID_PASSWORD="), "缺少 Druid 监控台口令变量");
        assertTrue(text.contains("DRUID_STAT_ALLOW="), "缺少 Druid 监控页白名单变量");
        assertTrue(text.contains("DRUID_SLOW_SQL_MILLIS="), "缺少慢 SQL 阈值变量");
        assertTrue(text.contains("DRUID_SLOW_SQL_LOG="), "缺少慢 SQL 记录开关变量");
        assertTrue(text.contains("BORY_SCHEDULER_ENABLED="), "缺少调度节点开关变量");
        assertTrue(text.contains("BORY_WORKER_ID="), "缺少雪花节点变量");
        assertTrue(text.contains("BORY_DATACENTER_ID="), "缺少雪花机房变量");
        assertTrue(text.contains("VERSION="), "缺少镜像版本变量");
        assertFalse(text.contains("jdbc:mysql://localhost:3306/aerps"),
                "环境模板默认 DB_URL 不得指向生产库 aerps");
    }

    @Test
    void virtualThreadsEnabledByDefaultWithEnvRollbackSwitch() throws IOException
    {
        Map<String, String> base = load("application.yml");
        assertEquals("${BORY_VIRTUAL_THREADS:true}",
                value(base, "spring.threads.virtual.enabled").trim(),
                "JDK 25 虚拟线程须默认开启并保留 BORY_VIRTUAL_THREADS 回滚开关");
        assertEquals("druid", value(base, "spring.profiles.active"));
    }

    @Test
    void xssFilterStaysEnabledAndCoversAllPathsInBaseConfig() throws IOException
    {
        Map<String, String> base = load("application.yml");

        assertTrue(isDefaultTrue(value(base, "xss.enabled")),
                "基础档必须开启 XSS 过滤器，不得误关导致写接口失去清洗");
        String urlPatterns = value(base, "xss.urlPatterns");
        assertTrue(containsAllPathPattern(urlPatterns),
                "基础档 xss.urlPatterns 必须保留 /* 覆盖全量业务路径，实际值=" + urlPatterns);
        assertFalse(value(base, "xss.excludes").trim().isEmpty(),
                "基础档 xss.excludes 白名单不得整项删除，否则上传/透传等合法端点会被误清洗");
        assertFalse(value(base, "xss.richText").trim().isEmpty(),
                "基础档 xss.richText 富文本清洗端点不得整项删除");
    }

    @Test
    void profilesDoNotDisableOrNarrowXssFilter() throws IOException
    {
        for (String profile : List.of("application-dev.yml", "application-prod.yml"))
        {
            Map<String, String> config = load(profile);
            if (config.containsKey("xss.enabled"))
            {
                assertTrue(isDefaultTrue(value(config, "xss.enabled")),
                        profile + " 不得关闭 XSS 过滤器（xss.enabled 必须保持开启）");
            }
            if (config.containsKey("xss.urlPatterns"))
            {
                String urlPatterns = value(config, "xss.urlPatterns");
                assertTrue(containsAllPathPattern(urlPatterns),
                        profile + " 不得把 xss.urlPatterns 收窄到丢失 /*，实际值=" + urlPatterns);
            }
        }
    }

    private static boolean isDefaultFalse(String raw)
    {
        return "false".equals(raw) || raw.matches("\\$\\{[^:}]+:false\\}");
    }

    private static boolean isDefaultTrue(String raw)
    {
        return "true".equals(raw) || raw.matches("\\$\\{[^:}]+:true\\}");
    }

    /** 逗号分隔的过滤模式中必须包含通配全量的 {@code /*}，否则收窄会漏掉业务写接口。 */
    private static boolean containsAllPathPattern(String raw)
    {
        if (raw == null)
        {
            return false;
        }
        for (String pattern : raw.split(","))
        {
            if ("/*".equals(pattern.trim()))
            {
                return true;
            }
        }
        return false;
    }

    private static String value(Map<String, String> source, String key)
    {
        String value = source.get(key);
        assertNotNull(value, "配置缺少键：" + key);
        return value;
    }

    private static Map<String, String> load(String fileName) throws IOException
    {
        Path path = locate(fileName);
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load(fileName, new FileSystemResource(path.toFile()));
        Map<String, String> values = new HashMap<>();
        for (PropertySource<?> source : sources)
        {
            if (source instanceof EnumerablePropertySource<?> enumerable)
            {
                for (String name : enumerable.getPropertyNames())
                {
                    Object value = enumerable.getProperty(name);
                    if (value != null)
                    {
                        values.put(name, String.valueOf(value));
                    }
                }
            }
        }
        return values;
    }

    private static Path locate(String relativeToModuleResources)
    {
        Path module = Path.of("src/main/resources", relativeToModuleResources);
        if (Files.isRegularFile(module))
        {
            return module;
        }
        Path root = Path.of("bory-admin", "src/main/resources", relativeToModuleResources);
        if (Files.isRegularFile(root))
        {
            return root;
        }
        Path direct = Path.of(relativeToModuleResources);
        if (Files.isRegularFile(direct))
        {
            return direct;
        }
        Path fromModuleRoot = Path.of("..", relativeToModuleResources);
        if (Files.isRegularFile(fromModuleRoot))
        {
            return fromModuleRoot;
        }
        return fail("未找到配置文件：" + relativeToModuleResources);
    }
}
