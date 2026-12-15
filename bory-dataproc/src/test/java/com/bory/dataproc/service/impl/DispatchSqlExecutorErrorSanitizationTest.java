package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.dataproc.config.DispatchSyncSettings;
import com.bory.dataproc.domain.dto.DataMappingRequest;

/**
 * Q159/EXC-5.5-002：数据同步 SQL 异常脱敏。
 *
 * <p>原实现把目标表名/库名/数据源编码与 SQLException.getMessage() 直接拼进 ServiceException
 * 回显前端；此处锁定：业务异常只给不含表名/列名/SQL 与 DB 明细的通用可读提示，
 * 原始异常仍通过模块日志记录器带堆栈落盘，供排障使用。</p>
 */
class DispatchSqlExecutorErrorSanitizationTest
{
    private static final String RAW_SQL_ERROR =
            "Table 'secret_tbl_9f2' doesn't exist; SQL [SELECT * FROM secret_tbl_9f2 WHERE secret_col_5 = ?]";

    private DispatchSqlExecutorService service;
    private Logger serviceLogger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new DispatchSqlExecutorService();
        setField(service, "settings", mock(DispatchSyncSettings.class));
        setField(service, "credentialCipher", new CredentialCipher(""));
        serviceLogger = (Logger) LoggerFactory.getLogger(DispatchSqlExecutorService.class);
        appender = new ListAppender<>();
        appender.start();
        serviceLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown()
    {
        serviceLogger.detachAppender(appender);
        appender.stop();
    }

    // ---------- 主前提 13 处中的 DispatchSqlExecutorService 命中 ----------

    @Test
    @DisplayName("listDatabases: SQLException 明细与数据源编码不回显，根因进日志")
    void listDatabasesSanitizesSqlException() throws Exception
    {
        DataSource master = masterWithSource();
        Connection targetConn = mock(Connection.class);
        Statement targetStmt = mock(Statement.class);
        SQLException raw = sqlException();
        when(targetConn.createStatement()).thenReturn(targetStmt);
        when(targetStmt.executeQuery(anyString())).thenThrow(raw);

        withMasterAndDriver(master, targetConn, () -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.listDatabases("SRC_SECRET_CODE"));
            assertGenericMessage(ex, "查询数据库列表失败", "SRC_SECRET_CODE", "secret_db_7d1", "secret_tbl_9f2");
            assertRootCauseLogged(raw.getMessage());
        });
    }

    @Test
    @DisplayName("listTables: SQLException 明细与库名不回显，根因进日志")
    void listTablesSanitizesSqlException() throws Exception
    {
        DataSource master = masterWithSource();
        Connection targetConn = mock(Connection.class);
        SQLException raw = sqlException();
        when(targetConn.prepareStatement(anyString())).thenThrow(raw);

        withMasterAndDriver(master, targetConn, () -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.listTables("SRC_SECRET_CODE", "secret_db_7d1"));
            assertGenericMessage(ex, "查询表列表失败", "SRC_SECRET_CODE", "secret_db_7d1", "secret_tbl_9f2");
            assertRootCauseLogged(raw.getMessage());
            assertLoggedContext("secret_db_7d1");
        });
    }

    @Test
    @DisplayName("listTableColumns: SQLException 明细、库名与表名不回显，根因进日志")
    void listTableColumnsSanitizesSqlException() throws Exception
    {
        DataSource master = masterWithSource();
        Connection targetConn = mock(Connection.class);
        SQLException raw = sqlException();
        when(targetConn.prepareStatement(anyString())).thenThrow(raw);

        withMasterAndDriver(master, targetConn, () -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.listTableColumns("SRC_SECRET_CODE", "secret_db_7d1", "secret_tbl_9f2"));
            assertGenericMessage(ex, "查询列信息失败", "SRC_SECRET_CODE", "secret_db_7d1", "secret_tbl_9f2");
            assertRootCauseLogged(raw.getMessage());
            assertLoggedContext("secret_tbl_9f2");
        });
    }

    @Test
    @DisplayName("loadSource: 读取数据源配置 SQLException 不回显编码与 DB 明细，根因进日志")
    void loadSourceSanitizesSqlException() throws Exception
    {
        DataSource master = mock(DataSource.class);
        SQLException raw = sqlException();
        try
        {
            when(master.getConnection()).thenThrow(raw);
        }
        catch (SQLException e)
        {
            throw new AssertionError(e);
        }
        try (MockedStatic<SpringUtils> mocked = mockStatic(SpringUtils.class))
        {
            mocked.when(() -> SpringUtils.getBean("masterDataSource")).thenReturn(master);
            ServiceException ex = invokeExpectingServiceException("loadSource", 1, "SRC_SECRET_CODE");
            assertGenericMessage(ex, "读取数据源配置失败", "SRC_SECRET_CODE", "secret_db_7d1", "secret_tbl_9f2");
            assertRootCauseLogged(raw.getMessage());
            assertLoggedContext("sourceCode=SRC_SECRET_CODE");
        }
    }

    @Test
    @DisplayName("lookupRows: LOOKUP 反查 SQLException 不回显数据源/库名与 DB 明细，根因进日志")
    void lookupRowsSanitizesSqlException() throws Exception
    {
        DataSource master = masterWithSource();
        Connection targetConn = mock(Connection.class);
        SQLException raw = sqlException();
        when(targetConn.prepareStatement(anyString(), anyInt(), anyInt())).thenThrow(raw);

        withMasterAndDriver(master, targetConn, () -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.lookupRows("SRC_SECRET_CODE", "secret_db_7d1",
                            "SELECT v FROM secret_tbl_9f2 WHERE k = ?", List.of("k1"), 2));
            assertGenericMessage(ex, "LOOKUP 反查失败", "SRC_SECRET_CODE", "secret_db_7d1", "secret_tbl_9f2");
            assertRootCauseLogged(raw.getMessage());
        });
    }

    @Test
    @DisplayName("applyCatalog: 切换数据库 SQLException 不回显库名与 DB 明细，根因进日志")
    void applyCatalogSanitizesSqlException() throws Exception
    {
        Connection conn = mock(Connection.class);
        SQLException raw = sqlException();
        doThrow(raw).when(conn).setCatalog("secret_db_7d1");

        ServiceException ex = invokeExpectingServiceException("applyCatalog", 2, conn, "secret_db_7d1");
        assertGenericMessage(ex, "切换数据库失败", "secret_db_7d1", "secret_tbl_9f2");
        assertRootCauseLogged(raw.getMessage());
        assertLoggedContext("secret_db_7d1");
    }

    @Test
    @DisplayName("probeExistingKeys: 判重键探测 SQLException 不回显表名/列名与 DB 明细，根因进日志")
    void probeExistingKeysSanitizesSqlException() throws Exception
    {
        Connection conn = mock(Connection.class);
        SQLException raw = sqlException();
        when(conn.prepareStatement(anyString())).thenThrow(raw);
        Map<String, Object> row = new HashMap<>();
        row.put("secret_col_5", 123);

        ServiceException ex = invokeExpectingServiceException("probeExistingKeys", 4,
                conn, "secret_tbl_9f2", List.of("secret_col_5"), List.of(row));
        assertGenericMessage(ex, "探测目标判重键失败", "secret_tbl_9f2", "secret_col_5");
        assertRootCauseLogged(raw.getMessage());
        assertLoggedContext("secret_tbl_9f2");
    }

    @Test
    @DisplayName("writeAndCommit: 提交失败不回显目标表名与 DB 明细，保留已提交计数提示，根因进日志")
    void writeAndCommitSanitizesSqlException() throws Exception
    {
        Connection conn = mock(Connection.class);
        SQLException raw = sqlException();
        doThrow(raw).when(conn).commit();
        Object ctx = newWriteCtx("secret_tbl_9f2", "INSERT", new HashSet<>(List.of("secret_col_5")));

        ServiceException ex = invokeExpectingServiceException("writeAndCommit", 6,
                conn, ctx, new ArrayList<>(), new ArrayList<>(), 2, 150);
        String msg = ex.getMessage();
        assertTrue(msg.contains("数据映射写入失败"), msg);
        assertTrue(msg.contains("已提交 2 批 / 150 行"), msg);
        assertFalse(msg.contains("secret_tbl_9f2"), msg);
        assertFalse(msg.contains("secret_col_5"), msg);
        assertFalse(msg.contains("doesn't exist"), msg);
        assertRootCauseLogged(raw.getMessage());
        assertLoggedContext("secret_tbl_9f2");
    }

    @Test
    @DisplayName("sourceQueryMessage: 源查询异常不回显原话/表名/水位列名，仅保留通用步骤提示")
    void sourceQueryMessageSanitizesSqlExceptionText() throws Exception
    {
        SQLException raw = new SQLException(
                "Unknown column 'secret_wm_col_3' in 'where clause' at secret_tbl_9f2", "42S22");
        DataMappingRequest withWm = new DataMappingRequest();
        withWm.setWmColumn("secret_wm_col_3");
        String msgWithWm = (String) invokePrivate("sourceQueryMessage", 2, raw, withWm);
        assertTrue(msgWithWm.contains("源查询执行失败"), msgWithWm);
        assertTrue(msgWithWm.contains("增量标记列"), msgWithWm);
        assertFalse(msgWithWm.contains("secret_wm_col_3"), msgWithWm);
        assertFalse(msgWithWm.contains("secret_tbl_9f2"), msgWithWm);
        assertFalse(msgWithWm.contains("Unknown column"), msgWithWm);

        DataMappingRequest plain = new DataMappingRequest();
        String plainMsg = (String) invokePrivate("sourceQueryMessage", 2, raw, plain);
        assertTrue(plainMsg.contains("源查询执行失败"), plainMsg);
        assertFalse(plainMsg.contains("secret_tbl_9f2"), plainMsg);
        assertFalse(plainMsg.contains("Unknown column"), plainMsg);
        assertFalse(plainMsg.contains("secret_wm_col_3"), plainMsg);
    }

    @Test
    @DisplayName("ensureColumn: 自动补列失败不回显表名/列名与 DB 明细，根因进日志；重复列仍幂等")
    void ensureColumnSanitizesSqlException() throws Exception
    {
        Connection conn = mock(Connection.class);
        Statement st = mock(Statement.class);
        SQLException raw = new SQLException(
                "ALTER TABLE secret_tbl_9f2 failed: Unknown column 'secret_col_5'", "42S22");
        when(conn.createStatement()).thenReturn(st);
        when(st.executeUpdate(anyString())).thenThrow(raw);
        Set<String> known = new HashSet<>();
        Object ctx = newWriteCtx("secret_tbl_9f2", "INSERT", known);

        ServiceException ex = invokeExpectingServiceException("ensureColumn", 3, conn, ctx, "secret_col_5");
        assertGenericMessage(ex, "自动补列失败", "secret_tbl_9f2", "secret_col_5");
        assertRootCauseLogged(raw.getMessage());
        assertLoggedContext("secret_tbl_9f2");

        // 并发/重复补列仍按原语义幂等成功
        doThrow(new SQLException("Duplicate column name 'secret_col_5'")).when(st).executeUpdate(anyString());
        invokePrivate("ensureColumn", 3, conn, ctx, "secret_col_5");
        assertTrue(known.contains("secret_col_5"));
    }

    @Test
    @DisplayName("写入行级错误脱敏：errors 只收通用提示，表名与 SQL 原话仅进日志")
    void rowWriteErrorsAreSanitized() throws Exception
    {
        Connection conn = mock(Connection.class);
        SQLException raw = sqlException();
        when(conn.getMetaData()).thenThrow(new SQLException("metadata unavailable"));
        when(conn.prepareStatement(anyString())).thenThrow(raw);
        Set<String> known = new HashSet<>(List.of("secret_col_5"));
        Object ctx = newWriteCtx("secret_tbl_9f2", "INSERT", known);
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Object> row = new HashMap<>();
        row.put("secret_col_5", "v");
        rows.add(row);
        int[] counters = new int[2];
        List<String> errors = new ArrayList<>();

        invokePrivate("groupAndWrite", 7, conn, ctx, rows, counters, errors, false, false);

        assertEquals(1, counters[1]);
        assertEquals(1, errors.size());
        String msg = errors.get(0);
        assertTrue(msg.contains("目标表写入失败"), msg);
        assertFalse(msg.contains("secret_tbl_9f2"), msg);
        assertFalse(msg.contains("secret_col_5"), msg);
        assertFalse(msg.contains("doesn't exist"), msg);
        assertRootCauseLogged(raw.getMessage());
        assertLoggedContext("secret_tbl_9f2");
    }

    // ---------- helpers ----------

    private static SQLException sqlException()
    {
        return new SQLException(RAW_SQL_ERROR, "42S02");
    }

    private static DataSource masterWithSource() throws Exception
    {
        DataSource master = mock(DataSource.class);
        Connection masterConn = mock(Connection.class);
        PreparedStatement masterPs = mock(PreparedStatement.class);
        when(master.getConnection()).thenReturn(masterConn);
        when(masterConn.prepareStatement(anyString())).thenReturn(masterPs);
        when(masterPs.executeQuery()).thenAnswer(inv -> newSourceRow());
        return master;
    }

    /** dispatch_source 一行结果（db_type 为空：dbTypeOf 回落 mysql 分支，loadDriver 不做真实驱动类加载） */
    private static ResultSet newSourceRow() throws SQLException
    {
        ResultSet rs = mock(ResultSet.class);
        when(rs.next()).thenReturn(true, false);
        when(rs.getString("code")).thenReturn("SRC_SECRET_CODE");
        when(rs.getString("name")).thenReturn("测试数据源");
        // db_type 留空：dbTypeOf 回落 mysql 分支，同时 loadDriver("") 不触发驱动类加载
        when(rs.getString("db_type")).thenReturn(null);
        when(rs.getString("host")).thenReturn("10.0.0.1");
        when(rs.getInt("port")).thenReturn(3306);
        when(rs.wasNull()).thenReturn(false);
        when(rs.getString("user_name")).thenReturn("reader");
        when(rs.getString("password")).thenReturn("pwd");
        when(rs.getString("jdbc_url")).thenReturn("jdbc:mysql://10.0.0.1:3306/secret_db_7d1");
        when(rs.getString("db_link_name")).thenReturn(null);
        return rs;
    }

    /** 注册一个只接受 jdbc:mysql: 的假驱动，让 openConnection 拿到 mock 目标连接而不触网 */
    private void withMasterAndDriver(DataSource master, Connection targetConn, ThrowingAction action) throws Exception
    {
        Driver driver = new FakeDriver(targetConn);
        DriverManager.registerDriver(driver);
        try (MockedStatic<SpringUtils> mocked = mockStatic(SpringUtils.class))
        {
            mocked.when(() -> SpringUtils.getBean("masterDataSource")).thenReturn(master);
            action.run();
        }
        finally
        {
            DriverManager.deregisterDriver(driver);
        }
    }

    @FunctionalInterface
    private interface ThrowingAction
    {
        void run() throws Exception;
    }

    private static final class FakeDriver implements Driver
    {
        private final Connection connection;

        private FakeDriver(Connection connection)
        {
            this.connection = connection;
        }

        @Override
        public Connection connect(String url, Properties info)
        {
            return acceptsURL(url) ? connection : null;
        }

        @Override
        public boolean acceptsURL(String url)
        {
            return url != null && url.startsWith("jdbc:mysql://");
        }

        @Override
        public DriverPropertyInfo[] getPropertyInfo(String url, Properties info)
        {
            return new DriverPropertyInfo[0];
        }

        @Override
        public int getMajorVersion()
        {
            return 1;
        }

        @Override
        public int getMinorVersion()
        {
            return 0;
        }

        @Override
        public boolean jdbcCompliant()
        {
            return false;
        }

        @Override
        public java.util.logging.Logger getParentLogger()
        {
            return java.util.logging.Logger.getLogger("test");
        }
    }

    private static void assertGenericMessage(ServiceException ex, String expectedStep, String... secrets)
    {
        String msg = ex.getMessage();
        assertTrue(msg != null && msg.contains(expectedStep), "业务提示应保留步骤标识: " + msg);
        for (String secret : secrets)
        {
            assertFalse(msg.contains(secret), "业务提示不应包含敏感明细[" + secret + "]: " + msg);
        }
        assertFalse(msg.contains("SQLException"), msg);
        assertFalse(msg.contains("doesn't exist"), msg);
        assertFalse(msg.contains("secret_"), msg);
    }

    private void assertRootCauseLogged(String rawMessage)
    {
        boolean found = appender.list.stream().anyMatch(ev -> ev.getThrowableProxy() != null
                && String.valueOf(ev.getThrowableProxy().getMessage()).contains(rawMessage));
        assertTrue(found, "原始异常及堆栈应保留在日志中: " + appender.list);
    }

    private void assertLoggedContext(String context)
    {
        boolean found = appender.list.stream().anyMatch(ev -> ev.getThrowableProxy() != null
                && ev.getFormattedMessage().contains(context));
        assertTrue(found, "日志应带排障上下文[" + context + "]: " + appender.list);
    }

    private Object newWriteCtx(String table, String op, Set<String> knownCols) throws Exception
    {
        Class<?> ctxClass = Class.forName("com.bory.dataproc.service.impl.DispatchSqlExecutorService$WriteCtx");
        var ctor = ctxClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object ctx = ctor.newInstance();
        setField(ctx, "table", table);
        setField(ctx, "op", op);
        setField(ctx, "knownCols", knownCols);
        setField(ctx, "autoAdd", false);
        setField(ctx, "keyed", false);
        return ctx;
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private Object invokePrivate(String name, int paramCount, Object... args) throws Exception
    {
        Method m = findMethod(name, paramCount);
        try
        {
            return m.invoke(service, args);
        }
        catch (InvocationTargetException e)
        {
            Throwable cause = e.getCause();
            if (cause instanceof Exception)
            {
                throw (Exception) cause;
            }
            throw e;
        }
    }

    private ServiceException invokeExpectingServiceException(String name, int paramCount, Object... args) throws Exception
    {
        Method m = findMethod(name, paramCount);
        InvocationTargetException ite = assertThrows(InvocationTargetException.class, () -> m.invoke(service, args));
        assertInstanceOf(ServiceException.class, ite.getCause());
        return (ServiceException) ite.getCause();
    }

    private static Method findMethod(String name, int paramCount)
    {
        for (Method m : DispatchSqlExecutorService.class.getDeclaredMethods())
        {
            if (m.getName().equals(name) && m.getParameterCount() == paramCount)
            {
                m.setAccessible(true);
                return m;
            }
        }
        throw new IllegalArgumentException("未找到方法: " + name + "/" + paramCount);
    }
}
