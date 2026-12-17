package com.bory.plm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.material.service.impl.MaterialBomLifecycleServiceImpl;
import com.bory.material.service.impl.MaterialCategoryServiceImpl;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.mapper.ProjectBudgetMapper;
import com.bory.pm.mapper.ProjectCostRecordMapper;
import com.bory.pm.service.impl.BudgetUsageSupport;
import com.bory.system.service.IConfigService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * C-04 切片：BOM 快照降级、分类操作人兜底与预算阈值配置回落保留上下文与异常堆栈。
 */
class PlmC04ExceptionLoggingTest
{
    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("BOM 生命周期快照序列化失败：仍返回错误占位，日志含对象类型与异常堆栈")
    void bomSnapshotFallbackLogsContextAndThrowable() throws Exception
    {
        ObjectMapper objectMapper = mock(ObjectMapper.class);
        when(objectMapper.writeValueAsString(any()))
                .thenThrow(new TestJacksonException("BOM 快照序列化失败"));
        MaterialBomLifecycleServiceImpl service = new MaterialBomLifecycleServiceImpl();
        inject(service, "objectMapper", objectMapper);
        Method toJsonSafe = MaterialBomLifecycleServiceImpl.class
                .getDeclaredMethod("toJsonSafe", Object.class);
        toJsonSafe.setAccessible(true);
        Object snapshot = new Object();

        ListAppender<ILoggingEvent> appender = attach(MaterialBomLifecycleServiceImpl.class);
        Object result;
        try
        {
            result = toJsonSafe.invoke(service, snapshot);
        }
        finally
        {
            detach(MaterialBomLifecycleServiceImpl.class, appender);
        }

        assertEquals("{\"error\":\"JSON序列化失败\"}", result);
        ILoggingEvent event = find(appender.list, "BOM 生命周期快照 JSON 序列化失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("type=" + Object.class.getName()));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("无登录态物料分类操作人：仍回退 SYSTEM，日志带异常堆栈")
    void categoryOperatorFallbackLogsThrowable() throws Exception
    {
        SecurityContextHolder.clearContext();
        MaterialCategoryServiceImpl service = new MaterialCategoryServiceImpl();
        Method currentOperator = MaterialCategoryServiceImpl.class.getDeclaredMethod("currentOperator");
        currentOperator.setAccessible(true);

        ListAppender<ILoggingEvent> appender = attach(MaterialCategoryServiceImpl.class);
        Object result;
        try
        {
            result = currentOperator.invoke(service);
        }
        finally
        {
            detach(MaterialCategoryServiceImpl.class, appender);
        }

        assertEquals("SYSTEM", result);
        ILoggingEvent event = find(appender.list, "物料分类操作人回退为 SYSTEM");
        assertNotNull(event);
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("预算预警比例配置非法：仍回落缺省阈值，日志含原始配置值与异常堆栈")
    void budgetWarnRatioFallbackLogsContextAndThrowable()
    {
        ProjectBudgetMapper budgetMapper = mock(ProjectBudgetMapper.class);
        ProjectCostRecordMapper costMapper = mock(ProjectCostRecordMapper.class);
        IConfigService configService = mock(IConfigService.class);
        when(configService.selectConfigByKey(ProjectConstants.CONFIG_BUDGET_WARN_RATIO))
                .thenReturn("abc");
        BudgetUsageSupport support = new BudgetUsageSupport(budgetMapper, costMapper, configService);

        ListAppender<ILoggingEvent> appender = attach(BudgetUsageSupport.class);
        int threshold;
        try
        {
            threshold = support.warnThresholdPercent();
        }
        finally
        {
            detach(BudgetUsageSupport.class, appender);
        }

        assertEquals(ProjectConstants.DEFAULT_BUDGET_WARN_RATIO_PERCENT, threshold);
        ILoggingEvent event = find(appender.list, "预算预警比例配置非法");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("raw=abc"));
        assertTrue(event.getFormattedMessage().contains("defaultPercent=90"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    private static class TestJacksonException extends JacksonException
    {
        TestJacksonException(String message)
        {
            super(message);
        }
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
