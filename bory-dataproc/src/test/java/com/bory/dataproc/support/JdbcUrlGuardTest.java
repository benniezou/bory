package com.bory.dataproc.support;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.config.JdbcGuardProperties;

/**
 * JDBC 连接护栏单测（Q114/BORY-12-0329）：
 * 危险参数拒绝、白名单外 scheme/host 拒绝、内网/显式放行路径通过、审计摘要不带凭据。
 */
class JdbcUrlGuardTest
{
    private static JdbcUrlGuard guard()
    {
        return new JdbcUrlGuard(new JdbcGuardProperties());
    }

    private static JdbcUrlGuard guard(List<String> hosts, List<String> cidrs)
    {
        JdbcGuardProperties props = new JdbcGuardProperties();
        props.setAllowedHosts(hosts);
        props.setAllowedCidrs(cidrs);
        return new JdbcUrlGuard(props);
    }

    private static String rejectMessage(JdbcUrlGuard guard, String url, String dbType)
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> guard.assertUrlAllowed(url, dbType));
        return ex.getMessage();
    }

    // ---------- 危险参数黑名单 ----------

    @Test
    @DisplayName("mysql 危险参数 autoDeserialize/queryInterceptors/allowLoadLocalInfile 一律拒绝")
    void rejectsDangerousMysqlParams()
    {
        JdbcUrlGuard g = guard();
        assertTrue(rejectMessage(g,
                "jdbc:mysql://10.0.0.1:3306/db?autoDeserialize=true", "MYSQL").contains("不被允许"));
        assertTrue(rejectMessage(g,
                "jdbc:mysql://10.0.0.1:3306/db?queryInterceptors=com.evil.Evil", "MYSQL").contains("不被允许"));
        assertTrue(rejectMessage(g,
                "jdbc:mysql://10.0.0.1:3306/db?allowLoadLocalInfile=true", "MYSQL").contains("不被允许"));
        assertTrue(rejectMessage(g,
                "jdbc:mysql://10.0.0.1:3306/db?allowUrlInLocalInfile=true", "MYSQL").contains("不被允许"));
        assertTrue(rejectMessage(g,
                "jdbc:mysql://10.0.0.1:3306/db?allowMultiQueries=true", "MYSQL").contains("不被允许"));
    }

    @Test
    @DisplayName("postgresql socketFactory / 大写与编码绕道同样拒绝")
    void rejectsDangerousParamsEvaded()
    {
        JdbcUrlGuard g = guard();
        assertTrue(rejectMessage(g,
                "jdbc:postgresql://10.0.0.1:5432/db?socketFactory=com.evil.Evil", "POSTGRESQL").contains("不被允许"));
        // 大小写混写
        assertTrue(rejectMessage(g,
                "jdbc:mysql://10.0.0.1:3306/db?AUTOdeserialize=TrUe", "MYSQL").contains("不被允许"));
        // 百分号编码绕过（= 编码为 %3d）
        assertTrue(rejectMessage(g,
                "jdbc:mysql://10.0.0.1:3306/db?autoDeserialize%3dtrue", "MYSQL").contains("不被允许"));
        // 编码藏名（a 编码为 %61）
        assertTrue(rejectMessage(g,
                "jdbc:mysql://10.0.0.1:3306/db?%61utoDeserialize=true", "MYSQL").contains("不被允许"));
    }

    // ---------- scheme 白名单 ----------

    @Test
    @DisplayName("白名单外协议与子协议形态拒绝（h2 / loadbalance / TNS）")
    void rejectsSchemeOutsideWhitelist()
    {
        JdbcUrlGuard g = guard();
        assertTrue(rejectMessage(g, "jdbc:h2:mem:testdb", "MYSQL").contains("协议"));
        assertTrue(rejectMessage(g,
                "jdbc:mysql:loadbalance://10.0.0.1:3306,10.0.0.2:3306/db", "MYSQL").contains("形状"));
        assertTrue(rejectMessage(g, "not-a-jdbc-url", "MYSQL").contains("jdbc:"));
        // Oracle TNS 描述串主机不可校验
        assertTrue(rejectMessage(g,
                "jdbc:oracle:thin:@(DESCRIPTION=(ADDRESS=(HOST=10.0.0.1)))", "ORACLE").contains("TNS"));
    }

    @Test
    @DisplayName("URL 协议与登记 dbType 不一致拒绝")
    void rejectsSchemeDbTypeMismatch()
    {
        JdbcUrlGuard g = guard();
        assertTrue(rejectMessage(g, "jdbc:postgresql://10.0.0.1:5432/db", "MYSQL").contains("不一致"));
    }

    // ---------- host 白名单 ----------

    @Test
    @DisplayName("默认模式：内网/环回放行，公网与 169.254 元数据段拒绝")
    void defaultModeAllowsInternalOnly()
    {
        JdbcUrlGuard g = guard();
        assertDoesNotThrow(() -> g.assertUrlAllowed("jdbc:mysql://10.0.0.1:3306/db", "MYSQL"));
        assertDoesNotThrow(() -> g.assertUrlAllowed("jdbc:sqlserver://192.168.1.20:1433", "SQLSERVER"));
        assertDoesNotThrow(() -> g.assertUrlAllowed("jdbc:mysql://127.0.0.1:3306/db", "MYSQL"));
        assertDoesNotThrow(() -> g.assertUrlAllowed("jdbc:postgresql://172.16.5.5:5432/db", "POSTGRESQL"));
        assertTrue(rejectMessage(g, "jdbc:mysql://8.8.8.8:3306/db", "MYSQL").contains("网络范围"));
        assertTrue(rejectMessage(g, "jdbc:mysql://169.254.169.254:3306/db", "MYSQL").contains("网络范围"));
        assertTrue(rejectMessage(g, "jdbc:mysql://203.0.113.9:3306/db", "MYSQL").contains("网络范围"));
    }

    @Test
    @DisplayName("显式清单模式：登记主机放行（含公网），未登记一律拒绝")
    void strictModeUsesExplicitAllowList()
    {
        JdbcUrlGuard g = guard(List.of("db.example.com"), List.of());
        assertDoesNotThrow(() -> g.assertUrlAllowed("jdbc:mysql://db.example.com:3306/db", "MYSQL"));
        // 清单非空后进入默认拒绝模式：内网未登记主机也拒（收紧口径）
        assertTrue(rejectMessage(g, "jdbc:mysql://10.0.0.1:3306/db", "MYSQL").contains("允许清单"));

        JdbcUrlGuard byCidr = guard(List.of(), List.of("10.0.0.0/8"));
        assertDoesNotThrow(() -> byCidr.assertUrlAllowed("jdbc:mysql://10.9.9.9:3306/db", "MYSQL"));
        assertThrows(ServiceException.class,
                () -> byCidr.assertUrlAllowed("jdbc:mysql://11.0.0.1:3306/db", "MYSQL"));
    }

    @Test
    @DisplayName("host/port 拼接路径同样受主机白名单约束，端口非法拒绝")
    void hostPortPathIsGuarded()
    {
        JdbcUrlGuard g = guard();
        assertDoesNotThrow(() -> g.assertHostPortAllowed("MYSQL", "10.0.0.1", 3306));
        assertTrue(assertThrows(ServiceException.class,
                () -> g.assertHostPortAllowed("MYSQL", "8.8.8.8", 3306)).getMessage().contains("网络范围"));
        assertThrows(ServiceException.class, () -> g.assertHostPortAllowed("MYSQL", "10.0.0.1", null));
        assertThrows(ServiceException.class, () -> g.assertHostPortAllowed("MYSQL", "10.0.0.1", 0));
    }

    @Test
    @DisplayName("URL 内嵌凭据不影响校验，且不进审计摘要")
    void auditLabelStripsCredentials()
    {
        JdbcUrlGuard g = guard();
        JdbcUrlGuard.JdbcTarget t = g.assertUrlAllowed(
                "jdbc:mysql://root:secretPwd@10.0.0.1:3306/db?useSSL=true", "MYSQL");
        assertEquals("mysql://10.0.0.1:3306", t.label());
        String label = g.auditLabelOfUrl("jdbc:mysql://root:secretPwd@10.0.0.1:3306/db?useSSL=true", "MYSQL");
        assertFalse(label.contains("secretPwd"));
        assertFalse(label.contains("root"));
    }

    @Test
    @DisplayName("oracle thin host:port 形式在默认模式下放行")
    void oracleThinAllowed()
    {
        JdbcUrlGuard g = guard();
        assertDoesNotThrow(() -> g.assertUrlAllowed("jdbc:oracle:thin:@10.0.0.1:1521:ORCL", "ORACLE"));
        assertTrue(rejectMessage(g, "jdbc:oracle:thin:@203.0.113.9:1521/ORCL", "ORACLE").contains("网络范围"));
    }
}
