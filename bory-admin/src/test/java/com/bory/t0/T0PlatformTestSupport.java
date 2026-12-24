package com.bory.t0;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import javax.sql.DataSource;

import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BE-03.2.1.3.2 T0 — 真实 BORY 平台上下文的公共支撑（隔离闸门 + 装配面入口）。
 *
 * <p>这里是 T0 与 T1—T7 的本质区别：T1—T7 跑在 {@code SmokeTestApplication}
 * （自建 SqlSessionFactory 配置、原生 {@code PaginationInnerInterceptor}、无 MetaObjectHandler），
 * 本类跑在真正的 {@code BoryApplication} 上，装配面来自 bory-framework 的
 * {@code MybatisPlusConfig} / {@code BoryMetaObjectHandler} 与 application.yml 的 mybatis-plus 段。</p>
 *
 * <p>默认不执行：既需要 {@code -Dbory.t0=true}（条件注解，二次锁），也需要放行 {@code t0} tag
 * （发现阶段排除，{@code bory-admin/pom.xml} 的 {@code bory.test.excludedGroups}）——
 * 由 {@code scripts/quality-gates/t0-integration.sh} 两者一起给，并注入
 * T0_DB_PASSWORD / T0_TOKEN_SECRET / T0_SUPPLIER_BANK_KEY。
 * 只留条件注解不够：PER_CLASS 让 Spring 在条件判定前就加载上下文（2026-12-14 21:51 现场）。</p>
 */
@SpringBootTest
@ActiveProfiles({"druid", "t0"})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfSystemProperty(named = "bory.t0", matches = "true",
        disabledReason = "T0 需要隔离库 bory_t0 与一次性 Redis，仅由 t0-integration.sh 显式开启")
// 单靠上面的条件注解拦不住：PER_CLASS 让测试实例在条件判定前就被 SpringExtension 实例化并加载上下文，
// 所以默认构建（mvn clean verify / CI）必须按 tag 在发现阶段整类排除，见 bory-admin/pom.xml 的 surefire 段
@Tag("t0")
abstract class T0PlatformTestSupport {

    /** T0 专用隔离 companyId，清理语句以此为界，绝不波及其他数据 */
    protected static final long T0_COMPANY_ID = 9901214001L;

    /** 隔离库名，任何写库动作前必须核对 */
    protected static final String ISOLATED_CATALOG = "bory_t0";

    @Autowired
    protected SqlSessionFactory sqlSessionFactory;

    @Autowired
    protected ApplicationContext context;

    @Autowired
    protected Environment environment;

    /**
     * 隔离闸门：先证明「profile 装配正确 + 连接落在 bory_t0」，再允许任何一条写库语句执行。
     *
     * <p>之所以做成 @BeforeAll 而不是普通用例：一旦 .env 的生产 DB_URL 因为 profile
     * 优先级问题漏进来，这里就是唯一能挡住误写的地方。</p>
     */
    @BeforeAll
    void t0IsolationGuard() throws SQLException {
        List<String> active = Arrays.asList(environment.getActiveProfiles());
        assertTrue(active.containsAll(List.of("druid", "t0")),
                "T0 必须同时激活 druid（数据源定义档）与 t0（隔离覆盖档），实际 active=" + active);

        DataSource ds = requireDataSource();
        try (Connection conn = ds.getConnection()) {
            assertEquals(ISOLATED_CATALOG, conn.getCatalog(),
                    "T0 只允许连接隔离库 " + ISOLATED_CATALOG + "，实际 catalog=" + conn.getCatalog()
                            + "。若这里是 aerps/bory，说明 application-t0.yml 被 .env 覆盖，必须停止执行。");
        }
    }

    protected DataSource requireDataSource() {
        DataSource ds = sqlSessionFactory.getConfiguration().getEnvironment().getDataSource();
        assertNotNull(ds, "SqlSessionFactory 未绑定 DataSource，MyBatis-Plus 自动装配未生效");
        return ds;
    }

    protected MybatisPlusInterceptor platformInterceptor() {
        return context.getBean(MybatisPlusInterceptor.class);
    }

    protected List<InnerInterceptor> platformInnerInterceptors() {
        return platformInterceptor().getInterceptors();
    }

    protected MetaObjectHandler platformMetaObjectHandler() {
        return context.getBean(MetaObjectHandler.class);
    }

    /** 走原生 JDBC 做建数据/清数据：绕开实体映射，避免把断言建立在待验证的填充逻辑之上 */
    protected void update(String sql) {
        try (Connection conn = requireDataSource().getConnection(); Statement st = conn.createStatement()) {
            st.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException("T0 准备数据失败: " + sql, e);
        }
    }

    /** 物理清空本轮用例写入的行（隔离库内动作，不涉及逻辑删除标记） */
    protected void purgeT0Rows() {
        update("DELETE FROM hr_job_level WHERE company_id = " + T0_COMPANY_ID);
        update("DELETE FROM hr_shift WHERE company_id = " + T0_COMPANY_ID);
    }

    /** 按 companyId 物理清空任意张表：本轮用例写入范围与 {@link #T0_COMPANY_ID} 同界 */
    protected void purgeTables(List<String> tables) {
        tables.forEach(table -> {
            // hr_employee 已改为全局主档（无 company_id），T0 造数按专用工号清理
            if ("hr_employee".equals(table)) {
                update("DELETE FROM hr_employee WHERE code = 'T0_AW_EMP001'");
            } else {
                update("DELETE FROM " + table + " WHERE company_id = " + T0_COMPANY_ID);
            }
        });
    }

    /** 单行查询（列名小写 → 值）；查不到返回 null。断言 DB 真实落值时用它，别用实体回读 */
    protected Map<String, Object> queryRow(String sql) {
        try (Connection conn = requireDataSource().getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                return null;
            }
            Map<String, Object> row = new TreeMap<>();
            for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                row.put(rs.getMetaData().getColumnLabel(i).toLowerCase(), rs.getObject(i));
            }
            return row;
        } catch (SQLException e) {
            throw new IllegalStateException("T0 查询失败: " + sql, e);
        }
    }

    /** 异常链原文：MySQL 错误码往往藏在 cause 里，逐层拼出来才够断言 */
    protected static String stackTraceText(Throwable error) {
        StringBuilder sb = new StringBuilder();
        Throwable cursor = error;
        while (cursor != null) {
            sb.append(cursor.getClass().getName()).append(": ").append(cursor.getMessage()).append('\n');
            cursor = cursor.getCause() == cursor ? null : cursor.getCause();
        }
        return sb.toString();
    }

    /** 取异常链里带 SQL 错误码的那一行，作为报告证据原文 */
    protected static String firstMeaningfulLine(String trace) {
        for (String line : trace.split("\n")) {
            if (line.contains("1366")) {
                return line.trim();
            }
        }
        return trace.lines().findFirst().orElse(trace);
    }
}
