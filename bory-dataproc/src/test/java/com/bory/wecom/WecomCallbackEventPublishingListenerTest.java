package com.bory.wecom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import com.bory.wecom.callback.WecomCallbackEvent;
import com.bory.wecom.callback.WecomCallbackEventPublishingListener;

/** 覆盖回调明文解析、事件发布、被动回复不抢占与 XXE 防护。 */
class WecomCallbackEventPublishingListenerTest
{
    private static final String XML = "<xml>"
            + "<ToUserName><![CDATA[wwcorp]]></ToUserName>"
            + "<FromUserName><![CDATA[zhangsan]]></FromUserName>"
            + "<MsgType><![CDATA[event]]></MsgType>"
            + "<Event><![CDATA[subscribe]]></Event>"
            + "<AgentID>1000002</AgentID>"
            + "</xml>";

    private static WecomCallbackEvent capture(ApplicationEventPublisher publisher)
    {
        ArgumentCaptor<WecomCallbackEvent> captor = ArgumentCaptor.forClass(WecomCallbackEvent.class);
        verify(publisher).publishEvent(captor.capture());
        return captor.getValue();
    }

    @Test
    void publishesParsedEventAndNeverClaimsPassiveReply()
    {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        WecomCallbackEventPublishingListener listener = new WecomCallbackEventPublishingListener(publisher);

        assertNull(listener.onMessage(XML, "1700000000", "nonce-1"), "默认实现不抢占被动回复");
        WecomCallbackEvent event = capture(publisher);
        assertEquals("event", event.msgType());
        assertEquals("subscribe", event.event());
        assertEquals("zhangsan", event.fromUserName());
        assertEquals("1000002", event.agentId());
        assertEquals(XML, event.plainXml());
        assertEquals("1700000000", event.timestamp());
        assertEquals("nonce-1", event.nonce());
    }

    @Test
    void dtdIsRejectedButMessageStillPublished()
    {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        WecomCallbackEventPublishingListener listener = new WecomCallbackEventPublishingListener(publisher);
        String malicious = "<!DOCTYPE xml [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]>" + XML;

        assertNull(listener.onMessage(malicious, "1700000000", "nonce-2"));
        WecomCallbackEvent event = capture(publisher);
        assertEquals("unknown", event.msgType(), "DTD 被禁后不应解析出字段");
        assertEquals(malicious, event.plainXml(), "已验签的明文仍应交给业务侧，不能静默丢弃");
    }

    @Test
    void nonXmlPlaintextBecomesUnknownEvent()
    {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        WecomCallbackEventPublishingListener listener = new WecomCallbackEventPublishingListener(publisher);
        String json = "{\"msgid\":\"abc\",\"text\":{\"content\":\"hi\"}}";

        assertNull(listener.onMessage(json, "1700000000", "nonce-3"));
        WecomCallbackEvent event = capture(publisher);
        assertEquals("unknown", event.msgType());
        assertEquals(json, event.plainXml());
        assertFalse(event.plainXml().isEmpty());
    }
}
