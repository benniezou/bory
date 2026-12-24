package com.bory.framework.config;

import static org.junit.jupiter.api.Assumptions.assumeTrue;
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
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;

/**
 * BORY-00.02.01.07 START-06-01 / START-05-03：部署栈配置契约。
 * <p>
 * prod 档 Redis 口令必填且 Redis 必须启用认证，健康检查不得用命令行明文口令；
 * 后端 JDBC 连接串与本地配置统一使用 Asia/Shanghai 时区参数。
 * </p>
 */
class DeployComposeContractTest
{
    @Test
    void redisRequiresPasswordAndBackendUsesSameSecret() throws IOException
    {
        Map<String, String> compose = loadCompose();

        String command = joined(compose, "services.redis.command");
        assertTrue(command.contains("--requirepass"), "Redis 必须启用 requirepass 认证");
        assertTrue(command.contains("$$REDIS_PASSWORD"),
                "Redis 启动命令应通过容器环境变量展开口令，不得在 compose 中写明文");

        String redisPassword = value(compose, "services.redis.environment.REDIS_PASSWORD");
        assertTrue(redisPassword.startsWith("${REDIS_PASSWORD:?"),
                "Redis 口令必须为 compose 必填变量，缺失时直接失败而不是无认证启动");

        String backendPassword = value(compose, "services.backend.environment.REDIS_PASSWORD");
        assertEquals(redisPassword, backendPassword,
                "backend 与 Redis 服务必须使用同一 REDIS_PASSWORD 变量");

        String healthcheck = joined(compose, "services.redis.healthcheck.test");
        assertTrue(healthcheck.contains("REDISCLI_AUTH"),
                "Redis 健康检查必须使用 REDISCLI_AUTH，避免命令行暴露口令");
        assertFalse(healthcheck.contains("-a "), "禁止 redis-cli -a 明文口令");
    }

    @Test
    void backendJdbcUrlsUseUnifiedShanghaiTimezone() throws IOException
    {
        Map<String, String> compose = loadCompose();

        for (String key : List.of("services.backend.environment.DB_URL",
                "services.backend.environment.DB_SLAVE_URL"))
        {
            String url = value(compose, key);
            assertTrue(url.contains("connectionTimeZone=Asia/Shanghai"),
                    key + " 应使用 connectionTimeZone=Asia/Shanghai");
            assertTrue(url.contains("forceConnectionTimeZoneToSession=true"),
                    key + " 应开启 forceConnectionTimeZoneToSession=true");
            assertFalse(url.contains("serverTimezone=GMT%2B8"),
                    key + " 不得继续使用旧 serverTimezone=GMT%2B8");
        }
    }

    @Test
    void backendHealthcheckUsesReadinessHttpProbe() throws IOException
    {
        Map<String, String> compose = loadCompose();
        String healthcheck = joined(compose, "services.backend.healthcheck.test");
        assertTrue(healthcheck.contains("/app/healthcheck.sh"),
                "backend 健康检查应调用就绪探针脚本而不是仅探测 TCP 端口");

        Path script = locateCompose().getParent().resolve("backend").resolve("healthcheck.sh");
        assertTrue(Files.isRegularFile(script), "缺少 deploy/backend/healthcheck.sh");
        String content = Files.readString(script);
        assertTrue(content.contains("/health/ready"), "健康检查脚本应请求 /health/ready");
        assertTrue(content.contains("HTTP/1.1"), "健康检查脚本应发起 HTTP 请求");
        assertTrue(content.contains("200"), "健康检查脚本应校验 HTTP 200 状态");
        assertTrue(content.contains("/dev/tcp/"), "运行镜像无 curl/wget，应使用 bash /dev/tcp 探测");

        String dockerfile = Files.readString(locateCompose().getParent().resolve("backend").resolve("Dockerfile"));
        assertTrue(dockerfile.contains("COPY healthcheck.sh /app/healthcheck.sh"),
                "后端镜像应包含健康检查脚本");
    }

    @Test
    void backendFileRootIsPersistedInVolume() throws IOException
    {
        Map<String, String> compose = loadCompose();
        assertEquals("/data/bory-files", value(compose, "services.backend.environment.BORY_FILE_ROOT"),
                "backend 应显式配置持久卷内的统一文件存储根目录");
        String volumes = joined(compose, "services.backend.volumes");
        assertTrue(volumes.contains("./storage/files:/data/bory-files"),
                "backend 应挂载 ./storage/files 到 /data/bory-files");
    }

    @Test
    void nginxBlocksPublicHealthProbePaths() throws IOException
    {
        Path nginx = locateCompose().getParent().resolve("nginx").resolve("conf.d").resolve("bory.conf");
        assertTrue(Files.isRegularFile(nginx), "缺少 nginx 配置 deploy/nginx/conf.d/bory.conf");
        String content = Files.readString(nginx);
        assertTrue(content.matches("(?s).*location\\s+\\^~\\s+/prod-api/health/\\s*\\{[^}]*return\\s+404;.*"),
                "nginx 应阻断 /prod-api/health/ 外部访问");
        assertTrue(content.matches("(?s).*location\\s+=\\s+/prod-api/health\\s*\\{[^}]*return\\s+404;.*"),
                "nginx 应阻断 /prod-api/health 外部访问");
    }

    @Test
    void composePinsImagesAndDeployVersionMatchesPom() throws IOException
    {
        Map<String, String> compose = loadCompose();
        assertEquals("mysql:9.7.1", value(compose, "services.mysql.image"), "mysql 镜像必须固定版本");
        assertEquals("redis:8.10.2", value(compose, "services.redis.image"), "redis 镜像必须固定版本");
        assertEquals("nginx:1.31.6", value(compose, "services.nginx.image"), "nginx 镜像必须固定版本");
        for (String service : List.of("mysql", "redis", "nginx", "backend", "frontend"))
        {
            String image = value(compose, "services." + service + ".image");
            assertFalse(image.contains(":latest"), service + " 禁止使用 latest 标签");
        }

        String pomVersion = rootPomVersion();
        // 后端与前端各自可抬版本（发版惯例用 commit sha），但 VERSION 兜底值仍须与根 POM 一致；
        // 只重建后端时把共用的 VERSION 抬上去会让前端镜像引用悬空（2026-12-24 实测过）。
        for (Map.Entry<String, String> override : Map.of("backend", "BACKEND_VERSION", "frontend", "FRONTEND_VERSION").entrySet())
        {
            assertEquals("bory-" + override.getKey() + ":${" + override.getValue() + ":-${VERSION:-" + pomVersion + "}}",
                    value(compose, "services." + override.getKey() + ".image"),
                    override.getKey() + " 镜像应支持单独计版本，且 VERSION 兜底值与根 POM 一致");
        }

        Path deploy = locateCompose().getParent();
        String envExample = Files.readString(deploy.getParent().resolve(".env.example"));
        assertTrue(envExample.contains("VERSION=" + pomVersion),
                ".env.example 的 VERSION 应与根 POM 一致");
        for (String scriptName : List.of("deploy-backend.sh", "deploy-frontend.sh"))
        {
            String script = Files.readString(deploy.resolve("scripts").resolve(scriptName));
            assertFalse(script.contains("VERSION:-1.0.0"), scriptName + " 不得保留旧默认版本 1.0.0");
            assertTrue(script.contains("/^VERSION=/"), scriptName + " 应优先读取 deploy/.env 的 VERSION");
            assertTrue(script.contains("VERSION=\"${VERSION:-" + pomVersion + "}\""),
                    scriptName + " 的版本兜底值应与根 POM 一致");
        }

        // 前后端分计版本之后，脚本自己读的键也必须跟 compose 的回落链一致，
        // 否则构建出一个 compose 不引用的 tag，up -d 仍拉起旧镜像（发布成功但没换东西）。
        for (Map.Entry<String, String> pair : Map.of("deploy-backend.sh", "BACKEND_VERSION",
                "deploy-frontend.sh", "FRONTEND_VERSION").entrySet())
        {
            String scriptText = Files.readString(deploy.resolve("scripts").resolve(pair.getKey()));
            assertTrue(scriptText.contains(pair.getValue() + "=\"$TARGET_VERSION\" docker compose up -d"),
                    pair.getKey() + " 应按 " + pair.getValue() + " 决定重建引用，与 compose 回落链一致");
        }
        String frontendScript = Files.readString(deploy.resolve("scripts").resolve("deploy-frontend.sh"));
        assertTrue(frontendScript.contains("--max-old-space-size"),
                "deploy-frontend.sh 必须给 Vite 构建设置堆上限，否则 transforming 阶段 heap out of memory 中止");
    }

    @Test
    void deployScriptsUseComposeDefaultsForContainerAndDatabase() throws IOException
    {
        Path scripts = locateCompose().getParent().resolve("scripts");
        String initDb = Files.readString(scripts.resolve("init-db.sh"));
        assertTrue(initDb.contains("MYSQL_CONTAINER=\"${MYSQL_CONTAINER:-bory-mysql}\""),
                "init-db.sh 默认容器应为 compose 的 bory-mysql");
        assertTrue(initDb.contains("DB_NAME=\"${DB_NAME:-bory}\""),
                "init-db.sh 默认库名应为 compose 的 bory");
        assertFalse(initDb.contains(":-aerps"), "init-db.sh 不得默认指向 aerps");
        assertFalse(initDb.contains("MYSQL_CONTAINER:-mysql}"), "init-db.sh 不得默认使用旧容器名 mysql");

        String alert = Files.readString(scripts.resolve("health-alert.sh"));
        assertTrue(alert.contains("PROBE_CONTAINER=\"${PROBE_CONTAINER:-bory-mysql}\""),
                "health-alert.sh 默认探活容器应为 bory-mysql");
        assertTrue(alert.contains("MYSQL_CONTAINER=\"${MYSQL_CONTAINER:-bory-mysql}\""),
                "health-alert.sh 默认 MySQL 容器应为 bory-mysql");
        assertTrue(alert.contains("DB_NAME=\"${DB_NAME:-bory}\""),
                "health-alert.sh 默认库名应为 bory");
        assertFalse(alert.contains(":-aerps"), "health-alert.sh 不得默认指向 aerps");
        assertFalse(alert.contains("PROBE_CONTAINER:-mysql}"), "health-alert.sh 不得默认使用旧容器名 mysql");
        assertTrue(alert.contains("backend redis storage"), "health-alert.sh 应默认启用后端/Redis/存储检查");
        assertTrue(alert.contains("check_backend") && alert.contains("check_redis")
                && alert.contains("check_storage"), "health-alert.sh 应实现 backend/redis/storage 检查函数");
        assertTrue(alert.contains("bory-backend") && alert.contains("bory-erp-redis")
                && alert.contains("storage/files"), "health-alert.sh 应默认监控栈内后端/Redis/存储路径");
        assertTrue(alert.contains("printenv BORY_FILE_ENABLED"),
                "health-alert.sh 存储检查应读取容器的 BORY_FILE_ENABLED 开关");
        assertTrue(alert.contains("已禁用"), "health-alert.sh 在 bory.file.enabled=false 时应跳过存储告警");
    }

    @Test
    void releaseScriptsWaitForReadinessAndSmoke() throws IOException
    {
        Path scripts = locateCompose().getParent().resolve("scripts");
        String backend = Files.readString(scripts.resolve("deploy-backend.sh"));
        assertTrue(backend.contains("State.Health.Status") && backend.contains("healthy"),
                "deploy-backend.sh 重建后应等待 bory-backend 健康检查变为 healthy");
        assertTrue(backend.contains("bory-backend"), "deploy-backend.sh 应检查 bory-backend 容器健康状态");

        String deployAll = Files.readString(scripts.resolve("deploy-all.sh"));
        assertTrue(deployAll.contains("/prod-api/captchaImage"),
                "deploy-all.sh 发布后应经网关冒烟匿名验证码接口");
        assertTrue(deployAll.contains("curl") && deployAll.contains("200"),
                "deploy-all.sh 冒烟应校验 HTTP 200");
    }

    @Test
    void frontendAndGatewayExposeHealthchecks() throws IOException
    {
        Map<String, String> compose = loadCompose();
        String frontend = joined(compose, "services.frontend.healthcheck.test");
        assertTrue(frontend.contains("wget") || frontend.contains("curl"),
                "frontend 容器应配置实际 HTTP 健康检查");
        String nginx = joined(compose, "services.nginx.healthcheck.test");
        assertTrue(nginx.contains("curl") || nginx.contains("wget"),
                "nginx 网关容器应配置实际 HTTP 健康检查");
    }

    private static String rootPomVersion() throws IOException
    {
        Path pom = locateCompose().getParent().getParent().resolve("pom.xml");
        String content = Files.readString(pom);
        Matcher matcher = Pattern.compile("<artifactId>bory</artifactId>\\s*<version>([^<]+)</version>")
                .matcher(content);
        assertTrue(matcher.find(), "未在根 pom.xml 中定位 bory 项目版本");
        return matcher.group(1).trim();
    }

    private static String joined(Map<String, String> source, String prefix)
    {
        return source.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(prefix))
                .map(Map.Entry::getValue)
                .collect(Collectors.joining(" "));
    }

    private static String value(Map<String, String> source, String key)
    {
        String value = source.get(key);
        assertNotNull(value, "配置缺少键：" + key);
        return value;
    }

    private static Map<String, String> loadCompose() throws IOException
    {
        Path path = locateCompose();
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("docker-compose.yml", new FileSystemResource(path.toFile()));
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

    private static Path locateCompose()
    {
        for (Path candidate : List.of(Path.of("..", "deploy", "docker-compose.yml"),
                Path.of("deploy", "docker-compose.yml")))
        {
            if (Files.isRegularFile(candidate))
            {
                return candidate;
            }
        }
        // REV-20261213-03 裁决 deploy/ 整体不入库，本守卫因此只在持有发布资产的工作区生效；
        // 干净检出里计为 skipped，而不是把 CI 判成红或假装通过。
        assumeTrue(false, "deploy/docker-compose.yml 是未入库的发布资产 → 部署栈契约守卫跳过");
        return fail("unreachable：assumeTrue(false) 必抛 TestAbortedException");
    }
}
