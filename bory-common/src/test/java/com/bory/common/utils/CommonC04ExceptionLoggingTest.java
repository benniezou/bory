package com.bory.common.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.config.BoryConfig;
import com.bory.common.constant.Constants;
import com.bory.common.utils.file.FileUtils;
import com.bory.common.utils.http.HttpHelper;
import com.bory.common.utils.http.HttpUtils;
import com.bory.common.utils.ip.AddressUtils;
import com.bory.common.utils.ip.IpUtils;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.common.utils.reflect.ReflectUtils;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ServletRequest;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;

class CommonC04ExceptionLoggingTest
{
    private interface InterruptingFuture extends Runnable, Future<Object>
    {
    }

    @Test
    void urlEncodeFailureLogsEncodingAndThrowableAndReturnsEmpty()
    {
        ListAppender<ILoggingEvent> appender = attach(ServletUtils.class);
        try (MockedStatic<URLEncoder> mocked = mockStatic(URLEncoder.class))
        {
            mocked.when(() -> URLEncoder.encode("abc", Constants.UTF8))
                    .thenThrow(new UnsupportedEncodingException("bad encoding"));

            assertEquals(StringUtils.EMPTY, ServletUtils.urlEncode("abc"));
        }
        finally
        {
            detach(ServletUtils.class, appender);
        }

        ILoggingEvent event = findEvent(appender, Level.WARN, "URL 编码失败");
        assertTrue(event.getFormattedMessage().contains(Constants.UTF8));
        assertThrowable(event, UnsupportedEncodingException.class);
    }

    @Test
    void urlDecodeFailureLogsEncodingAndThrowableAndReturnsEmpty()
    {
        ListAppender<ILoggingEvent> appender = attach(ServletUtils.class);
        try (MockedStatic<URLDecoder> mocked = mockStatic(URLDecoder.class))
        {
            mocked.when(() -> URLDecoder.decode("abc", Constants.UTF8))
                    .thenThrow(new UnsupportedEncodingException("bad encoding"));

            assertEquals(StringUtils.EMPTY, ServletUtils.urlDecode("abc"));
        }
        finally
        {
            detach(ServletUtils.class, appender);
        }

        ILoggingEvent event = findEvent(appender, Level.WARN, "URL 解码失败");
        assertTrue(event.getFormattedMessage().contains(Constants.UTF8));
        assertThrowable(event, UnsupportedEncodingException.class);
    }

    @Test
    void threadSleepInterruptedRestoresInterruptFlagAndLogsThrowable()
    {
        ListAppender<ILoggingEvent> appender = attach(Threads.class);
        try
        {
            Thread.currentThread().interrupt();
            Threads.sleep(5);
            assertTrue(Thread.currentThread().isInterrupted());
        }
        finally
        {
            Thread.interrupted();
            detach(Threads.class, appender);
        }

        ILoggingEvent event = findEvent(appender, Level.WARN, "线程休眠被中断");
        assertTrue(event.getFormattedMessage().contains("millis=5"));
        assertThrowable(event, InterruptedException.class);
    }

    @Test
    void shutdownAwaitInterruptedRestoresInterruptFlagAndLogsThrowable() throws Exception
    {
        ExecutorService pool = mock(ExecutorService.class);
        when(pool.isShutdown()).thenReturn(false);
        when(pool.awaitTermination(anyLong(), any(TimeUnit.class)))
                .thenThrow(new InterruptedException("stop waiting"));
        ListAppender<ILoggingEvent> appender = attach(Threads.class);
        try
        {
            Thread.interrupted();
            Threads.shutdownAndAwaitTermination(pool);
            assertTrue(Thread.currentThread().isInterrupted());
        }
        finally
        {
            Thread.interrupted();
            detach(Threads.class, appender);
        }

        verify(pool).shutdown();
        verify(pool).shutdownNow();
        ILoggingEvent event = findEvent(appender, Level.WARN, "等待线程池终止被中断");
        assertTrue(event.getFormattedMessage().contains(pool.getClass().getName()));
        assertThrowable(event, InterruptedException.class);
    }

    @Test
    void printExceptionFutureInterruptedRestoresInterruptFlagAndLogsThrowable() throws Exception
    {
        InterruptingFuture future = mock(InterruptingFuture.class);
        when(future.isDone()).thenReturn(true);
        when(future.get()).thenThrow(new InterruptedException("future interrupted"));
        ListAppender<ILoggingEvent> appender = attach(Threads.class);
        try
        {
            Thread.interrupted();
            Threads.printException(future, null);
            assertTrue(Thread.currentThread().isInterrupted());
        }
        finally
        {
            Thread.interrupted();
            detach(Threads.class, appender);
        }

        ILoggingEvent event = findEvent(appender, Level.WARN, "等待异步任务结果被中断");
        assertTrue(event.getFormattedMessage().contains(future.getClass().getName()));
        assertThrowable(event, InterruptedException.class);
    }

    @Test
    void fileUtilsPathCheckFailureLogsContextAndThrowable()
    {
        String base = System.getProperty("java.io.tmpdir");
        ListAppender<ILoggingEvent> appender = attach(FileUtils.class);
        try
        {
            assertFalse(FileUtils.isPathWithinDirectory(base, base + "/bad\u0000file"));
        }
        finally
        {
            detach(FileUtils.class, appender);
        }

        ILoggingEvent event = findEvent(appender, Level.WARN, "校验路径是否位于基目录失败");
        assertTrue(event.getFormattedMessage().contains("baseDir=" + base));
        assertThrowable(event, IOException.class);
    }

    @Test
    void httpHelperBodyReadAndCloseFailuresLogContextAndThrowable() throws Exception
    {
        ServletInputStream failingStream = new ServletInputStream()
        {
            @Override
            public int read() throws IOException
            {
                throw new IOException("read boom");
            }

            @Override
            public void close() throws IOException
            {
                throw new IOException("close boom");
            }

            @Override
            public boolean isFinished()
            {
                return false;
            }

            @Override
            public boolean isReady()
            {
                return true;
            }

            @Override
            public void setReadListener(ReadListener readListener)
            {
            }
        };
        ServletRequest request = mock(ServletRequest.class);
        when(request.getInputStream()).thenReturn(failingStream);
        ListAppender<ILoggingEvent> appender = attach(HttpHelper.class);
        String body;
        try
        {
            body = HttpHelper.getBodyString(request);
        }
        finally
        {
            detach(HttpHelper.class, appender);
        }

        assertEquals("", body);
        ILoggingEvent readEvent = findEvent(appender, Level.WARN, "读取请求体失败");
        assertTrue(readEvent.getFormattedMessage().contains("partialLength=0"));
        assertThrowable(readEvent, IOException.class);
        ILoggingEvent closeEvent = findEvent(appender, Level.ERROR, "关闭请求体读取器失败");
        assertTrue(closeEvent.getFormattedMessage().contains("partialLength=0"));
        assertThrowable(closeEvent, IOException.class);
    }

    @Test
    void addressLookupFailureLogsIpAndThrowable()
    {
        boolean original = BoryConfig.isAddressEnabled();
        ListAppender<ILoggingEvent> appender = attach(AddressUtils.class);
        try
        {
            new BoryConfig().setAddressEnabled(true);
            try (MockedStatic<HttpUtils> mocked = mockStatic(HttpUtils.class))
            {
                mocked.when(() -> HttpUtils.sendGet(AddressUtils.IP_URL, "ip=203.0.113.9&json=true", Constants.GBK))
                        .thenThrow(new IllegalStateException("geo down"));

                assertEquals(AddressUtils.UNKNOWN, AddressUtils.getRealAddressByIP("203.0.113.9"));
            }
        }
        finally
        {
            new BoryConfig().setAddressEnabled(original);
            detach(AddressUtils.class, appender);
        }

        ILoggingEvent event = findEvent(appender, Level.ERROR, "获取地理位置异常");
        assertTrue(event.getFormattedMessage().contains("203.0.113.9"));
        assertThrowable(event, IllegalStateException.class);
    }

    @Test
    void hostIpLookupFailureFallsBackAndLogsThrowable()
    {
        ListAppender<ILoggingEvent> appender = attach(IpUtils.class);
        try (MockedStatic<InetAddress> mocked = mockStatic(InetAddress.class))
        {
            mocked.when(InetAddress::getLocalHost).thenThrow(new UnknownHostException("no host"));
            assertEquals("127.0.0.1", IpUtils.getHostIp());
        }
        finally
        {
            detach(IpUtils.class, appender);
        }

        ILoggingEvent event = findEvent(appender, Level.WARN, "获取本机IP失败");
        assertTrue(event.getFormattedMessage().contains("127.0.0.1"));
        assertThrowable(event, UnknownHostException.class);
    }

    @Test
    void hostNameLookupFailureFallsBackAndLogsThrowable()
    {
        ListAppender<ILoggingEvent> appender = attach(IpUtils.class);
        try (MockedStatic<InetAddress> mocked = mockStatic(InetAddress.class))
        {
            mocked.when(InetAddress::getLocalHost).thenThrow(new UnknownHostException("no host"));
            assertEquals("未知", IpUtils.getHostName());
        }
        finally
        {
            detach(IpUtils.class, appender);
        }

        ILoggingEvent event = findEvent(appender, Level.WARN, "获取本机主机名失败");
        assertThrowable(event, UnknownHostException.class);
    }

    @Test
    void excelCellReadFailureLogsRowColumnAndThrowable()
    {
        ExcelUtil<Object> excelUtil = new ExcelUtil<>(Object.class);
        Row row = mock(Row.class);
        Cell cell = mock(Cell.class);
        when(row.getRowNum()).thenReturn(7);
        when(row.getCell(3)).thenReturn(cell);
        when(cell.getCellType()).thenReturn(CellType.NUMERIC);
        when(cell.getNumericCellValue()).thenThrow(new IllegalStateException("numeric boom"));
        ListAppender<ILoggingEvent> appender = attach(ExcelUtil.class);
        Object value;
        try
        {
            value = excelUtil.getCellValue(row, 3);
        }
        finally
        {
            detach(ExcelUtil.class, appender);
        }

        assertEquals("", value);
        ILoggingEvent event = findEvent(appender, Level.WARN, "读取单元格值失败");
        assertTrue(event.getFormattedMessage().contains("row=7"));
        assertTrue(event.getFormattedMessage().contains("column=3"));
        assertThrowable(event, IllegalStateException.class);
    }

    @Test
    void excelListCellSizeFailureLogsTargetTypeAndThrowable() throws Exception
    {
        ExcelUtil<Object> excelUtil = new ExcelUtil<>(Object.class);
        Map<String, Method> subMethods = new HashMap<>();
        subMethods.put("items", Object.class.getMethod("toString"));
        Field field = ExcelUtil.class.getDeclaredField("subMethods");
        field.setAccessible(true);
        field.set(excelUtil, subMethods);
        Object target = new Object();
        ListAppender<ILoggingEvent> appender = attach(ExcelUtil.class);
        int size;
        try
        {
            size = excelUtil.getListCellValue(target);
        }
        finally
        {
            detach(ExcelUtil.class, appender);
        }

        assertEquals(0, size);
        ILoggingEvent event = findEvent(appender, Level.WARN, "获取对象集合大小失败");
        assertTrue(event.getFormattedMessage().contains("targetType=java.lang.Object"));
        assertThrowable(event, ClassCastException.class);
    }

    @Test
    void reflectFieldAccessErrorLogsTargetTypeFieldNameAndThrowable() throws Exception
    {
        Method logMethod = ReflectUtils.class.getDeclaredMethod("logFieldAccessError",
                String.class, Object.class, String.class, IllegalAccessException.class);
        logMethod.setAccessible(true);
        ListAppender<ILoggingEvent> appender = attach(ReflectUtils.class);
        try
        {
            logMethod.invoke(null, "读取", new Object(), "secretField", new IllegalAccessException("denied"));
            logMethod.invoke(null, "设置", new Object(), "secretField", new IllegalAccessException("denied"));
        }
        finally
        {
            detach(ReflectUtils.class, appender);
        }

        assertEquals(2, appender.list.size());
        ILoggingEvent readEvent = findEvent(appender, Level.ERROR, "读取字段失败");
        assertTrue(readEvent.getFormattedMessage().contains("targetType=java.lang.Object"));
        assertTrue(readEvent.getFormattedMessage().contains("fieldName=secretField"));
        assertThrowable(readEvent, IllegalAccessException.class);
        ILoggingEvent writeEvent = findEvent(appender, Level.ERROR, "设置字段失败");
        assertTrue(writeEvent.getFormattedMessage().contains("targetType=java.lang.Object"));
        assertTrue(writeEvent.getFormattedMessage().contains("fieldName=secretField"));
        assertThrowable(writeEvent, IllegalAccessException.class);
    }

    private static ListAppender<ILoggingEvent> attach(Class<?> loggerType)
    {
        Logger logger = (Logger) LoggerFactory.getLogger(loggerType);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private static void detach(Class<?> loggerType, ListAppender<ILoggingEvent> appender)
    {
        ((Logger) LoggerFactory.getLogger(loggerType)).detachAppender(appender);
        appender.stop();
    }

    private static ILoggingEvent findEvent(ListAppender<ILoggingEvent> appender, Level level, String messagePart)
    {
        List<ILoggingEvent> events = new ArrayList<>(appender.list);
        ILoggingEvent event = events.stream()
                .filter(e -> e.getLevel() == level && e.getFormattedMessage().contains(messagePart))
                .findFirst()
                .orElse(null);
        assertNotNull(event, "未找到期望日志，实际日志：" + events);
        return event;
    }

    private static void assertThrowable(ILoggingEvent event, Class<? extends Throwable> type)
    {
        assertNotNull(event.getThrowableProxy(), "日志必须携带异常堆栈");
        assertEquals(type.getName(), event.getThrowableProxy().getClassName());
    }
}
