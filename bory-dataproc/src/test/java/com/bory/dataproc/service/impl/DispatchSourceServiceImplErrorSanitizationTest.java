package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.config.JdbcGuardProperties;
import com.bory.dataproc.domain.DispatchSource;
import com.bory.dataproc.mapper.DispatchSourceMapper;
import com.bory.dataproc.support.JdbcUrlGuard;

/**
 * Q159/EXC-5.5-002：DispatchSourceServiceImpl 远程库/表/列查询异常脱敏。
 *
 * <p>旧实现 catch (Exception e) 把 e.getMessage() 直接拼进 ServiceException 返回前端，
 * 会带出驱动/连接细节与库表名；这里锁定只回通用步骤提示、原始异常进日志。</p>
 */
class DispatchSourceServiceImplErrorSanitizationTest
{
    private static final String SECRET_TYPE = "SECRET_TABLE_9F2";
    private static final String SECRET_DB = "secret_db_7D1";

    private DispatchSourceServiceImpl service;
    private DispatchSourceMapper sysSourceMapper;
    private Logger serviceLogger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new DispatchSourceServiceImpl();
        sysSourceMapper = mock(DispatchSourceMapper.class);
        setField("sysSourceMapper", sysSourceMapper);
        setField("jdbcUrlGuard", new JdbcUrlGuard(new JdbcGuardProperties()));
        // 用未受支持的库类型让 openRemote 在到达真实驱动前抛出带原始细节的异常
        when(sysSourceMapper.selectById(1L)).thenReturn(source());

        serviceLogger = (Logger) LoggerFactory.getLogger(DispatchSourceServiceImpl.class);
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

    @Test
    @DisplayName("selectRemoteDatabases: 异常明细不回显业务提示，根因连同 sourceId 进日志")
    void selectRemoteDatabasesSanitizesFailureDetail()
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.selectRemoteDatabases(1L));
        String msg = ex.getMessage();
        assertTrue(msg.contains("查询数据库列表失败"), msg);
        assertFalse(msg.contains(SECRET_TYPE), msg);
        assertFalse(msg.contains("不支持的数据库类型"), msg);
        assertRootCauseLogged();
        assertLoggedContext("sourceId=1");
    }

    @Test
    @DisplayName("selectRemoteTables: 异常明细与库名不回显，根因连同 sourceId/database 进日志")
    void selectRemoteTablesSanitizesFailureDetail()
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.selectRemoteTables(1L, SECRET_DB));
        String msg = ex.getMessage();
        assertTrue(msg.contains("查询远程表失败"), msg);
        assertFalse(msg.contains(SECRET_TYPE), msg);
        assertFalse(msg.contains(SECRET_DB), msg);
        assertFalse(msg.contains("不支持的数据库类型"), msg);
        assertRootCauseLogged();
        assertLoggedContext(SECRET_DB);
    }

    @Test
    @DisplayName("selectRemoteTableColumns: 异常明细、库名与表名不回显，根因进日志")
    void selectRemoteTableColumnsSanitizesFailureDetail()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.selectRemoteTableColumns(1L, SECRET_DB, SECRET_TYPE));
        String msg = ex.getMessage();
        assertTrue(msg.contains("查询远程列信息失败"), msg);
        assertFalse(msg.contains(SECRET_TYPE), msg);
        assertFalse(msg.contains(SECRET_DB), msg);
        assertFalse(msg.contains("不支持的数据库类型"), msg);
        assertRootCauseLogged();
        assertLoggedContext("tableName=" + SECRET_TYPE);
    }

    private DispatchSource source()
    {
        DispatchSource s = new DispatchSource();
        s.setId(1L);
        s.setName("测试源");
        s.setDbType(SECRET_TYPE);
        s.setHost("10.0.0.1");
        s.setPort(3306);
        s.setUserName("reader");
        s.setPassword("pwd");
        return s;
    }

    private void assertRootCauseLogged()
    {
        boolean found = appender.list.stream().anyMatch(ev -> ev.getThrowableProxy() != null
                && String.valueOf(ev.getThrowableProxy().getMessage()).contains("不支持的数据库类型"));
        assertTrue(found, "原始异常及堆栈应保留在日志中: " + appender.list);
    }

    private void assertLoggedContext(String context)
    {
        boolean found = appender.list.stream().anyMatch(ev -> ev.getThrowableProxy() != null
                && ev.getFormattedMessage().contains(context));
        assertTrue(found, "日志应带排障上下文[" + context + "]: " + appender.list);
    }

    private void setField(String name, Object value) throws Exception
    {
        Field f = DispatchSourceServiceImpl.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(service, value);
    }
}
