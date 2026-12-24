package com.bory.dataproc.outbound.policy;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * CIDR 判定（SSRF 校验与受信任网段共用的唯一实现）。
 *
 * <p>4 字节与 16 字节不互判，避免 {@code ::ffff:0.0.0.0/96} 这类写法把 IPv4 规则
 * 稀释成对 IPv6 无效；IPv4-mapped 的归一化由调用方做（见 UrlSecurityValidator）。
 *
 * @author bory
 */
final class CidrMatcher
{
    private final byte[] network;
    private final int prefix;

    private CidrMatcher(byte[] network, int prefix)
    {
        this.network = network;
        this.prefix = prefix;
    }

    /** 解析失败返回 null 而不是抛异常：配置里一条手抖的网段不该让应用起不来，但要留 warn 痕 */
    static CidrMatcher of(String text)
    {
        if (text == null || text.isBlank())
        {
            return null;
        }
        String t = text.trim();
        int slash = t.indexOf('/');
        String ipPart = slash < 0 ? t : t.substring(0, slash);
        int bits;
        try
        {
            bits = slash < 0 ? (ipPart.contains(":") ? 128 : 32) : Integer.parseInt(t.substring(slash + 1).trim());
        }
        catch (NumberFormatException e)
        {
            return null;
        }
        try
        {
            byte[] net = InetAddress.getByName(ipPart).getAddress();
            if (bits < 0 || bits > net.length * 8)
            {
                return null;
            }
            return new CidrMatcher(net, bits);
        }
        catch (UnknownHostException e)
        {
            return null;
        }
    }

    boolean contains(byte[] addr)
    {
        if (addr.length != network.length)
        {
            return false;
        }
        int remaining = prefix;
        for (int i = 0; i < addr.length && remaining > 0; i++)
        {
            int take = Math.min(8, remaining);
            int mask = (0xFF << (8 - take)) & 0xFF;
            if ((addr[i] & mask) != (network[i] & mask))
            {
                return false;
            }
            remaining -= take;
        }
        return true;
    }
}
