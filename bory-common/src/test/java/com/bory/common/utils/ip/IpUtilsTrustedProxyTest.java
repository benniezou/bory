package com.bory.common.utils.ip;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IpUtilsTrustedProxyTest
{
    @Test
    void prefersRealIpFromTrustedProxy()
    {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("172.18.0.5");
        when(request.getHeader("X-Real-IP")).thenReturn("203.0.113.9");
        when(request.getHeader("X-Forwarded-For")).thenReturn("1.1.1.1, 2.2.2.2");

        assertEquals("203.0.113.9", IpUtils.getIpAddr(request));
    }

    @Test
    void ignoresSpoofedHeadersFromDirectClient()
    {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("198.51.100.20");
        when(request.getHeader("X-Real-IP")).thenReturn("10.0.0.9");
        when(request.getHeader("X-Forwarded-For")).thenReturn("1.1.1.1");

        assertEquals("198.51.100.20", IpUtils.getIpAddr(request));
    }

    @Test
    void fallsBackToRightmostForwardedAddress()
    {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("192.168.1.10");
        when(request.getHeader("X-Real-IP")).thenReturn("unknown");
        when(request.getHeader("X-Forwarded-For")).thenReturn("1.1.1.1, 198.51.100.7");

        assertEquals("198.51.100.7", IpUtils.getIpAddr(request));
    }

    @Test
    void ignoresForwardedHeaderWithInvalidRealIp()
    {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("10.0.0.5");
        when(request.getHeader("X-Real-IP")).thenReturn("203.0.113.9, 10.0.0.2");
        when(request.getHeader("X-Forwarded-For")).thenReturn("unknown, 203.0.113.7");

        assertEquals("203.0.113.7", IpUtils.getIpAddr(request));
    }

    @Test
    void usesRemoteAddrWhenNoForwardedHeaders()
    {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("10.0.0.5");
        when(request.getHeader("X-Real-IP")).thenReturn(null);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);

        assertEquals("10.0.0.5", IpUtils.getIpAddr(request));
    }

    @Test
    void normalizesIpv6Loopback()
    {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("0:0:0:0:0:0:0:1");

        assertEquals("127.0.0.1", IpUtils.getIpAddr(request));
    }

    @Test
    void returnsRightmostNonUnknownProxyAddress()
    {
        assertEquals("2.2.2.2", IpUtils.getMultistageReverseProxyIp("1.1.1.1, 2.2.2.2, unknown"));
        assertEquals("3.3.3.3", IpUtils.getMultistageReverseProxyIp("unknown, 2.2.2.2, 3.3.3.3"));
        assertEquals("4.4.4.4", IpUtils.getMultistageReverseProxyIp("4.4.4.4"));
        assertEquals(null, IpUtils.getMultistageReverseProxyIp("unknown, unknown"));
    }
}
