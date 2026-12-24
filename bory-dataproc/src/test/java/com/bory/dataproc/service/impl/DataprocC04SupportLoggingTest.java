package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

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
import com.bory.dataproc.config.JdbcGuardProperties;
import com.bory.dataproc.domain.DispatchRunError;
import com.bory.dataproc.domain.DispatchSource;
import com.bory.dataproc.domain.dto.DataMappingRequest;
import com.bory.dataproc.mapper.DispatchRunErrorMapper;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import com.bory.dataproc.support.JdbcUrlGuard;
import com.bory.dataproc.support.TargetLookupResolver;
import com.bory.weaver.util.WeaverAuditSupport;

/**
 * C-04 dataproc 小文件异常日志切片：失败路径必须保留上下文与异常堆栈，且继续按原语义降级。
 */
class DataprocC04SupportLoggingTest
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

    private ListAppender<ILoggingEvent> logsOf(Class<?> type)
    {
        Logger logger = (Logger) LoggerFactory.getLogger(type);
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

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static Object invoke(Object target, String name, Class<?>[] parameterTypes, Object... args) throws Exception
    {
        Method m = target.getClass().getDeclaredMethod(name, parameterTypes);
        m.setAccessible(true);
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

    @Test
    @DisplayName("DispatchSyncSettings: 整数参数脏值回落默认值并 warn 带堆栈")
    void syncSettingsIntParseFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logsOf(DispatchSyncSettings.class);
        DispatchSyncSettings settings = new DispatchSyncSettings();
        Map<String, String> cache = new HashMap<>();
        cache.put(DispatchSyncSettings.KEY_CACHE_TTL, "abc");
        setField(settings, "cache", cache);
        setField(settings, "cacheAt", System.currentTimeMillis());

        assertEquals(300_000L, settings.cacheTtlMs());
        assertLog(logs, Level.WARN,
                "DI 参数整数值解析失败，使用默认值: key=di.cache.ttl, default=300",
                NumberFormatException.class);
    }

    @Test
    @DisplayName("DispatchSyncSettings: 主数据源 Bean 不可用回落默认值并 warn 带堆栈")
    void syncSettingsMasterBeanFailureLogsWarn()
    {
        ListAppender<ILoggingEvent> logs = logsOf(DispatchSyncSettings.class);
        try (MockedStatic<SpringUtils> mocked = mockStatic(SpringUtils.class))
        {
            mocked.when(() -> SpringUtils.getBean("masterDataSource"))
                    .thenThrow(new RuntimeException("no master bean"));
            DispatchSyncSettings settings = new DispatchSyncSettings();
            assertFalse(settings.cacheEnabled());
        }
        assertLog(logs, Level.WARN,
                "主数据源不可用，DI 参数取默认值: bean=masterDataSource",
                RuntimeException.class);
    }

    @Test
    @DisplayName("DispatchSyncSettings: 读取 sys_config 失败回落默认值并 warn 带堆栈")
    void syncSettingsQueryFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logsOf(DispatchSyncSettings.class);
        DataSource master = mock(DataSource.class);
        when(master.getConnection()).thenThrow(new SQLException("conn boom"));
        try (MockedStatic<SpringUtils> mocked = mockStatic(SpringUtils.class))
        {
            mocked.when(() -> SpringUtils.getBean("masterDataSource")).thenReturn(master);
            DispatchSyncSettings settings = new DispatchSyncSettings();
            assertEquals(90, settings.runlogKeepDays());
        }
        assertLog(logs, Level.WARN, "读取 DI 参数失败，使用默认值", SQLException.class);
    }

    @Test
    @DisplayName("DispatchLogServiceImpl.insertRunErrors: 落 error 明细失败不盖住同步结果，warn 带堆栈")
    void insertRunErrorsFailureLogsWarn()
    {
        ListAppender<ILoggingEvent> logs = logsOf(DispatchLogServiceImpl.class);
        DispatchLogServiceImpl service = new DispatchLogServiceImpl();
        DispatchRunErrorMapper mapper = mock(DispatchRunErrorMapper.class);
        when(mapper.insert(any(DispatchRunError.class))).thenThrow(new RuntimeException("insert boom"));
        try
        {
            setField(service, "diRunErrorMapper", mapper);
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
        DataMappingRequest request = new DataMappingRequest();
        request.dropRow("LOOKUP_MISS", "key-1", "miss", "{}");

        assertEquals(0, service.insertRunErrors(7L, request.getRowErrors()));
        assertLog(logs, Level.WARN,
                "落 dat_run_error 失败(run_log_id=7, row_key=key-1)", RuntimeException.class);
    }

    @Test
    @DisplayName("TargetLookupResolver: 预载失败 warn + 逐键反查失败 error 均带堆栈，未命中原因保持原语义")
    void targetLookupResolverFailureLogsWarnAndError()
    {
        ListAppender<ILoggingEvent> logs = logsOf(TargetLookupResolver.class);
        IDispatchSqlExecutorService sqlExecutor = mock(IDispatchSqlExecutorService.class);
        when(sqlExecutor.lookupRows(anyString(), anyString(), anyString(), anyList(), anyInt()))
                .thenThrow(new RuntimeException("lookup db down"));
        TargetLookupResolver resolver = new TargetLookupResolver(sqlExecutor, "SRC", "db1",
                TargetLookupResolver.parse("SELECT id FROM material_material WHERE code = {part}"));
        Map<String, Object> row = new HashMap<>();
        row.put("part", "P001");

        assertNull(resolver.lookup(row));
        assertTrue(resolver.lastMissReason().contains("反查目标库失败: lookup db down"));
        assertLog(logs, Level.WARN,
                "LOOKUP 预载目标表失败，退化为逐键查询: sourceName=SRC, databaseName=db1, table=material_material",
                RuntimeException.class);
        assertLog(logs, Level.ERROR,
                "LOOKUP 反查目标库失败: sourceName=SRC, databaseName=db1, table=material_material",
                RuntimeException.class);
    }

    @Test
    @DisplayName("WeaverAuditSupport: 无登录态取操作人返回 null 并 warn 带堆栈")
    void weaverAuditSupportNoLoginLogsWarn()
    {
        ListAppender<ILoggingEvent> logs = logsOf(WeaverAuditSupport.class);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenThrow(new ServiceException("no login"));
            mocked.when(SecurityUtils::getUsername).thenThrow(new ServiceException("no login"));
            assertNull(WeaverAuditSupport.currentOperatorId());
            assertNull(WeaverAuditSupport.currentOperatorName());
        }
        assertLog(logs, Level.WARN, "获取当前登录用户ID失败，按无登录态处理", ServiceException.class);
        assertLog(logs, Level.WARN, "获取当前登录用户名失败，按无操作人处理", ServiceException.class);
    }

    @Test
    @DisplayName("DispatchSourceServiceImpl.currentOperator: 无登录态回落 anonymous 并 warn 带堆栈")
    void sourceCurrentOperatorFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logsOf(DispatchSourceServiceImpl.class);
        DispatchSourceServiceImpl service = new DispatchSourceServiceImpl();
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenThrow(new RuntimeException("no auth"));
            assertEquals("anonymous",
                    invoke(service, "currentOperator", new Class<?>[0]));
        }
        assertLog(logs, Level.WARN, "获取当前登录用户失败，按 anonymous 处理", RuntimeException.class);
    }

    @Test
    @DisplayName("DispatchSourceServiceImpl.safeTargetLabel: 摘要失败退化为 dbType 并 warn 带堆栈")
    void sourceSafeTargetLabelFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logsOf(DispatchSourceServiceImpl.class);
        DispatchSourceServiceImpl service = new DispatchSourceServiceImpl();
        JdbcUrlGuard guard = mock(JdbcUrlGuard.class);
        setField(service, "jdbcUrlGuard", guard);
        DispatchSource source = new DispatchSource();
        source.setDbType("MYSQL");
        source.setJdbcUrl("jdbc:mysql://10.0.0.1:3306/db");
        when(guard.auditLabelOfUrl("jdbc:mysql://10.0.0.1:3306/db", "MYSQL"))
                .thenThrow(new RuntimeException("label boom"));

        Object label = invoke(service, "safeTargetLabel",
                new Class<?>[] { DispatchSource.class, String.class },
                source, "jdbc:mysql://10.0.0.1:3306/db");

        assertEquals("dbType=MYSQL", label);
        assertLog(logs, Level.WARN, "生成目标摘要失败，退化为数据库类型: dbType=MYSQL", RuntimeException.class);
    }

    @Test
    @DisplayName("DispatchSourceServiceImpl.testConnection: 连接失败错误日志带 operator/target 与异常堆栈，返回失败语义不变")
    void sourceTestConnectionFailureLogsError() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logsOf(DispatchSourceServiceImpl.class);
        DispatchSourceServiceImpl service = new DispatchSourceServiceImpl();
        setField(service, "jdbcUrlGuard", new JdbcUrlGuard(new JdbcGuardProperties()));
        setField(service, "jdbcGuardProperties", new JdbcGuardProperties());
        setField(service, "credentialCipher", new CredentialCipher(""));
        setField(service, "sysSourceMapper", mock(com.bory.dataproc.mapper.DispatchSourceMapper.class));

        DispatchSource source = new DispatchSource();
        source.setDbType("DAMENG");
        source.setHost("127.0.0.1");
        source.setPort(5236);
        source.setUserName("u");
        source.setPassword("p");

        Map<String, Object> result;
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            result = service.testConnection(source);
        }

        assertEquals(Boolean.FALSE, result.get("success"));
        assertTrue(String.valueOf(result.get("message")).startsWith("连接失败"));
        assertLog(logs, Level.ERROR, "测试连接失败: operator=tester, target=dameng://127.0.0.1:5236",
                ServiceException.class);
    }
}
