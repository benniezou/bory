package com.bory.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ch.qos.logback.classic.AsyncAppender;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import ch.qos.logback.core.rolling.helper.CompressionMode;
import ch.qos.logback.core.status.Status;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * N-167（2026-12-24 裁定）：logback 按 springProfile 分档。
 * dev = 控制台 + 文件（maxHistory 7、不压缩）；非 dev（test/prod/默认）= 不挂同步控制台、
 * 全部经 AsyncAppender 落文件（maxHistory 30、totalSizeCap 10GB、.gz 压缩），ERROR 单独 sys-error.log。
 *
 * 解析方式说明：Boot 的 SpringBootJoranConfigurator 是包级私有，LogbackLoggingSystem.initialize
 * 会 stopAndReset 全局 LoggerContext（打断本模块其它用例），因此这里按 SpringProfileModelHandler
 * 的语义（命中保留、未命中整块跳过、{@code !dev} 取反）先做 profile 解析，
 * 再用独立 LoggerContext + 原生 Joran 加载解析结果，避免把日志写进真实日志目录。
 */
class LogbackProductionReadinessTest
{
    private static final String CONFIG = "logback-spring.xml";
    private static final List<String> FILE_APPENDERS = List.of("file_info", "file_error", "sys-user");
    private static final Pattern PROFILE_BLOCK =
            Pattern.compile("(?s)<springProfile\\s+name=\"([^\"]+)\">(.*?)</springProfile>");

    private static String xml;
    private static LoggerContext devContext;
    private static LoggerContext prodContext;

    @BeforeAll
    static void configureOnce() throws Exception
    {
        xml = readConfig();
        devContext = resolveAndConfigure("dev");
        prodContext = resolveAndConfigure("druid");
    }

    @AfterAll
    static void stopSharedContexts()
    {
        devContext.stop();
        prodContext.stop();
    }

    /** 前提守卫：标准名 logback.xml 必须已让位，否则 Boot 只走它，分档配置整份被忽略。 */
    @Test
    void standardLogbackXmlIsGoneSoProfileTieringIsNotShadowed()
    {
        assertNull(LogbackProductionReadinessTest.class.getClassLoader().getResource("logback.xml"),
                "classpath 上仍有 logback.xml：AbstractLoggingSystem.initializeWithConventions 只在找不到标准配置"
                        + "（logback.xml 等）时才读 logback-spring.xml，两份并存等于分档从未生效");
    }

    @Test
    void everyProfileTierParsesWithoutErrors()
    {
        assertNoJoranErrors(devContext, "dev");
        assertNoJoranErrors(prodContext, "druid");
    }

    /** 未命中 profile 的 appender 定义若留在顶层，Logback 会逐个报 "not referenced" WARN。 */
    @Test
    void everyProfileTierDeclaresNoUnreferencedAppenders()
    {
        assertNoUnreferencedAppenderWarnings(devContext, "dev");
        assertNoUnreferencedAppenderWarnings(prodContext, "druid");
    }

    /** Boot 的硬性约束：springProfile 不能嵌在 appender/logger/root 内部，否则条件语义被 sanity checker 报警。 */
    @Test
    void profileBlocksAreTopLevelOnlyAndCoverEveryProfile() throws Exception
    {
        Document document = javax.xml.parsers.DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new InputSource(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))));
        NodeList children = document.getDocumentElement().getChildNodes();
        Set<String> names = new LinkedHashSet<>();
        int topLevelProfiles = 0;
        for (int i = 0; i < children.getLength(); i++)
        {
            Node node = children.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE && "springProfile".equals(node.getNodeName()))
            {
                topLevelProfiles++;
                names.add(((Element) node).getAttribute("name"));
            }
        }

        assertEquals(occurrences(codeOnly(), "<springProfile"), topLevelProfiles,
                "有 <springProfile> 嵌在 appender/logger/root 内部，Boot 不保证该写法生效");
        assertEquals(Set.of("dev", "!dev"), names,
                "分档必须恰为 dev 与 !dev：互斥且并集覆盖全部 profile，否则未列出的 profile 一个 appender 都不挂");
    }

    /** 沿用原用例结论：一处已解析配置里出现两个 <root> 时，logback 累加 appender-ref 而非后者覆盖前者。 */
    @Test
    void eachResolvedTierHasExactlyOneRootElement()
    {
        assertEquals(1, occurrences(resolve("dev"), "<root"), "dev 档有两处 <root>");
        assertEquals(1, occurrences(resolve("druid"), "<root"), "非 dev 档有两处 <root>");
    }

    @Test
    void devTierAttachesConsoleAndSynchronousFileAppenders()
    {
        List<String> attached = attachedNames(devContext, Logger.ROOT_LOGGER_NAME);

        assertTrue(attached.contains("console"), "dev 未挂控制台，本地开发看不到实时日志: " + attached);
        assertTrue(attached.contains("file_info"), "dev 未挂 file_info: " + attached);
        assertTrue(attached.contains("file_error"), "dev 未挂 file_error: " + attached);
        assertInstanceOf(ConsoleAppender.class, devContext.getLogger(Logger.ROOT_LOGGER_NAME).getAppender("console"));
        assertTrue(attachedNames(devContext, "sys-user").contains("sys-user"),
                "dev 的 sys-user 日志未同步落文件");
    }

    @Test
    void nonDevTierHasNoSynchronousConsoleAppender()
    {
        List<String> attached = attachedNames(prodContext, Logger.ROOT_LOGGER_NAME);

        assertFalse(attached.contains("console"), "容器/生产 root 仍挂同步 console，日志会灌满容器 stdout: " + attached);
        // 只断言"实际挂上了"是不够的：console 的 <appender> 定义在 dev 块里，非 dev 档引用未定义的名字
        // 时 logback 只打一条 WARN 并静默忽略，运行时集合里同样看不到 console。故再加结构判据。
        assertEquals(0, occurrences(resolve("druid"), "ref=\"console\""),
                "非 dev 档 root 仍引用 console appender，容器 stdout 会被日志灌满");
        assertEquals(0, occurrences(resolve("druid"), "ConsoleAppender"),
                "非 dev 档另有 ConsoleAppender 定义，绕过 dev 分档把日志写回标准输出");
        assertInstanceOf(AsyncAppender.class, prodContext.getLogger(Logger.ROOT_LOGGER_NAME).getAppender("async_info"),
                "生产 INFO 未经 AsyncAppender，业务线程被磁盘 IO 阻塞");
        assertInstanceOf(AsyncAppender.class, prodContext.getLogger(Logger.ROOT_LOGGER_NAME).getAppender("async_error"),
                "生产 ERROR 未经 AsyncAppender");
        assertTrue(attachedNames(prodContext, "sys-user").contains("async_user"),
                "生产 sys-user 未经 AsyncAppender");
    }

    /** 共享 pattern 带 [%method,%line]，AsyncAppender 默认丢弃 caller data，包装后这两列会变成 "?"。 */
    @Test
    void nonDevAsyncAppendersKeepCallerDataAndNeverDiscard()
    {
        for (String name : List.of("async_info", "async_error", "async_user"))
        {
            AsyncAppender async = asyncAppender(prodContext, name);
            assertTrue(async.isIncludeCallerData(), name + " 未开 includeCallerData，"
                    + "pattern 里的 [%method,%line] 在生产只会输出问号");
            assertEquals(0, async.getDiscardingThreshold(),
                    name + " 的 discardingThreshold 非 0，队列压力下 INFO 会被静默丢弃");
            String underlying = switch (name)
            {
                case "async_info" -> "file_info";
                case "async_error" -> "file_error";
                default -> "sys-user";
            };
            assertNotNull(async.getAppender(underlying), name + " 未挂到 " + underlying);
        }
    }

    @Test
    void devTierKeepsShortUncompressedHistory()
    {
        for (String name : FILE_APPENDERS)
        {
            SizeAndTimeBasedRollingPolicy<?> policy = rollingPolicy(devContext, name);
            assertEquals(7, policy.getMaxHistory(), name + " 的 dev 历史天数不是 7");
            assertEquals(CompressionMode.NONE, policy.getCompressionMode(),
                    name + " 的 dev 归档仍会压缩，本地排查历史日志不可直接 tail");
            assertTrue(policy.isStarted(), name + " 的 dev 滚动策略未启动，日志不会落盘");
        }
        assertEquals("2GB", devContext.getProperty("total.size.cap"), "dev 的总容量上限不是 2GB");
    }

    @Test
    void nonDevTierRollsWithHardCapsAndGzipArchives()
    {
        for (String name : FILE_APPENDERS)
        {
            SizeAndTimeBasedRollingPolicy<?> policy = rollingPolicy(prodContext, name);
            assertEquals(30, policy.getMaxHistory(), name + " 的历史天数不是裁定的 30");
            assertEquals(CompressionMode.GZ, policy.getCompressionMode(),
                    name + " 的历史归档未压缩，30 天日志会把磁盘写满");
            assertTrue(policy.isStarted(), name + " 的滚动策略未启动，日志不会落盘");
        }
        assertEquals("10GB", prodContext.getProperty("total.size.cap"),
                "生产总容量上限不是裁定的 10GB，磁盘爆炸红线失守");
    }

    @Test
    void everyFileAppenderRollsBySizeAndTime()
    {
        assertEquals(FILE_APPENDERS.size(), occurrences(codeOnly(), "<maxFileSize>100MB</maxFileSize>"),
                "有文件 appender 缺 100MB 单文件上限（SizeAndTimeBasedRollingPolicy 缺该值会解析报错）");
        assertEquals(FILE_APPENDERS.size(), occurrences(codeOnly(), "<totalSizeCap>"),
                "有文件 appender 缺 totalSizeCap，历史日志无总量上限");

        for (LoggerContext context : List.of(devContext, prodContext))
        {
            for (String name : FILE_APPENDERS)
            {
                assertInstanceOf(SizeAndTimeBasedRollingPolicy.class, rollingPolicy(context, name),
                        name + " 仍按纯时间滚动：单日日志量再大也不切分");
            }
        }
    }

    /** ERROR 单独成档是运维告警脚本的读取点，与 INFO 混写会被淹没。 */
    @Test
    void errorEventsHaveTheirOwnFile()
    {
        assertTrue(fileAppender(prodContext, "file_error").getFile().endsWith("sys-error.log"),
                "ERROR 档不是 sys-error.log");
        assertTrue(fileAppender(prodContext, "file_info").getFile().endsWith("sys-info.log"),
                "INFO 档不是 sys-info.log");
    }

    /** 端到端：写一条 INFO 与一条 ERROR，验证异步链落盘、两档分离、caller data 未被异步吞掉。 */
    @Test
    void nonDevTierWritesInfoAndErrorToSeparateFilesWithCallerData() throws Exception
    {
        LoggerContext writeContext = resolveAndConfigure("druid");
        try
        {
            Logger root = writeContext.getLogger(Logger.ROOT_LOGGER_NAME);
            invokeProbe(root);
            root.getAppender("async_info").stop();
            root.getAppender("async_error").stop();
            writeContext.getLogger("sys-user").getAppender("async_user").stop();
            Path logDir = Path.of(writeContext.getProperty("LOG_PATH"));

            String infoFile = Files.readString(logDir.resolve("sys-info.log"));
            String errorFile = Files.readString(logDir.resolve("sys-error.log"));

            assertTrue(infoFile.contains("n167-info-probe"), "INFO 未落 sys-info.log，异步链未把事件写到文件");
            assertFalse(infoFile.contains("n167-error-probe"), "ERROR 串档进 sys-info.log，告警脚本无法只看错误档");
            assertTrue(errorFile.contains("n167-error-probe"), "ERROR 未落 sys-error.log: " + errorFile);
            assertFalse(errorFile.contains("n167-info-probe"), "INFO 串档进 sys-error.log");
            assertTrue(infoFile.contains("invokeProbe"), "落盘内容缺方法名，说明 AsyncAppender 把 caller data 丢了");
        }
        finally
        {
            writeContext.stop();
        }
    }

    @Test
    void defaultLogPathIsNotAPersonalAbsolutePath()
    {
        String value = propertyValue("log.path");

        assertTrue(value.contains("${LOG_PATH"), "log.path 默认值不读 LOG_PATH，容器内无法改目录: " + value);
        String fallback = value.substring(value.indexOf(":-") + 2, value.length() - 1);
        assertFalse(fallback.startsWith("/") || fallback.regionMatches(true, 0, "users", 0, 5),
                "log.path 把个人机器绝对路径写进仓库，新克隆环境会往不存在或无权目录写日志: " + value);
    }

    private static void assertNoJoranErrors(LoggerContext context, String profile)
    {
        List<String> errors = new ArrayList<>();
        for (Status status : context.getStatusManager().getCopyOfStatusList())
        {
            if (status.getLevel() >= Status.ERROR)
            {
                errors.add(status.toString());
            }
        }
        assertTrue(errors.isEmpty(), profile + " 档解析 " + CONFIG + " 报错: " + errors);
    }

    private static void assertNoUnreferencedAppenderWarnings(LoggerContext context, String profile)
    {
        List<String> warnings = new ArrayList<>();
        for (Status status : context.getStatusManager().getCopyOfStatusList())
        {
            if (status.getLevel() == Status.WARN && status.getMessage() != null
                    && status.getMessage().contains("not referenced"))
            {
                warnings.add(status.toString());
            }
        }
        assertTrue(warnings.isEmpty(), profile + " 档解析 " + CONFIG + " 存在未引用 Appender 告警: " + warnings);
    }

    private static LoggerContext resolveAndConfigure(String profile) throws Exception
    {
        Path logDir = Files.createTempDirectory("bory-logback-n167-" + profile);
        LoggerContext context = new LoggerContext();
        // 自建 context 不经 SLF4J bootstrap，mdcAdapter 为空会让 AsyncAppender.preprocess 抛 NPE，
        // 异步链就永远验不到落盘；这里按生产装配补上同一个 adapter。
        context.setMDCAdapter(org.slf4j.MDC.getMDCAdapter());
        context.putProperty("LOG_PATH", logDir.toString());
        JoranConfigurator configurator = new JoranConfigurator();
        configurator.setContext(context);
        configurator.doConfigure(new ByteArrayInputStream(resolve(profile).getBytes(StandardCharsets.UTF_8)));
        return context;
    }

    /** 结构计数须在去注释后进行，否则注释里提到的标签名会被当成配置节点。 */
    private static String codeOnly()
    {
        return xml.replaceAll("(?s)<!--.*?-->", "");
    }

    /** 复刻 SpringProfileModelHandler：命中保留块内内容，未命中整块丢弃。 */
    private static String resolve(String profile)
    {
        StringBuilder out = new StringBuilder();
        String code = codeOnly();
        Matcher matcher = PROFILE_BLOCK.matcher(code);
        int cursor = 0;
        while (matcher.find())
        {
            out.append(code, cursor, matcher.start());
            if (matches(matcher.group(1), profile))
            {
                out.append(matcher.group(2));
            }
            cursor = matcher.end();
        }
        out.append(code, cursor, code.length());
        return out.toString();
    }

    private static boolean matches(String names, String active)
    {
        if (names.startsWith("!"))
        {
            return !active.equals(names.substring(1).trim());
        }
        for (String name : names.split(","))
        {
            if (active.equals(name.trim()))
            {
                return true;
            }
        }
        return false;
    }

    private static AsyncAppender asyncAppender(LoggerContext context, String name)
    {
        String logger = "async_user".equals(name) ? "sys-user" : Logger.ROOT_LOGGER_NAME;
        Appender<?> appender = context.getLogger(logger).getAppender(name);
        assertInstanceOf(AsyncAppender.class, appender, name + " 未挂接或不是 AsyncAppender");
        return (AsyncAppender) appender;
    }

    private static SizeAndTimeBasedRollingPolicy<?> rollingPolicy(LoggerContext context, String name)
    {
        return (SizeAndTimeBasedRollingPolicy<?>) fileAppender(context, name).getRollingPolicy();
    }

    private static RollingFileAppender<?> fileAppender(LoggerContext context, String name)
    {
        String logger = "sys-user".equals(name) ? "sys-user" : Logger.ROOT_LOGGER_NAME;
        Appender<?> appender = context.getLogger(logger).getAppender(name);
        if (appender == null)
        {
            String wrapper = switch (name)
            {
                case "file_error" -> "async_error";
                case "sys-user" -> "async_user";
                default -> "async_info";
            };
            String wrapperLogger = "async_user".equals(wrapper) ? "sys-user" : Logger.ROOT_LOGGER_NAME;
            Appender<?> async = context.getLogger(wrapperLogger).getAppender(wrapper);
            assertInstanceOf(AsyncAppender.class, async, name + " 既未直挂 " + logger + "，也未挂在 " + wrapper + " 下");
            appender = ((AsyncAppender) async).getAppender(name);
        }
        assertInstanceOf(RollingFileAppender.class, appender, name + " 未挂接或不是 RollingFileAppender");
        return (RollingFileAppender<?>) appender;
    }

    private static List<String> attachedNames(LoggerContext context, String loggerName)
    {
        List<String> attached = new ArrayList<>();
        var iter = context.getLogger(loggerName).iteratorForAppenders();
        while (iter.hasNext())
        {
            attached.add(iter.next().getName());
        }
        return attached;
    }

    private static String propertyValue(String name)
    {
        String marker = "name=\"" + name + "\"";
        int at = xml.indexOf(marker);
        assertTrue(at >= 0, "配置里没有属性 " + name);
        int from = xml.indexOf('"', xml.indexOf("value=", at)) + 1;
        return xml.substring(from, xml.indexOf('"', from));
    }

    private static int occurrences(String haystack, String needle)
    {
        int count = 0;
        for (int at = haystack.indexOf(needle); at >= 0; at = haystack.indexOf(needle, at + needle.length()))
        {
            count++;
        }
        return count;
    }

    /** 落盘日志的 [%method,%line] 会记录这里的方法名，用例据此判断 caller data 是否穿过异步链。 */
    private static void invokeProbe(Logger root)
    {
        root.info("n167-info-probe");
        root.error("n167-error-probe");
    }

    private static String readConfig() throws Exception
    {
        try (InputStream in = LogbackProductionReadinessTest.class.getClassLoader().getResourceAsStream(CONFIG))
        {
            assertNotNull(in, "classpath 上找不到 " + CONFIG + "，N-167 分档尚未落地");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
