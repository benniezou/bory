package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.reflect.Method;
import java.util.List;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * C-04 切片：审计填充无登录态兜底时保留上下文与异常堆栈。
 */
class BoryMetaObjectHandlerLoggingTest
{
    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("无登录态兜底 system 操作人：返回值不变，日志携带上下文与异常堆栈")
    void operatorFallbackLogsContextAndThrowable() throws Exception
    {
        SecurityContextHolder.clearContext();
        BoryMetaObjectHandler handler = new BoryMetaObjectHandler();
        Logger logger = (Logger) LoggerFactory.getLogger(BoryMetaObjectHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try
        {
            Method currentOperator = BoryMetaObjectHandler.class.getDeclaredMethod("currentOperator");
            currentOperator.setAccessible(true);
            assertEquals(BoryMetaObjectHandler.SYSTEM_OPERATOR, currentOperator.invoke(handler));

            Method currentOperatorName = BoryMetaObjectHandler.class
                    .getDeclaredMethod("currentOperatorName");
            currentOperatorName.setAccessible(true);
            assertEquals(BoryMetaObjectHandler.SYSTEM_OPERATOR, currentOperatorName.invoke(handler));
        }
        finally
        {
            logger.detachAppender(appender);
            appender.stop();
        }

        ILoggingEvent operatorEvent = find(appender.list, "审计字段操作人回退为 system");
        assertNotNull(operatorEvent, "操作人兜底应有 warn 日志");
        assertNotNull(operatorEvent.getThrowableProxy(), "日志应携带原始异常堆栈");
        ILoggingEvent nameEvent = find(appender.list, "审计字段操作人姓名回退为 system");
        assertNotNull(nameEvent, "操作人姓名兜底应有 warn 日志");
        assertNotNull(nameEvent.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    private ILoggingEvent find(List<ILoggingEvent> events, String keyword)
    {
        return events.stream()
                .filter(e -> e.getFormattedMessage().contains(keyword))
                .findFirst().orElse(null);
    }
}
