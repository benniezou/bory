package com.bory.wecom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;
import com.bory.wecom.auth.WecomJsapiTicketManager;
import com.bory.wecom.auth.WecomJsapiTicketManager.TicketType;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.service.WecomJsSdkSignature;

/** 覆盖 SHA-1 签名向量、URL 片段规范化、组件级白名单绕过防护与两种 ticket 的分流。 */
class WecomJsSdkSignatureTest
{
    private static final String PREFIX = "https://wecom.example.com/app";
    private static final String PAGE = PREFIX + "/page?a=1";

    private static WecomProperties props()
    {
        WecomProperties p = new WecomProperties();
        p.setCorpId(WecomTestSupport.CORP_ID);
        p.setAgentId(1000002);
        p.getJssdk().setAllowedUrlPrefixes(List.of(PREFIX));
        return p;
    }

    @Test
    void sha1MatchesKnownVector()
    {
        assertEquals("ad8d6e09e98538ef68c81fd17acea786f0f23bd6",
                WecomJsSdkSignature.sha1("TICKET_X", "NONCE123", 1700000000L,
                        "https://wecom.example.com/app/page"));
    }

    @Test
    void signReturnsCompletePackageAndStripsFragment()
    {
        WecomJsapiTicketManager tickets = mock(WecomJsapiTicketManager.class);
        when(tickets.getTicket(TicketType.JSAPI)).thenReturn("TICKET_X");
        WecomJsSdkSignature service = new WecomJsSdkSignature(props(), tickets);

        var sig = service.sign(PAGE + "#/route");
        assertEquals(WecomTestSupport.CORP_ID, sig.corpId());
        assertEquals(1000002, sig.agentId());
        assertEquals(PAGE, sig.url(), "# 及其后片段必须去掉，否则签名与前端不一致");
        assertEquals(32, sig.nonceStr().length());
        assertEquals(40, sig.signature().length());
        assertTrue(Math.abs(sig.timestamp() - Instant.now().getEpochSecond()) <= 2);
        assertEquals(WecomJsSdkSignature.sha1("TICKET_X", sig.nonceStr(), sig.timestamp(), sig.url()),
                sig.signature());

        var another = service.sign(PAGE);
        assertNotEquals(sig.nonceStr(), another.nonceStr(), "每次签名的 nonce 必须不同");
    }

    @Test
    void agentConfigUsesAgentConfigTicket()
    {
        WecomJsapiTicketManager tickets = mock(WecomJsapiTicketManager.class);
        when(tickets.getTicket(TicketType.AGENT_CONFIG)).thenReturn("AGENT_TICKET");
        WecomJsSdkSignature service = new WecomJsSdkSignature(props(), tickets);

        var sig = service.signAgentConfig(PAGE);
        assertEquals(WecomJsSdkSignature.sha1("AGENT_TICKET", sig.nonceStr(), sig.timestamp(), PAGE),
                sig.signature());
        verify(tickets).getTicket(TicketType.AGENT_CONFIG);
    }

    @Test
    void rejectsHostSuffixConfusion()
    {
        WecomJsSdkSignature service = new WecomJsSdkSignature(props(), mock(WecomJsapiTicketManager.class));
        assertThrows(ServiceException.class,
                () -> service.normalizeAndAuthorize("https://wecom.example.com.evil.com/app/page"));
    }

    @Test
    void rejectsPathBoundaryConfusion()
    {
        WecomJsSdkSignature service = new WecomJsSdkSignature(props(), mock(WecomJsapiTicketManager.class));
        assertThrows(ServiceException.class,
                () -> service.normalizeAndAuthorize("https://wecom.example.com/application"));
        assertEquals(PREFIX, service.normalizeAndAuthorize(PREFIX));
    }

    @Test
    void emptyAllowlistFailsClosed()
    {
        WecomProperties p = new WecomProperties();
        WecomJsSdkSignature service = new WecomJsSdkSignature(p, mock(WecomJsapiTicketManager.class));
        assertThrows(ServiceException.class, () -> service.normalizeAndAuthorize(PAGE));
        assertThrows(ServiceException.class, () -> service.sign(PAGE));
    }

    @Test
    void rejectsMalformedAndUserInfoUrls()
    {
        WecomJsSdkSignature service = new WecomJsSdkSignature(props(), mock(WecomJsapiTicketManager.class));
        assertThrows(ServiceException.class, () -> service.normalizeAndAuthorize(null));
        assertThrows(ServiceException.class, () -> service.normalizeAndAuthorize("not a url"));
        assertThrows(ServiceException.class,
                () -> service.normalizeAndAuthorize("https://user@wecom.example.com/app/page"));
        assertThrows(ServiceException.class,
                () -> service.normalizeAndAuthorize("http://wecom.example.com/app/page"));
    }
}
