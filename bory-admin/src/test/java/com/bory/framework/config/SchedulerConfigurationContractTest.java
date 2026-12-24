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
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;

/**
 * START-02-01 / START-02-02：调度基础设施契约。
 * <p>
 * Quartz 明确采用内存 JobStore（task 源为 sys_job，启动重建）、调度器自启跟随
 * bory.scheduler.enabled；所有业务 @Scheduled 任务必须受统一调度开关约束
 * （DruidPoolMetricsLogger 为节点本地观测，显式豁免）；@EnableScheduling 只允许
 * 出现在 framework 基础设施配置中。
 * </p>
 */
class SchedulerConfigurationContractTest
{
    @Test
    void quartzModeIsExplicitMemoryAndFollowsSchedulerSwitch() throws IOException
    {
        Map<String, String> base = loadBaseConfig();

        assertEquals("memory", value(base, "spring.quartz.job-store-type"),
                "Quartz 应显式声明内存 JobStore（任务源为 sys_job，启动时由 ScheduleJobServiceImpl 重建）");
        String autoStartup = value(base, "spring.quartz.auto-startup").trim();
        assertTrue(autoStartup.equals("${BORY_SCHEDULER_ENABLED:true}")
                        || autoStartup.equals("${bory.scheduler.enabled:true}"),
                "Quartz auto-startup 必须跟随调度节点开关，避免非调度节点空转: " + autoStartup);
    }

    @Test
    void everyScheduledTaskHonorsSchedulerSwitch() throws IOException
    {
        Path root = locateRepoRoot();
        int checked = 0;
        for (Path file : mainJavaFiles(root))
        {
            String name = file.getFileName().toString();
            String content = Files.readString(file);
            if (declaresAnnotation(content, "@Scheduled"))
            {
                if ("DruidPoolMetricsLogger.java".equals(name))
                {
                    continue;
                }
                checked++;
                assertTrue(content.contains("schedulerEnabled"),
                        file + " 声明了 @Scheduled 但未检查 bory.scheduler.enabled（schedulerEnabled）");
            }
            if (declaresAnnotation(content, "@EnableScheduling") && !"SchedulingConfig.java".equals(name))
            {
                fail("@EnableScheduling 只允许出现在 com.bory.framework.config.SchedulingConfig: " + file);
            }
        }
        assertTrue(checked >= 6, "预期扫描到至少 6 个受调度开关约束的 @Scheduled 任务，实际 " + checked);
    }

    // 只认行首的注解声明：javadoc 里「本模块不使用 @Scheduled」这类说明文字不是声明，整串 contains 会把它算成待检查项
    private static boolean declaresAnnotation(String content, String annotation)
    {
        for (String line : content.split("\n"))
        {
            if (line.stripLeading().startsWith(annotation))
            {
                return true;
            }
        }
        return false;
    }

    private static Path locateRepoRoot()
    {
        Path current = Path.of("").toAbsolutePath();
        while (current != null)
        {
            if (Files.isDirectory(current.resolve("bory-dms"))
                    && Files.isRegularFile(current.resolve("pom.xml")))
            {
                return current;
            }
            current = current.getParent();
        }
        return fail("未找到 BORY 仓库根目录");
    }

    private static List<Path> mainJavaFiles(Path root) throws IOException
    {
        try (Stream<Path> stream = Files.walk(root))
        {
            return stream.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> path.toString().replace('\\', '/').contains("/src/main/java/"))
                    .toList();
        }
    }

    private static Map<String, String> loadBaseConfig() throws IOException
    {
        Path path = locateRepoRoot().resolve("bory-admin/src/main/resources/application.yml");
        assertTrue(Files.isRegularFile(path), "缺少基础配置 application.yml");
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("application.yml", new FileSystemResource(path.toFile()));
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

    private static String value(Map<String, String> source, String key)
    {
        String value = source.get(key);
        assertNotNull(value, "配置缺少键：" + key);
        assertFalse(value.isBlank(), "配置键值不得为空：" + key);
        return value;
    }
}
