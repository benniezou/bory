package com.bory.wecom.callback;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;

/**
 * 可选来源 IP / CIDR 白名单（IPv4 与 IPv6）。
 *
 * <p>白名单为空时不限制（依然强制验签）。生产建议通过企业微信
 * {@code GET /cgi-bin/getcallbackip?access_token=...} 获取官方回调 IP 段后回填，
 * 并注意该值校验的是直连来源 IP；若前方有反向代理，需由代理层保证真实来源。
 *
 * @author bory
 */
public final class WecomCallbackIpGuard
{
    private final List<Cidr> allowlist;

    public WecomCallbackIpGuard(List<String> entries)
    {
        List<Cidr> parsed = new ArrayList<>();
        if (entries != null)
        {
            for (String entry : entries)
            {
                if (entry != null && !entry.isBlank())
                {
                    parsed.add(Cidr.parse(entry.trim()));
                }
            }
        }
        this.allowlist = List.copyOf(parsed);
    }

    public boolean isEmpty()
    {
        return allowlist.isEmpty();
    }

    public boolean allows(String remoteAddr)
    {
        if (allowlist.isEmpty())
        {
            return true;
        }
        if (remoteAddr == null || remoteAddr.isBlank())
        {
            return false;
        }
        try
        {
            byte[] addr = InetAddress.getByName(remoteAddr).getAddress();
            for (Cidr cidr : allowlist)
            {
                if (cidr.matches(addr))
                {
                    return true;
                }
            }
            return false;
        }
        catch (Exception e)
        {
            return false;
        }
    }

    private record Cidr(byte[] network, int prefixBits)
    {
        static Cidr parse(String entry)
        {
            String[] parts = entry.split("/", -1);
            if (parts.length > 2)
            {
                throw new IllegalArgumentException("非法 CIDR: " + entry);
            }
            try
            {
                byte[] addr = InetAddress.getByName(parts[0]).getAddress();
                int maxBits = addr.length * 8;
                int prefix = parts.length == 2 ? Integer.parseInt(parts[1]) : maxBits;
                if (prefix < 0 || prefix > maxBits)
                {
                    throw new IllegalArgumentException("非法 CIDR 前缀: " + entry);
                }
                mask(addr, prefix);
                return new Cidr(addr, prefix);
            }
            catch (Exception e)
            {
                throw new IllegalArgumentException("非法 IP/CIDR 配置: " + entry, e);
            }
        }

        boolean matches(byte[] addr)
        {
            if (addr.length != network.length)
            {
                return false;
            }
            byte[] copy = addr.clone();
            mask(copy, prefixBits);
            return java.util.Arrays.equals(copy, network);
        }

        private static void mask(byte[] addr, int prefix)
        {
            int fullBytes = prefix / 8;
            int remaining = prefix % 8;
            for (int i = fullBytes + (remaining == 0 ? 0 : 1); i < addr.length; i++)
            {
                addr[i] = 0;
            }
            if (remaining != 0)
            {
                addr[fullBytes] = (byte) (addr[fullBytes] & (0xFF << (8 - remaining)));
            }
        }
    }
}
