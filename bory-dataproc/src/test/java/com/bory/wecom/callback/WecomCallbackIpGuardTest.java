package com.bory.wecom.callback;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class WecomCallbackIpGuardTest
{
    @Test
    void emptyAllowlistAllowsAll()
    {
        WecomCallbackIpGuard guard = new WecomCallbackIpGuard(List.of());
        assertTrue(guard.isEmpty());
        assertTrue(guard.allows("101.226.103.0"));
        assertTrue(guard.allows(null));
    }

    @Test
    void matchesIpv4Ipv6AndCidr()
    {
        WecomCallbackIpGuard guard = new WecomCallbackIpGuard(
                List.of("101.226.103.0/24", "203.0.113.9", "2001:db8::/32"));
        assertTrue(guard.allows("101.226.103.88"));
        assertTrue(guard.allows("203.0.113.9"));
        assertTrue(guard.allows("2001:db8::1"));
        assertFalse(guard.allows("101.226.104.1"));
        assertFalse(guard.allows("203.0.113.10"));
        assertFalse(guard.allows("2001:db9::1"));
        assertFalse(guard.allows("not-an-ip"));
    }
}
