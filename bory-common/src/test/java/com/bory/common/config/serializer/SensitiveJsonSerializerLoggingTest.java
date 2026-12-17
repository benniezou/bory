package com.bory.common.config.serializer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.enums.DesensitizedType;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;

class SensitiveJsonSerializerLoggingTest
{
    @Test
    void desensitizationLookupFailureLogsTypeAndThrowableThenKeepsDesensitizing() throws Exception
    {
        Logger logger = (Logger) LoggerFactory.getLogger(SensitiveJsonSerializer.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        SecurityContextHolder.clearContext();
        try
        {
            SensitiveJsonSerializer serializer = new SensitiveJsonSerializer(DesensitizedType.PHONE);
            Method method = SensitiveJsonSerializer.class.getDeclaredMethod("desensitization");
            method.setAccessible(true);

            assertEquals(Boolean.TRUE, method.invoke(serializer));
        }
        finally
        {
            SecurityContextHolder.clearContext();
            logger.detachAppender(appender);
            appender.stop();
        }

        assertTrue(appender.list.stream().anyMatch(event -> event.getLevel() == Level.WARN
                && event.getFormattedMessage().contains("desensitizedType=PHONE")
                && event.getThrowableProxy() != null));
        ILoggingEvent event = appender.list.stream()
                .filter(e -> e.getLevel() == Level.WARN)
                .findFirst()
                .orElse(null);
        assertNotNull(event);
        assertNotNull(event.getThrowableProxy());
    }
}
