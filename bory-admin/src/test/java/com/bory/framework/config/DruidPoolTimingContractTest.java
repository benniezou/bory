package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * 0369／Q314：application-druid.yml 的连接池时间参数必须满足 Druid 1.2.28 的 init() 不变量。
 *
 * <p>这道断言的存在理由是一次真实的启动阻塞：Q314 首落地把 keepAliveBetweenTimeMillis 与
 * timeBetweenEvictionRunsMillis 都写成 60000，注释据此认为「需 &gt;=」即可；而 Druid 源码
 * DruidDataSource#init 的判据是 {@code keepAlive && keepAliveBetweenTimeMillis <= timeBetweenEvictionRunsMillis}
 * 即抛 SQLException（严格大于，相等也失败），master 数据源建不出来会让整个 Spring 上下文启动失败。
 * 这类「编译期与单测期都不暴露、只在 boot 时炸」的成对配置，只能靠读取真实配置文件的断言兜住。
 */
class DruidPoolTimingContractTest
{
    private static final String CONFIG = "src/main/resources/application-druid.yml";

    private static final String CONFIG_UNDER_MODULE = "bory-admin/" + CONFIG;

    /** 保活间隔：Druid 用它判断空闲连接是否该被探活 */
    private static final String KEEP_ALIVE_BETWEEN = "keepAliveBetweenTimeMillis";

    /** 驱逐线程运行间隔 */
    private static final String EVICTION_RUNS = "timeBetweenEvictionRunsMillis";

    /** 空闲多久允许被淘汰 */
    private static final String MIN_EVICTABLE = "minEvictableIdleTimeMillis";

    /** 空闲多久强制被淘汰 */
    private static final String MAX_EVICTABLE = "maxEvictableIdleTimeMillis";

    @Test
    void keepAliveIntervalMustExceedEvictionInterval()
    {
        // keepAlive=false 时 Druid 不校验这对取值，但 0369 的整改本体就是开启空闲保活，
        // 因此这里把它一并钉住，避免「关掉断言就静默通过」。
        assertTrue(readBoolean("keepAlive"), "0369 要求空闲保活生效，keepAlive 不得回退为 false");
        long between = readMillis(KEEP_ALIVE_BETWEEN);
        long runs = readMillis(EVICTION_RUNS);
        assertTrue(between > runs,
                "Druid init() 要求 keepAliveBetweenTimeMillis(" + between + ") 严格大于 "
                        + "timeBetweenEvictionRunsMillis(" + runs + ")，相等或更小会让应用启动直接失败");
    }

    @Test
    void evictionIdleWindowMustBeOrdered()
    {
        long min = readMillis(MIN_EVICTABLE);
        long max = readMillis(MAX_EVICTABLE);
        assertTrue(max > min,
                "Druid init() 要求 maxEvictableIdleTimeMillis(" + max + ") 大于 minEvictableIdleTimeMillis("
                        + min + ")，否则同样在启动期抛 SQLException");
    }

    @Test
    void keepAliveWindowMustOpenBeforeEviction()
    {
        long between = readMillis(KEEP_ALIVE_BETWEEN);
        long min = readMillis(MIN_EVICTABLE);
        // Druid shrink() 先判 idle >= minEvictableIdleTimeMillis 进淘汰分支，此后不再走保活分支；
        // 保活间隔若不小于该阈值，连接在被探活之前就已进淘汰队列，keepAlive 形同虚设。
        assertTrue(between < min,
                "keepAliveBetweenTimeMillis(" + between + ") 必须小于 minEvictableIdleTimeMillis(" + min
                        + ")，否则保活窗口 [between, minEvictable) 为空，keepAlive 实际不生效");
    }

    /** 读取布尔项，取不到或取值非字面量即判红，避免缺键被当成 false 静默通过 */
    private static boolean readBoolean(String key)
    {
        String raw = readSingle(key);
        if (!"true".equals(raw) && !"false".equals(raw))
        {
            fail(key + " 取值应为 true／false，实际为：" + raw);
        }
        return Boolean.parseBoolean(raw);
    }

    /** 读取毫秒项，只接受纯数字，防止占位符或注释文本被 parse 成意外值 */
    private static long readMillis(String key)
    {
        String raw = readSingle(key);
        if (!raw.matches("\\d+"))
        {
            fail(key + " 应为无单位无占位符的毫秒数，实际为：" + raw);
        }
        return Long.parseLong(raw);
    }

    /** 在配置文件里取该键的值，出现 0 次或多于 1 次都判红：前者防改名漏检，后者防重复键歧义 */
    private static String readSingle(String key)
    {
        Path config = locateConfig();
        List<String> lines;
        try
        {
            lines = Files.readAllLines(config, StandardCharsets.UTF_8);
        }
        catch (IOException e)
        {
            throw new UncheckedIOException("读取连接池配置失败：" + config.toAbsolutePath(), e);
        }
        Pattern pattern = Pattern.compile("^\\s*" + Pattern.quote(key) + "\\s*:\\s*(.*?)\\s*(#.*)?$");
        String value = null;
        int hits = 0;
        for (String line : lines)
        {
            Matcher m = pattern.matcher(line);
            if (m.matches())
            {
                hits++;
                value = m.group(1);
            }
        }
        assertNotNull(value, "配置文件缺少键：" + key + "（" + CONFIG + "）");
        assertEquals(1, hits, "配置文件里键 " + key + " 出现 " + hits + " 次，断言无法判定生效值");
        assertFalse(value.isEmpty(), "键 " + key + " 没有取值");
        return value;
    }

    /**
     * 读源文件而非 classpath 副本：target/classes 里的副本可能来自上一次构建，
     * 曾出现过「源已改、副本未刷」导致重启仍复现旧值的情况。
     * surefire 工作目录通常是模块根，从仓库根直跑时不是，两个落点都试。
     */
    private static Path locateConfig()
    {
        Path module = Path.of(CONFIG);
        if (Files.isRegularFile(module))
        {
            return module;
        }
        Path fromRoot = Path.of("bory-admin", CONFIG);
        if (Files.isRegularFile(fromRoot))
        {
            return fromRoot;
        }
        return fail("未找到 Druid 连接池配置，已尝试：" + module.toAbsolutePath() + " 与 "
                + fromRoot.toAbsolutePath());
    }
}
