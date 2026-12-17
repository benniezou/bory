package com.bory.fms.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * C-04 切片：FMS 操作人兜底不再静默，降级返回值不变且日志带异常堆栈。
 */
class AuditSupportLoggingTest
{
    private Logger logger;

    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp()
    {
        SecurityContextHolder.clearContext();
        logger = (Logger) LoggerFactory.getLogger(AuditSupport.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown()
    {
        logger.detachAppender(appender);
        appender.stop();
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("无登录态时三个取值方法保持原兜底值，并分别记录 warn 与异常堆栈")
    void noLoginFallbackStillLogsThrowable()
    {
        assertNull(AuditSupport.currentUserId());
        assertEquals("system", AuditSupport.currentOperator());
        assertEquals("system", AuditSupport.currentOperatorName());

        assertEquals(3, appender.list.size());
        assertLogged("获取当前登录用户ID失败");
        assertLogged("操作人回退为 system");
        assertLogged("操作人姓名回退为 system");
    }

    private void assertLogged(String expectedMessage)
    {
        boolean matched = appender.list.stream().anyMatch(event ->
                event.getFormattedMessage().contains(expectedMessage)
                        && event.getThrowableProxy() != null);
        assertTrue(matched, "缺少带异常堆栈的 warn 日志：" + expectedMessage);
    }
}
