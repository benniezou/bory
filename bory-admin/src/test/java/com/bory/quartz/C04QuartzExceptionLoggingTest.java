package com.bory.quartz;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.List;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.quartz.config.SchedulerInstanceGuard;
import com.bory.quartz.task.DataMappingTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

/**
 * C-04 切片的 bory-admin 侧测试：调度实例自检/心跳与数据映射参数异常保留上下文与异常堆栈。
 */
class C04QuartzExceptionLoggingTest
{
    @Test
    @DisplayName("调度实例自检失败：不影响调度，日志含前缀与原始异常堆栈")
    void startupCheckFailureLogsContextAndThrowable() throws Exception
    {
        SchedulerInstanceGuard guard = new SchedulerInstanceGuard();
        inject(guard, "schedulerEnabled", Boolean.TRUE);
        inject(guard, "serverPort", 18080);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);
        when(redis.scan(any(ScanOptions.class))).thenThrow(new IllegalStateException("redis 扫描失败"));
        inject(guard, "stringRedisTemplate", redis);

        ListAppender<ILoggingEvent> appender = attach(SchedulerInstanceGuard.class);
        try
        {
            guard.startupCheck();
        }
        finally
        {
            detach(SchedulerInstanceGuard.class, appender);
        }

        ILoggingEvent event = find(appender.list, "调度实例自检失败（不影响调度）");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("prefix=bory:scheduler:instance:"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("调度心跳写入失败：不影响调度，日志含心跳键与原始异常堆栈")
    void heartbeatWriteFailureLogsKeyAndThrowable() throws Exception
    {
        SchedulerInstanceGuard guard = new SchedulerInstanceGuard();
        inject(guard, "schedulerEnabled", Boolean.TRUE);
        inject(guard, "serverPort", 18080);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);
        doThrow(new IllegalStateException("redis 写入失败"))
                .when(valueOps).set(anyString(), anyString(), any(Duration.class));
        inject(guard, "stringRedisTemplate", redis);

        ListAppender<ILoggingEvent> appender = attach(SchedulerInstanceGuard.class);
        try
        {
            guard.heartbeat();
        }
        finally
        {
            detach(SchedulerInstanceGuard.class, appender);
        }

        ILoggingEvent event = find(appender.list, "调度心跳写入失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("key=bory:scheduler:instance:"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("主机名获取失败：心跳键主机名仍回退 unknown，日志带异常堆栈")
    void hostnameFailureFallsBackToUnknownAndLogsThrowable() throws Exception
    {
        SchedulerInstanceGuard guard = new SchedulerInstanceGuard();
        inject(guard, "serverPort", 18080);
        Method ownHeartbeatKey = SchedulerInstanceGuard.class.getDeclaredMethod("ownHeartbeatKey");
        ownHeartbeatKey.setAccessible(true);

        ListAppender<ILoggingEvent> appender = attach(SchedulerInstanceGuard.class);
        Object key;
        try (MockedStatic<InetAddress> inetAddress = mockStatic(InetAddress.class))
        {
            inetAddress.when(InetAddress::getLocalHost)
                    .thenThrow(new UnknownHostException("dns 解析失败"));
            try
            {
                key = ownHeartbeatKey.invoke(guard);
            }
            finally
            {
                detach(SchedulerInstanceGuard.class, appender);
            }
        }

        assertTrue(String.valueOf(key).startsWith("bory:scheduler:instance:unknown:18080:"));
        ILoggingEvent event = find(appender.list, "获取本机主机名失败");
        assertNotNull(event);
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("数据映射任务参数格式错误：日志含原始参数与异常堆栈")
    void dataMappingTaskBadParameterLogsContextAndThrowable()
    {
        DataMappingTask task = new DataMappingTask();
        ListAppender<ILoggingEvent> appender = attach(DataMappingTask.class);
        try
        {
            task.executeMapping("not-a-number");
        }
        finally
        {
            detach(DataMappingTask.class, appender);
        }

        ILoggingEvent event = find(appender.list, "数据映射任务参数格式错误");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("not-a-number"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    private void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private ListAppender<ILoggingEvent> attach(Class<?> type)
    {
        Logger logger = (Logger) LoggerFactory.getLogger(type);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private void detach(Class<?> type, ListAppender<ILoggingEvent> appender)
    {
        ((Logger) LoggerFactory.getLogger(type)).detachAppender(appender);
        appender.stop();
    }

    private ILoggingEvent find(List<ILoggingEvent> events, String keyword)
    {
        return events.stream()
                .filter(e -> e.getFormattedMessage().contains(keyword))
                .findFirst().orElse(null);
    }
}
