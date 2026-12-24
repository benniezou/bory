package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
import java.sql.DatabaseMetaData;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.dataproc.config.DispatchSyncSettings;
import com.bory.dataproc.domain.dto.DataMappingRequest;
import com.bory.dataproc.domain.dto.SqlExecuteRequest;
import com.bory.dataproc.domain.dto.SqlExecuteResult;

/**
 * C-04 dataproc ・ DispatchSqlExecutorService 异常日志切片：
 * 失败/降级路径保留上下文与异常堆栈，原有返回值、失败标志、回退/计数语义不变。
 */
class DispatchSqlExecutorC04ExceptionLoggingTest
{
    private final Map<Logger, ListAppender<ILoggingEvent>> appenders = new HashMap<>();

    @AfterEach
    void detachLoggers()
    {
        for (Map.Entry<Logger, ListAppender<ILoggingEvent>> e : appenders.entrySet())
        {
            e.getKey().detachAppender(e.getValue());
            e.getValue().stop();
        }
        appenders.clear();
    }

    private ListAppender<ILoggingEvent> logs()
    {
        Logger logger = (Logger) LoggerFactory.getLogger(DispatchSqlExecutorService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        appenders.put(logger, appender);
        return appender;
    }

    private static void assertLog(ListAppender<ILoggingEvent> appender, Level level,
                                  String messagePart, Class<? extends Throwable> throwableType)
    {
        ILoggingEvent event = appender.list.stream()
                .filter(e -> e.getLevel() == level && e.getFormattedMessage().contains(messagePart))
                .findFirst().orElse(null);
        assertNotNull(event, "缺少日志[" + level + " " + messagePart + "]，实际: " + appender.list);
        assertNotNull(event.getThrowableProxy(), "日志必须携带异常堆栈: " + event.getFormattedMessage());
        assertEquals(throwableType.getName(), event.getThrowableProxy().getClassName(),
                "异常类型不符: " + event.getFormattedMessage());
    }

    private static DispatchSqlExecutorService newService() throws Exception
    {
        DispatchSqlExecutorService service = new DispatchSqlExecutorService();
        setField(service, "settings", mock(DispatchSyncSettings.class));
        setField(service, "credentialCipher", new CredentialCipher(""));
        return service;
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static Object invoke(Object target, String name, int paramCount, Object... args) throws Exception
    {
        Method m = findMethod(name, paramCount);
        try
        {
            return m.invoke(target, args);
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

    @Test
    @DisplayName("listDataSources: 主数据源 Bean 不可用返回空列表并 warn 带堆栈")
    void listDataSourcesMasterBeanFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        try (MockedStatic<SpringUtils> mocked = mockStatic(SpringUtils.class))
        {
            mocked.when(() -> SpringUtils.getBean("masterDataSource"))
                    .thenThrow(new RuntimeException("no master bean"));
            assertTrue(service.listDataSources().isEmpty());
        }
        assertLog(logs, Level.WARN, "主数据源不可用，数据源列表返回空", RuntimeException.class);
    }

    @Test
    @DisplayName("listDataSources: 查询数据源列表失败返回空列表并 warn 带堆栈")
    void listDataSourcesQueryFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        DataSource master = mock(DataSource.class);
        when(master.getConnection()).thenThrow(new SQLException("conn boom"));
        try (MockedStatic<SpringUtils> mocked = mockStatic(SpringUtils.class))
        {
            mocked.when(() -> SpringUtils.getBean("masterDataSource")).thenReturn(master);
            assertTrue(service.listDataSources().isEmpty());
        }
        assertLog(logs, Level.WARN, "查询数据源列表失败", SQLException.class);
    }

    @Test
    @DisplayName("uniqueSingleColumns: 读取唯一索引失败返回空集并 warn 带库表与堆栈")
    void uniqueSingleColumnsFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        Object si = sourceInfo("SRC_T", "UNKNOWN", "jdbc:unknown://x");

        Object result = invoke(service, "uniqueSingleColumns", 3, si, "db1", "t1");
        assertTrue(((Set<?>) result).isEmpty());
        assertLog(logs, Level.WARN, "[DI] 读取目标表唯一索引失败(db1.t1)", ServiceException.class);
    }

    @Test
    @DisplayName("executeSql: SQL 异常返回失败结果并 error 带 source/database 与堆栈")
    void executeSqlFailureLogsError() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        DataSource master = masterWithSource("SRC_T", "jdbc:mysql://10.0.0.1:3306/db_x", null);
        Connection targetConn = mock(Connection.class);
        doThrow(new SQLException("setCatalog boom")).when(targetConn).setCatalog("db_x");
        SqlExecuteRequest request = new SqlExecuteRequest();
        request.setSourceName("SRC_T");
        request.setDatabaseName("db_x");
        request.setSql("SELECT 1");
        request.setReadOnly(true);

        SqlExecuteResult result;
        Driver driver = new FakeDriver(targetConn);
        DriverManager.registerDriver(driver);
        try (MockedStatic<SpringUtils> mocked = mockStatic(SpringUtils.class))
        {
            mocked.when(() -> SpringUtils.getBean("masterDataSource")).thenReturn(master);
            result = service.executeSql(request);
        }
        finally
        {
            DriverManager.deregisterDriver(driver);
        }
        assertEquals(Boolean.FALSE, result.getSuccess());
        assertEquals("setCatalog boom", result.getErrorMsg());
        assertLog(logs, Level.ERROR, "SQL执行失败: sourceName=SRC_T, databaseName=db_x",
                SQLException.class);
    }

    @Test
    @DisplayName("preflightViewSql: 数据源暂不可达跳过预检返回 null 并 warn 带堆栈")
    void preflightViewSqlUnreachableLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        DataSource master = masterWithSource("SRC_T", "jdbc:unknown://x", null);
        try (MockedStatic<SpringUtils> mocked = mockStatic(SpringUtils.class))
        {
            mocked.when(() -> SpringUtils.getBean("masterDataSource")).thenReturn(master);
            assertNull(service.preflightViewSql("SRC_T", "db1", "SELECT 1"));
        }
        assertLog(logs, Level.WARN, "视图保存预检跳过(数据源暂不可达)[SRC_T]:", ServiceException.class);
    }

    @Test
    @DisplayName("writeAndCommit: 提交失败且回滚失败均保留异常堆栈，返回失败语义不变")
    void writeAndCommitFailureAndRollbackFailureLog() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        Connection conn = mock(Connection.class);
        doThrow(new SQLException("commit boom")).when(conn).commit();
        doThrow(new SQLException("rollback boom")).when(conn).rollback();
        Object ctx = newWriteCtx("t_tbl", "INSERT", new HashSet<>());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> invoke(service, "writeAndCommit", 6,
                        conn, ctx, new ArrayList<>(), new ArrayList<>(), 2, 150));
        assertTrue(ex.getMessage().contains("已提交 2 批 / 150 行"));
        assertLog(logs, Level.WARN,
                "[数据映射] 目标库回滚失败，保留原始写入异常: targetTable=t_tbl", SQLException.class);
        assertLog(logs, Level.ERROR,
                "[数据映射] 写入提交失败: targetTable=t_tbl, committedBatches=2, committedRows=150",
                SQLException.class);
    }

    @Test
    @DisplayName("isCancelRequested: 取消信号异常按未取消处理并 warn 带堆栈")
    void isCancelRequestedFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        DataMappingRequest request = new DataMappingRequest();
        request.setCancelSignal(() -> {
            throw new RuntimeException("signal boom");
        });

        assertEquals(Boolean.FALSE, invoke(service, "isCancelRequested", 1, request));
        assertLog(logs, Level.WARN, "[数据映射] 查询取消信号失败，按未取消处理", RuntimeException.class);
    }

    @Test
    @DisplayName("notifyProgress: 进度回调异常不打断同步并 warn 带阶段计数与堆栈")
    void notifyProgressFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        DataMappingRequest request = new DataMappingRequest();
        request.setProgressListener(p -> {
            throw new RuntimeException("listener boom");
        });

        invoke(service, "notifyProgress", 8, request, "READING", 1, 2, 3, 4, "wm", 5L);
        assertLog(logs, Level.WARN,
                "[DI] 进度回调异常: phase=READING, rowsRead=1, written=2", RuntimeException.class);
    }

    @Test
    @DisplayName("cmpWm: NUMBER 解析失败退回字典序并 warn 带 wmType 与堆栈")
    void cmpWmFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();

        assertEquals("x".compareTo("1"), invoke(service, "cmpWm", 3, "x", "1", "NUMBER"));
        assertLog(logs, Level.WARN,
                "[数据映射] 水位比较解析失败，退回字典序: wmType=NUMBER", NumberFormatException.class);
    }

    @Test
    @DisplayName("wmBefore: NUMBER 解析失败返回 null 并 warn 带 wmType 与堆栈")
    void wmBeforeFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();

        assertNull(invoke(service, "wmBefore", 2, "x", "NUMBER"));
        assertLog(logs, Level.WARN,
                "[数据映射] 水位数值解析失败，无法回退一档: wmType=NUMBER", NumberFormatException.class);
    }

    @Test
    @DisplayName("executeQuery: COUNT 查询失败保留结果集并 warn 带 source/database 与堆栈")
    void executeQueryCountFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        Connection conn = mock(Connection.class);
        Statement stmt1 = mock(Statement.class);
        Statement stmt2 = mock(Statement.class);
        ResultSet rs1 = mock(ResultSet.class);
        ResultSetMetaData meta = mock(ResultSetMetaData.class);
        when(conn.createStatement()).thenReturn(stmt1, stmt2);
        when(stmt1.executeQuery(anyString())).thenReturn(rs1);
        when(rs1.getMetaData()).thenReturn(meta);
        when(meta.getColumnCount()).thenReturn(1);
        when(meta.getColumnLabel(1)).thenReturn("a");
        when(rs1.next()).thenReturn(true, false);
        when(rs1.getObject(1)).thenReturn("v");
        when(stmt2.executeQuery(anyString())).thenThrow(new SQLException("count boom"));
        SqlExecuteRequest request = new SqlExecuteRequest();
        request.setSourceName("SRC");
        request.setDatabaseName("DB");
        request.setSql("SELECT a FROM t");
        request.setPageNum(1);
        request.setPageSize(10);
        SqlExecuteResult result = new SqlExecuteResult();

        invoke(service, "executeQuery", 5, conn, "SELECT a FROM t", request, result, "mysql");

        assertEquals(Boolean.TRUE, result.getSuccess());
        assertEquals(List.of("a"), result.getColumns());
        assertEquals(1, result.getRows().size());
        assertEquals(1L, result.getTotal());
        assertLog(logs, Level.WARN, "COUNT查询失败: sourceName=SRC, databaseName=DB",
                SQLException.class);
    }

    @Test
    @DisplayName("resolveRequestOperatorId: 无登录态返回 null 并 warn 带堆栈")
    void resolveRequestOperatorIdFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        DataMappingRequest request = new DataMappingRequest();
        request.setOperatorId(null);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenThrow(new RuntimeException("no auth"));
            assertNull(invoke(service, "resolveRequestOperatorId", 1, request));
        }
        assertLog(logs, Level.WARN, "[数据映射] 获取当前登录用户ID失败，按无操作人处理",
                RuntimeException.class);
    }

    @Test
    @DisplayName("groupAndWrite: savepoint 能力探测失败退化逐行并 warn 带堆栈，计数准确")
    void groupAndWriteSupportsSavepointFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        Connection conn = mock(Connection.class);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.getMetaData()).thenThrow(new SQLException("meta boom"));
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeUpdate()).thenReturn(1);
        Object ctx = writeCtx("INSERT", List.of("id"), null, Set.of("id", "org_name"), false);
        int[] counters = new int[] { 0, 0 };
        List<String> errors = new ArrayList<>();

        invoke(service, "groupAndWrite", 7, conn, ctx, twoRows(), counters, errors, false, false);

        assertEquals(2, counters[0]);
        assertEquals(0, counters[1]);
        assertLog(logs, Level.WARN,
                "[数据映射] 读取保存点支持能力失败，按不支持处理: targetTable=hr_org", SQLException.class);
    }

    @Test
    @DisplayName("groupAndWrite: 批次返回行数不一致回滚保存点失败仍 warn 带堆栈并退化逐行成功")
    void groupAndWriteBatchLengthMismatchRollbackFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        Connection conn = connectionWithSavepoint(true);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeBatch()).thenReturn(new int[] { 1 });
        when(ps.executeUpdate()).thenReturn(1);
        doThrow(new SQLException("rollback sp boom")).when(conn).rollback(any(Savepoint.class));
        Object ctx = writeCtx("UPDATE", List.of("id"), "id", Set.of("id", "org_name"), true);
        int[] counters = new int[] { 0, 0 };
        List<String> errors = new ArrayList<>();

        invoke(service, "groupAndWrite", 7, conn, ctx, twoRows(), counters, errors, false, true);

        assertEquals(2, counters[0]);
        assertEquals(0, counters[1]);
        assertLog(logs, Level.WARN,
                "[数据映射] 回滚保存点失败，保留原始批次判定: targetTable=hr_org", SQLException.class);
    }

    @Test
    @DisplayName("groupAndWrite: 批提交失败回滚保存点失败仍 warn 带堆栈并退化逐行成功")
    void groupAndWriteBatchErrorRollbackFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        Connection conn = connectionWithSavepoint(true);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeBatch()).thenThrow(new SQLException("batch boom"));
        when(ps.executeUpdate()).thenReturn(1);
        doThrow(new SQLException("rollback sp boom")).when(conn).rollback(any(Savepoint.class));
        Object ctx = writeCtx("INSERT", List.of("id"), null, Set.of("id", "org_name"), false);
        int[] counters = new int[] { 0, 0 };
        List<String> errors = new ArrayList<>();

        invoke(service, "groupAndWrite", 7, conn, ctx, twoRows(), counters, errors, false, false);

        assertEquals(2, counters[0]);
        assertEquals(0, counters[1]);
        assertLog(logs, Level.WARN,
                "[数据映射] 回滚保存点失败，保留原始写入异常: targetTable=hr_org", SQLException.class);
    }

    @Test
    @DisplayName("groupAndWrite: 释放保存点失败按成功计并 warn 带堆栈")
    void groupAndWriteReleaseSavepointFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchSqlExecutorService service = newService();
        Connection conn = connectionWithSavepoint(true);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeBatch()).thenReturn(new int[] { 1, 1 });
        doThrow(new SQLException("release boom")).when(conn).releaseSavepoint(any(Savepoint.class));
        Object ctx = writeCtx("INSERT", List.of("id"), null, Set.of("id", "org_name"), false);
        int[] counters = new int[] { 0, 0 };
        List<String> errors = new ArrayList<>();

        invoke(service, "groupAndWrite", 7, conn, ctx, twoRows(), counters, errors, false, false);

        assertEquals(2, counters[0]);
        assertEquals(0, counters[1]);
        assertTrue(errors.isEmpty());
        assertLog(logs, Level.WARN, "[数据映射] 释放保存点失败: targetTable=hr_org", SQLException.class);
    }

    // ---------- helpers ----------

    private static DataSource masterWithSource(String code, String jdbcUrl, String dbType) throws Exception
    {
        DataSource master = mock(DataSource.class);
        Connection masterConn = mock(Connection.class);
        PreparedStatement masterPs = mock(PreparedStatement.class);
        when(master.getConnection()).thenReturn(masterConn);
        when(masterConn.prepareStatement(anyString())).thenReturn(masterPs);
        when(masterPs.executeQuery()).thenAnswer(inv -> {
            ResultSet rs = mock(ResultSet.class);
            when(rs.next()).thenReturn(true, false);
            when(rs.getString("code")).thenReturn(code);
            when(rs.getString("name")).thenReturn("测试数据源");
            when(rs.getString("db_type")).thenReturn(dbType);
            when(rs.getString("host")).thenReturn("10.0.0.1");
            when(rs.getInt("port")).thenReturn(3306);
            when(rs.wasNull()).thenReturn(false);
            when(rs.getString("user_name")).thenReturn("reader");
            when(rs.getString("password")).thenReturn("pwd");
            when(rs.getString("jdbc_url")).thenReturn(jdbcUrl);
            when(rs.getString("db_link_name")).thenReturn(null);
            return rs;
        });
        return master;
    }

    private static Object sourceInfo(String code, String dbType, String jdbcUrl) throws Exception
    {
        Class<?> siClass = Class.forName("com.bory.dataproc.service.impl.DispatchSqlExecutorService$SourceInfo");
        var ctor = siClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object si = ctor.newInstance();
        setField(si, "code", code);
        setField(si, "dbType", dbType);
        setField(si, "jdbcUrl", jdbcUrl);
        return si;
    }

    private static Object newWriteCtx(String table, String op, Set<String> knownCols) throws Exception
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

    private static Object writeCtx(String op, List<String> keys, String idCol,
                                   Set<String> knownCols, boolean keyed) throws Exception
    {
        Class<?> ctxClass = Class.forName("com.bory.dataproc.service.impl.DispatchSqlExecutorService$WriteCtx");
        var ctor = ctxClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object ctx = ctor.newInstance();
        setField(ctx, "table", "hr_org");
        setField(ctx, "op", op);
        setField(ctx, "knownCols", knownCols);
        setField(ctx, "autoAdd", false);
        setField(ctx, "keyed", keyed);
        setField(ctx, "effKey", String.join(",", keys));
        setField(ctx, "effKeys", keys);
        setField(ctx, "idCol", idCol);
        setField(ctx, "mysql", true);
        setField(ctx, "useOdku", false);
        return ctx;
    }

    private static Connection connectionWithSavepoint(boolean supports) throws Exception
    {
        Connection conn = mock(Connection.class);
        DatabaseMetaData meta = mock(DatabaseMetaData.class);
        when(conn.getMetaData()).thenReturn(meta);
        when(meta.supportsSavepoints()).thenReturn(supports);
        if (supports)
        {
            when(conn.setSavepoint()).thenReturn(mock(Savepoint.class));
        }
        return conn;
    }

    private static List<Map<String, Object>> twoRows()
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Object> r1 = new LinkedHashMap<>();
        r1.put("id", 1L);
        r1.put("org_name", "A");
        rows.add(r1);
        Map<String, Object> r2 = new LinkedHashMap<>();
        r2.put("id", 2L);
        r2.put("org_name", "B");
        rows.add(r2);
        return rows;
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
}
