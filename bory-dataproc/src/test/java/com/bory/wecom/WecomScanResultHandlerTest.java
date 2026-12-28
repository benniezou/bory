package com.bory.wecom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import com.bory.common.exception.ServiceException;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.service.WecomScanReceipt;
import com.bory.wecom.service.WecomScanResultEvent;
import com.bory.wecom.service.WecomScanResultHandler;
import com.bory.wecom.service.WecomScanResultRequest;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/** 覆盖扫码结果校验、幂等去重、事件发布与 resultStr 不进日志。 */
class WecomScanResultHandlerTest
{
    private static final String PLAIN = "ORDER-SECRET-889900";
    private static final String USER = "zhangsan";

    private static WecomProperties props()
    {
        WecomProperties p = new WecomProperties();
        p.getScan().setMaxResultBytes(2048);
        p.getScan().setDedupMaxEntries(100);
        p.getScan().setDedupWindowSeconds(3600);
        return p;
    }

    @Test
    void acceptsAndPublishesEventWithDigestOnly()
    {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        WecomScanResultHandler handler = new WecomScanResultHandler(props(), publisher);

        WecomScanReceipt receipt = handler.handle(USER, new WecomScanResultRequest(PLAIN, "qrCode", null));
        assertTrue(receipt.accepted());
        assertFalse(receipt.duplicate());
        assertEquals(64, receipt.digest().length());
        assertFalse(receipt.digest().contains(PLAIN));

        ArgumentCaptor<WecomScanResultEvent> captor = ArgumentCaptor.forClass(WecomScanResultEvent.class);
        verify(publisher).publishEvent(captor.capture());
        WecomScanResultEvent event = captor.getValue();
        assertEquals(USER, event.userId());
        assertEquals(PLAIN, event.resultStr(), "业务订阅方需要拿到原文才能处理");
        assertEquals("qrCode", event.scanType());
        assertEquals(receipt.digest(), event.digest());
    }

    @Test
    void duplicateSubmissionIsSilentlyIgnored()
    {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        WecomScanResultHandler handler = new WecomScanResultHandler(props(), publisher);

        handler.handle(USER, new WecomScanResultRequest(PLAIN, null, null));
        WecomScanReceipt second = handler.handle(USER, new WecomScanResultRequest(PLAIN, "qrCode", null));
        assertFalse(second.accepted());
        assertTrue(second.duplicate());
        verify(publisher, times(1)).publishEvent(org.mockito.ArgumentMatchers.any(WecomScanResultEvent.class));
    }

    @Test
    void differentUsersOrPayloadsAreNotDuplicates()
    {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        WecomScanResultHandler handler = new WecomScanResultHandler(props(), publisher);
        assertTrue(handler.handle(USER, new WecomScanResultRequest(PLAIN, null, null)).accepted());
        assertTrue(handler.handle("lisi", new WecomScanResultRequest(PLAIN, null, null)).accepted());
        assertTrue(handler.handle(USER, new WecomScanResultRequest(PLAIN + "2", null, null)).accepted());
        verify(publisher, times(3)).publishEvent(org.mockito.ArgumentMatchers.any(WecomScanResultEvent.class));
    }

    @Test
    void rejectsInvalidInput()
    {
        WecomScanResultHandler handler = new WecomScanResultHandler(props(), mock(ApplicationEventPublisher.class));
        assertThrows(ServiceException.class, () -> handler.handle(" ", new WecomScanResultRequest(PLAIN, null, null)));
        assertThrows(ServiceException.class, () -> handler.handle(USER, new WecomScanResultRequest("", null, null)));
        assertThrows(ServiceException.class, () -> handler.handle(USER, null));
        assertThrows(ServiceException.class,
                () -> handler.handle(USER, new WecomScanResultRequest("x".repeat(2049), null, null)));
        assertThrows(ServiceException.class,
                () -> handler.handle(USER, new WecomScanResultRequest(PLAIN, "evilType", null)));
        assertThrows(ServiceException.class,
                () -> handler.handle(USER, new WecomScanResultRequest(PLAIN, null, "c".repeat(513))));
    }

    @Test
    void logsNeverContainScanResult()
    {
        Logger logger = (Logger) LoggerFactory.getLogger(WecomScanResultHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try
        {
            ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
            WecomScanResultHandler handler = new WecomScanResultHandler(props(), publisher);
            handler.handle(USER, new WecomScanResultRequest(PLAIN, "qrCode", null));
            handler.handle(USER, new WecomScanResultRequest(PLAIN, "qrCode", null));

            assertFalse(appender.list.isEmpty(), "应能捕获到受理与去重日志");
            for (ILoggingEvent event : appender.list)
            {
                assertFalse(event.getFormattedMessage().contains(PLAIN), "日志不得出现扫码原文");
            }
            assertTrue(appender.list.stream().anyMatch(e -> e.getFormattedMessage().contains("bytes=")));
        }
        finally
        {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
