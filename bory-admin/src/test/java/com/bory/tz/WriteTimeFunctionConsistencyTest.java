package com.bory.tz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TimeZone;

import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;

import com.bory.dataproc.domain.DispatchSource;

/**
 * Q039 (BORY-12-0088) 时间写入口径一致性门禁。
 *
 * <p>口径决策：全链路统一「会话 +08:00」——主库与调度搬运数据源 URL 均带
 * connectionTimeZone + forceConnectionTimeZoneToSession=true 把 DB 会话钉在 +08:00；
 * 本仓 MySQL 9.7 实测在该会话下 NOW() 与 SYSDATE() 同值（SYSDATE 亦跟随会话时区，
 * 9.7 文档已删去旧版「SYSDATE 不受 time_zone 影响」的表述），故写入口统一向
 * bory-system/bory-quartz 既有的 sysdate() 主流惯例对齐（now() → sysdate()），
 * 并以 {@link com.bory.BoryApplication} 静态块把 JVM 默认时区固定为 Asia/Shanghai，
 * 使 Java 侧写入路径（MetaObjectHandler/DateUtils）与 DB 侧同口径。</p>
 *
 * <p>断言内容（均为纯文本/反射断言，不连库）：</p>
 * <ol>
 *   <li>本单收敛的 mapper XML 写入语句不再出现 now()，且至少出现一处 sysdate()；</li>
 *   <li>OutboxMapper 注解 SQL 同上；</li>
 *   <li>调度搬运 MYSQL JDBC URL 采用 connectionTimeZone+forceConnectionTimeZoneToSession、
 *       不再使用 serverTimezone 旧别名；</li>
 *   <li>加载 BoryApplication 后 JVM 默认时区为 Asia/Shanghai（未显式 -Duser.timezone 时）。</li>
 * </ol>
 */
class WriteTimeFunctionConsistencyTest
{
    /** Q039 收敛的 mapper XML（classpath 资源路径，经模块依赖进入 bory-admin 测试类路径） */
    private static final String[] Q039_MAPPER_XMLS = {
            "mapper/site/SiteMapper.xml",
            "mapper/site/SiteUsageMapper.xml",
            "mapper/pmc/mrp/MrpRunLockMapper.xml",
            "mapper/outsource/InvOutsideTransactionMapper.xml",
            "mapper/pmc/MonitorMapper.xml",
            "mapper/pmc/MpsDemandRelMapper.xml",
            "mapper/pmc/ScheduleCalendarMapper.xml",
            "mapper/pmc/ScheduleTaskMapper.xml",
            "mapper/system/NumberRuleMapper.xml",
            "mapper/mold/MoldMapper.xml",
    };

    private static String readAll(String resource) throws IOException
    {
        try (InputStream in = WriteTimeFunctionConsistencyTest.class.getClassLoader()
                .getResourceAsStream(resource))
        {
            assertNotNull(in, "mapper 资源不在测试类路径上: " + resource);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** 去掉 XML 注释，避免文档性文字里的 now() 造成误判 */
    private static String stripXmlComments(String xml)
    {
        return xml.replaceAll("(?s)<!--.*?-->", " ");
    }

    @Test
    void q039MapperXmlsWriteWithSysdateNotNow() throws IOException
    {
        for (String path : Q039_MAPPER_XMLS)
        {
            String sql = stripXmlComments(readAll(path));
            assertFalse(sql.matches("(?is).*\\bnow\\s*\\(.*"),
                    path + " 仍包含 SQL now() 写入口径，Q039 要求统一为 sysdate()（会话 +08:00 下二者同值，"
                            + "但 sysdate() 是本仓 bory-system/bory-quartz 的既有主流惯例）");
            assertTrue(sql.matches("(?is).*\\bsysdate\\s*\\(.*"),
                    path + " 未发现 sysdate() 写入，Q039 收敛应至少改写一处时间写入");
        }
    }

    /**
     * 发件箱的两个入口都写 {@code qm_integration_outbox}：ERP 侧消费回写、QMS 侧运维重投。
     * 两处时间口径必须同源，否则 stale 租约窗口与重投时间会混用两套时钟。
     */
    @Test
    void qmsOutboxAnnotationSqlUsesSysdate()
    {
        Map<Class<?>, Integer> mappers = Map.of(
                com.bory.inventory.mapper.OutboxMapper.class, 4,
                com.bory.qms.outbox.mapper.IntegrationOutboxMapper.class, 2);

        for (Map.Entry<Class<?>, Integer> entry : mappers.entrySet())
        {
            Class<?> mapper = entry.getKey();
            int sysdateStatements = 0;
            int checkedStatements = 0;
            for (Method m : mapper.getMethods())
            {
                String sql = null;
                Update u = m.getAnnotation(Update.class);
                Select s = m.getAnnotation(Select.class);
                if (u != null)
                {
                    sql = String.join(" ", u.value());
                }
                else if (s != null)
                {
                    sql = String.join(" ", s.value());
                }
                if (sql == null)
                {
                    continue;
                }
                checkedStatements++;
                String compact = sql.replaceAll("\\s+", " ");
                assertFalse(compact.matches("(?i).*\\bNOW\\s*\\(.*"),
                        mapper.getSimpleName() + "#" + m.getName() + " 注解 SQL 仍使用 NOW()，应统一 sysdate()");
                if (compact.matches("(?i).*\\bsysdate\\s*\\(.*"))
                {
                    sysdateStatements++;
                }
            }
            assertTrue(checkedStatements >= entry.getValue(),
                    mapper.getSimpleName() + " 注解 SQL 语句数异常，反射未取全？实测 " + checkedStatements);
            assertTrue(sysdateStatements >= entry.getValue(),
                    mapper.getSimpleName() + " 应至少 " + entry.getValue() + " 处写入/领取语句统一为 sysdate()，实测 "
                            + sysdateStatements);
        }
    }

    @Test
    void dispatchMysqlJdbcUrlPinsSessionTimeZone() throws Exception
    {
        DispatchSource source = new DispatchSource();
        source.setDbType("MYSQL");
        source.setHost("10.0.0.1");
        source.setPort(3306);

        com.bory.dataproc.service.impl.DispatchSourceServiceImpl svc =
                new com.bory.dataproc.service.impl.DispatchSourceServiceImpl();
        // Q114 后 buildJdbcUrl 依赖注入的 JdbcUrlGuard；单测按默认配置（空清单=仅内网/环回放行）装配
        java.lang.reflect.Field guardField = com.bory.dataproc.service.impl.DispatchSourceServiceImpl.class
                .getDeclaredField("jdbcUrlGuard");
        guardField.setAccessible(true);
        guardField.set(svc, new com.bory.dataproc.support.JdbcUrlGuard(
                new com.bory.dataproc.config.JdbcGuardProperties()));

        Method build = com.bory.dataproc.service.impl.DispatchSourceServiceImpl.class
                .getDeclaredMethod("buildJdbcUrl", DispatchSource.class);
        build.setAccessible(true);
        String url = (String) build.invoke(svc, source);

        assertTrue(url.contains("connectionTimeZone=%2B08:00"),
                "调度源库 URL 应显式 connectionTimeZone=+08:00（数字偏移，避免源库 tz 表缺失）: " + url);
        assertTrue(url.contains("forceConnectionTimeZoneToSession=true"),
                "调度源库 URL 应强制会话时区，使源端 NOW()/SYSDATE() 落 +08:00: " + url);
        assertFalse(url.contains("serverTimezone"),
                "serverTimezone 为旧别名且不钉住 DB 会话，Q039 已弃用: " + url);
    }

    @Test
    void loadingBoryApplicationPinsJvmDefaultTimeZone() throws Exception
    {
        // 触发 BoryApplication 静态块（仅类加载，不启动 Spring 上下文）
        Class.forName("com.bory.BoryApplication");
        String explicit = System.getProperty("user.timezone", "");
        if (explicit.isEmpty())
        {
            // 未显式指定时应被固定为 Asia/Shanghai，与 DB 会话 +08:00 同口径；
            // 已显式传 -Duser.timezone 的环境（如 CI 容器）则尊重其选择。
            assertEquals("Asia/Shanghai", TimeZone.getDefault().getID(),
                    "JVM 默认时区应与 DB 会话口径一致（Asia/Shanghai）");
        }
        else
        {
            assertEquals(TimeZone.getTimeZone(explicit).getID(), TimeZone.getDefault().getID(),
                    "显式 -Duser.timezone 不应被静态块覆盖");
        }
    }
}
