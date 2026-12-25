package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.dataproc.outbound.config.OutboundProperties;

/**
 * P-06 方言护栏：把「只跑 MySQL」这件事钉成用例，而不是靠人评审时记住。
 *
 * <p>参考实现是三件套 PostgreSQL 专属语法：{@code make_interval}、{@code INSERT ... RETURNING}、
 * UUID 主键。MySQL 9.7 上前两者直接语法报错，第三者与本仓雪花 Long 口径冲突。
 * 迁移成 MySQL 三段式之后，最怕的是后来人「顺手补一句 PG 写法」——那在开发库上不一定立刻炸，
 * 但上线就是一整条链路停摆。这里做正向 + 反向两类扫描：
 * <ul>
 *   <li>反向：源码里不许出现 PG 专属构造、{@code @Scheduled}、{@code gateway.} 旧前缀；</li>
 *   <li>正向：领取 / 回写 SQL 必须保持「条件 UPDATE + 租约令牌」的形状，且时间一律 {@code NOW(3)}。</li>
 * </ul>
 *
 * <p>两个用例都带采集下限（扫不到足够文件就报「采集范围异常」），
 * 免得路径写错之后一片绿。
 *
 * @author bory
 */
@DisplayName("外呼网关 SQL 方言与形态护栏（P-06）")
class OutboundSqlDialectGuardTest
{
    /** 禁止出现的构造 -> 命中即说明有人把 PostgreSQL 写法带回来了 */
    private static final List<String> FORBIDDEN = List.of(
            "make_interval",
            "returning *",
            "returning task_id",
            "insert into api_outbound_task returning",
            "for update skip locked",
            "gen_random_uuid",
            "uuid_generate",
            "::timestamp",
            "::int",
            "::text",
            "on conflict (",
            "execute immediate",
            "distinct on (",
            "array[",
            "ilike ");

    private static final List<String> FORBIDDEN_WORDS = List.of(
            "@Scheduled", "GatewayProperties", "UuidV7", "IdType.UUID");

    @Test
    @DisplayName("迁移源码不含 PostgreSQL 专属语法，且保持条件 UPDATE 抢占形态")
    void noPostgresDialectAndClaimShapeIsKept() throws Exception
    {
        Path root = outboundRoot();
        List<Path> files = javaSources(root);
        assertTrue(files.size() >= 30, "采集范围异常，Java 文件数=" + files.size()
                + "（root=" + root + "）");

        List<String> hits = new ArrayList<>();
        boolean claimSeen = false;
        boolean fencedSeen = false;
        boolean dbClockSeen = false;
        for (Path f : files)
        {
            // 注释里出现 make_interval / @Scheduled 是「交代改了什么」，扫描前必须剥掉，
            // 否则护栏要么形同虚设（人人改写注释），要么天天误报
            String text = stripComments(Files.readString(f, StandardCharsets.UTF_8)).toLowerCase(Locale.ROOT);
            String flat = text.replaceAll("\\s+", " ");
            for (String bad : FORBIDDEN)
            {
                if (flat.contains(bad))
                {
                    hits.add(f.getFileName() + " -> " + bad);
                }
            }
            for (String bad : FORBIDDEN_WORDS)
            {
                if (text.contains(bad.toLowerCase(Locale.ROOT)))
                {
                    hits.add(f.getFileName() + " -> " + bad);
                }
            }
            if (f.getFileName().toString().equals("ApiOutboundTaskMapper.java"))
            {
                claimSeen = flat.contains("status in ('pending', 'retry_wait')")
                        && flat.contains("next_retry_time <=");
                fencedSeen = flat.contains("status = 'running' and lease_token = #{leasetoken}")
                        || flat.contains("and lease_token = #{leasetoken}");
                dbClockSeen = flat.contains("now(3)");
            }
        }
        assertTrue(hits.isEmpty(), "发现了不该存在的写法:\n" + String.join("\n", hits));
        assertTrue(claimSeen, "领取 SQL 不再是「状态 + 到期时刻」的条件 UPDATE，P-06 修正丢失");
        assertTrue(fencedSeen, "回写 SQL 丢了 lease_token 条件，fencing 失效");
        assertTrue(dbClockSeen, "状态机不再用数据库时钟 NOW(3)，多实例机器时钟漂移会直接改变重试节奏");
    }

    @Test
    @DisplayName("DDL 与调度入口：只留 MySQL 口径，周期任务走 Quartz")
    void ddlAndSchedulingEntryAreMysqlNative() throws Exception
    {
        Path sql = moduleRoot().resolve("src/main/resources/mapper/outbound/api_outbound_gateway.sql");
        assertTrue(Files.exists(sql), "生产 DDL 不见了: " + sql);
        String text = stripSqlComments(Files.readString(sql, StandardCharsets.UTF_8)).toLowerCase(Locale.ROOT);
        assertTrue(text.contains("engine = innodb"), "DDL 丢了 MySQL 引擎子句");
        assertTrue(text.contains("bigint"), "主键必须是雪花 BIGINT");
        assertFalse(text.contains("uuid"), "DDL 里不该再出现 UUID 列型");
        assertFalse(text.contains("make_interval"), "DDL 里不该再出现 PG 专属函数");
        assertTrue(text.contains("api_outbound_task_history"), "归档表缺失，保留策略就没法先归档再删");

        String all = concat(javaSources(outboundRoot()));
        assertFalse(all.contains("@Scheduled"),
                "本仓周期任务口径是 Quartz（sys_job 有执行日志与互斥），不允许另起 @Scheduled");
        assertTrue(all.contains("invoke_target") || all.contains("apiOutboundDispatchTask"),
                "调度入口得能被 Quartz 反射调用（无参方法 + 稳定 Bean 名）");
        assertTrue(all.contains("Propagation.NOT_SUPPORTED"),
                "领取/回写必须跳出事务，否则 HTTP 调用会横跨整个事务");
    }

    @Test
    @DisplayName("配置只有 bory.outbound 一个口径，没有 gateway.* 残留")
    void singleConfigurationNamespace() throws Exception
    {
        List<Path> files = new ArrayList<>(javaSources(outboundRoot()));
        Path controller = Path.of("bory-admin/src/main/java/com/bory/web/controller/dataproc/outbound");
        Path abs = moduleRoot().resolveSibling(controller);
        if (Files.isDirectory(abs))
        {
            try (Stream<Path> s = Files.walk(abs))
            {
                s.filter(p -> p.toString().endsWith(".java")).forEach(files::add);
            }
            assertTrue(files.size() >= 34, "采集范围异常，含控制器才 " + files.size() + " 个文件");
        }
        String all = concat(files).toLowerCase(Locale.ROOT);
        assertFalse(all.contains("\"gateway."), "残留旧前缀 gateway.*（P-07 漂移没收干净）");
        assertFalse(all.contains("${bory.outbound"),
                "配置必须经 @ConfigurationProperties 绑定，@Value 散读会让口径再次分叉");
        assertFalse(all.contains("system_get_config"), "网关参数不读 sys_config，避免与 YAML 两套真值");

        var ann = OutboundProperties.class.getAnnotation(
                org.springframework.boot.context.properties.ConfigurationProperties.class);
        assertTrue("bory.outbound".equals(ann.prefix()) || "bory.outbound".equals(ann.value()),
                "前缀漂移了: " + ann.prefix() + ann.value());
    }

    @Test
    @DisplayName("自证：植入坏值必然命中，写在注释里的同类坏值不误报")
    void guardPredicateIsSelfProving()
    {
        // 反向扫描的假绿路径只有一条：stripComments 把代码也吞了。这里把两个方向都钉住。
        // 1) 坏值写在代码里 -> 剥完注释仍在 -> 谓词必须命中
        String plantedInCode = "    String sql = \"select * from t \" + \"make_interval\" + \"(now)\";\n";
        String kept = stripComments("// 说明\n" + plantedInCode)
                .toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        assertTrue(kept.contains("make_interval"),
                "自证失败：写在代码里的坏值被 stripComments 吞掉了，反向扫描形同虚设");

        // 2) 同一坏值写在注释里 -> 必须剥净，否则「交代改了什么」的注释天天误报
        String inComment = "/** 参考实现用了 make_interval，这里改成 DATE_SUB */\n"
                + "private static final int LIMIT = 3;\n";
        String stripped = stripComments(inComment).toLowerCase(Locale.ROOT);
        assertFalse(stripped.contains("make_interval"), "自证失败：块注释没被剥掉");
        assertTrue(stripped.contains("limit = 3"), "自证失败：连代码一起被剥掉了");

        // 3) 字符字面量 '/'; 不得被当成块注释起点，字符串里的 // 不得被当成行注释
        String mixed = "char slash = '/'; // ILIKE 是 PG 写法\nString ok = \"a//b\";\n";
        String m = stripComments(mixed);
        assertFalse(m.contains("ILIKE"), "自证失败：行注释没剥干净");
        assertTrue(m.contains("\"a//b\""), "自证失败：字符串字面量被误伤");
        assertTrue(m.contains("'/';"), "自证失败：字符字面量之后的代码被误当成注释");

        // 4) SQL 注释同理：-- 后的坏值要剥净，语句本体要留下
        String ddl = "-- make_interval 已改写\nSELECT NOW(3);\n";
        String d = stripSqlComments(ddl).toLowerCase(Locale.ROOT);
        assertFalse(d.contains("make_interval"), "自证失败：SQL 行注释没被剥掉");
        assertTrue(d.contains("now(3)"), "自证失败：SQL 语句本体被一起剥掉了");

        // 5) 黑名单本身不许被悄悄掏空（表空 = 无条件全绿）
        assertTrue(FORBIDDEN.size() >= 12, "禁止构造表条目异常，仅 " + FORBIDDEN.size() + " 条");
        assertTrue(FORBIDDEN_WORDS.size() >= 4, "禁止标识表条目异常，仅 " + FORBIDDEN_WORDS.size() + " 条");
    }

    // ==========================================================================
    // 辅助
    // ==========================================================================
    /** 拼接全部源码（已剥注释），给「整仓不许出现 X」类断言用 */
    private static String concat(List<Path> files)
    {
        StringBuilder sb = new StringBuilder();
        for (Path f : files)
        {
            try
            {
                sb.append(stripComments(Files.readString(f, StandardCharsets.UTF_8))).append('\n');
            }
            catch (IOException e)
            {
                throw new UncheckedIOException(e);
            }
        }
        return sb.toString();
    }

    /** 剥掉 Java 注释（保留字符串字面量），只留下真正的代码 */
    static String stripComments(String src)
    {
        StringBuilder out = new StringBuilder(src.length());
        int i = 0;
        int n = src.length();
        boolean inString = false;
        boolean inChar = false;
        boolean inBlock = false;
        while (i < n)
        {
            char c = src.charAt(i);
            char d = i + 1 < n ? src.charAt(i + 1) : '\0';
            if (inBlock)
            {
                if (c == '*' && d == '/')
                {
                    inBlock = false;
                    i += 2;
                    out.append(' ');
                    continue;
                }
                i++;
                continue;
            }
            if (inString)
            {
                if (c == '\\')
                {
                    out.append(c).append(d);
                    i += 2;
                    continue;
                }
                out.append(c);
                inString = c != '"';
                i++;
                continue;
            }
            if (inChar)
            {
                if (c == '\\')
                {
                    out.append(c).append(d);
                    i += 2;
                    continue;
                }
                out.append(c);
                inChar = c != '\'';
                i++;
                continue;
            }
            if (c == '/' && d == '/')
            {
                while (i < n && src.charAt(i) != '\n')
                {
                    i++;
                }
                continue;
            }
            if (c == '/' && d == '*')
            {
                inBlock = true;
                i += 2;
                continue;
            }
            if (c == '"')
            {
                inString = true;
            }
            else if (c == '\'')
            {
                inChar = true;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    /** SQL 只有一种注释：行尾 -- */
    static String stripSqlComments(String sql)
    {
        StringBuilder out = new StringBuilder();
        for (String line : sql.split("\n"))
        {
            int at = line.indexOf("--");
            out.append(at >= 0 ? line.substring(0, at) : line).append('\n');
        }
        return out.toString();
    }

    /** surefire 工作目录不保证，靠类加载位置反推模块根 */
    private static Path moduleRoot()
    {
        try
        {
            Path classes = Path.of(OutboundSqlDialectGuardTest.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            Path p = classes;
            for (int i = 0; i < 6 && p != null; i++, p = p.getParent())
            {
                if (Files.isDirectory(p.resolve("src/main/java")))
                {
                    return p;
                }
            }
            throw new IllegalStateException("反推不到模块根，起点=" + classes);
        }
        catch (Exception e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static Path outboundRoot()
    {
        Path p = moduleRoot().resolve("src/main/java/com/bory/dataproc/outbound");
        assertTrue(Files.isDirectory(p), "找不到被扫描目录: " + p);
        return p;
    }

    private static List<Path> javaSources(Path root)
    {
        try (Stream<Path> s = Files.walk(root))
        {
            return s.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
    }
}
