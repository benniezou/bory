package com.bory.wecom.callback;

import static com.bory.wecom.callback.WecomCallbackTestVectors.ENCRYPT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WecomCallbackEnvelopeTest
{
    @Test
    void extractsEncryptFromXmlCdata()
    {
        String xml = "<xml><ToUserName><![CDATA[wx5823bf96d3bd56c7]]></ToUserName>"
                + "<Encrypt><![CDATA[" + ENCRYPT + "]]></Encrypt><AgentID><![CDATA[218]]></AgentID></xml>";
        assertEquals(ENCRYPT, WecomCallbackEnvelope.extractEncrypt(xml));
        assertEquals(ENCRYPT, WecomCallbackEnvelope.extractEncrypt("\uFEFF" + xml));
    }

    @Test
    void extractsEncryptFromJson()
    {
        String json = "{\"tousername\":\"wx5823bf96d3bd56c7\", \"agentid\":\"218\", \"encrypt\":\""
                + ENCRYPT + "\"}";
        assertEquals(ENCRYPT, WecomCallbackEnvelope.extractEncrypt(json));
        assertEquals(ENCRYPT, WecomCallbackEnvelope.extractEncrypt("{\"Encrypt\":\"" + ENCRYPT + "\"}"));
    }

    @Test
    void blocksXxeAndMalformedBodies()
    {
        String xxe = "<xml><!DOCTYPE foo [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]>"
                + "<Encrypt><![CDATA[&xxe;]]></Encrypt></xml>";
        assertEquals("BAD_XML", assertThrows(WecomCallbackException.class,
                () -> WecomCallbackEnvelope.extractEncrypt(xxe)).code());
        assertEquals("EMPTY_BODY", assertThrows(WecomCallbackException.class,
                () -> WecomCallbackEnvelope.extractEncrypt("  ")).code());
        assertEquals("UNSUPPORTED_BODY", assertThrows(WecomCallbackException.class,
                () -> WecomCallbackEnvelope.extractEncrypt("plaintext")).code());
        assertEquals("MISSING_ENCRYPT", assertThrows(WecomCallbackException.class,
                () -> WecomCallbackEnvelope.extractEncrypt("<xml><ToUserName>x</ToUserName></xml>")).code());
        assertEquals("MISSING_ENCRYPT", assertThrows(WecomCallbackException.class,
                () -> WecomCallbackEnvelope.extractEncrypt("{\"msgtype\":\"text\"}")).code());
    }

    @Test
    void escapesXmlAndBuildsPassiveReply()
    {
        assertEquals("&lt;a&gt;&amp;&quot;&apos;", WecomCallbackEnvelope.escapeXml("<a>&\"'"));
        String reply = WecomCallbackEnvelope.passiveReplyXml("CIPHER==", "SIG", "123", "nonce<1>");
        assertTrue(reply.startsWith("<xml><Encrypt><![CDATA[CIPHER==]]></Encrypt>"));
        assertTrue(reply.contains("<TimeStamp>123</TimeStamp>"));
        assertTrue(reply.contains("<Nonce><![CDATA[nonce&lt;1&gt;]]></Nonce></xml>"));
    }
}
