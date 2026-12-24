package com.bory.dataproc.outbound.policy;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.support.BoundedTtlCache;

import java.net.IDN;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 目标地址校验器（应用层那道防线，不是唯一那道）。
 *
 * <p>三条判定，对应参考实现修掉的三个漏洞：
 * <ol>
 *   <li><b>IPv6 ULA 被放过</b>：{@code InetAddress.isSiteLocalAddress()} 只覆盖已废弃的
 *       {@code fec0::/10}，<b>不覆盖 {@code fc00::/7}</b>，{@code fd00::} 会原样通过 —— 改成显式 CIDR 判定；</li>
 *   <li><b>IPv4-mapped IPv6 绕过</b>：{@code ::ffff:127.0.0.1} 在部分 JVM 上不被
 *       {@code isLoopbackAddress()} 判中 —— 先归一化成 4 字节再判一遍；</li>
 *   <li><b>结构校验</b>：userinfo、非白名单端口、超长 URL、非 ASCII 主机名（IDN）全部拦。</li>
 * </ol>
 *
 * <p><b>解析结果怎么被用上</b>：{@link ValidatedTarget#resolvedAddresses()} 由
 * {@code OutboundApiExecutor.pinnedHost} 写进 HttpClient5 的目标主机，建连阶段不再问解析器，
 * 所以「校验用的 IP」与「真正连接的 IP」是同一个对象（P-01 的闭环点）。本类的 60 秒缓存
 * 只为让同一主机短时间内的多次外呼复用同一判定，不承担钉扎职责。
 * 出口网络策略（网关出向只允许公网 80/443）仍建议叠加：那条不依赖应用代码正确性。
 *
 * @author bory
 */
// 不是 final：闭环夹具要覆写 resolveAndCheck 让本机 stub 过检（见 OutboundTestHarness）。
// 除「解析结果是否落在保留网段」以外的校验（协议/端口/长度/userinfo）在夹具里仍走真实实现。
public class UrlSecurityValidator
{
    /** 默认拒绝清单：IPv4 保留段 + IPv6 ULA / 链路本地 / 组播。配置里的 deny-cidrs 是追加而非替换 */
    public static final List<String> DEFAULT_DENY_CIDRS = List.of(
            "0.0.0.0/8", "10.0.0.0/8", "100.64.0.0/10", "127.0.0.0/8",
            "169.254.0.0/16", "172.16.0.0/12", "192.168.0.0/16", "198.18.0.0/15",
            "224.0.0.0/4", "240.0.0.0/4",
            "::1/128", "fc00::/7", "fe80::/10", "ff00::/8");

    /** 校验通过的解析结果；{@code resolvedAddresses} 供可钉地址的传输层使用 */
    public record ValidatedTarget(URI uri, String host, int port, List<InetAddress> resolvedAddresses) {}

    /** 策略拒绝：调用方应拿到 403 并判永久失败，而不是被反复重试 */
    public static final class TargetRejectedException extends RuntimeException
    {
        private final String code;

        public TargetRejectedException(String code, String message)
        {
            super(message);
            this.code = code;
        }

        public String code()
        {
            return code;
        }
    }

    private final List<String> schemes;
    private final List<Integer> ports;
    private final int maxUrlLength;
    private final boolean blockUserinfo;
    private final List<CidrMatcher> denyCidrs;

    private final BoundedTtlCache<String, List<InetAddress>> resolutionCache =
            new BoundedTtlCache<>(2000, Duration.ofSeconds(60));

    public UrlSecurityValidator(OutboundProperties.Http http)
    {
        List<String> configuredSchemes = http.getAllowedSchemes();
        this.schemes = configuredSchemes == null || configuredSchemes.isEmpty()
                ? List.of("http", "https") : new ArrayList<>(configuredSchemes);
        List<Integer> configuredPorts = http.getAllowedPorts();
        this.ports = configuredPorts == null || configuredPorts.isEmpty()
                ? List.of(80, 443) : new ArrayList<>(configuredPorts);
        this.maxUrlLength = http.getMaxUrlLength() <= 0 ? 2048 : http.getMaxUrlLength();
        this.blockUserinfo = http.isBlockUserinfo();
        this.denyCidrs = new ArrayList<>();
        for (String cidr : DEFAULT_DENY_CIDRS)
        {
            addCidr(cidr);
        }
        if (http.getDenyCidrs() != null)
        {
            for (String cidr : http.getDenyCidrs())
            {
                addCidr(cidr);
            }
        }
    }

    private void addCidr(String text)
    {
        CidrMatcher c = CidrMatcher.of(text);
        if (c != null)
        {
            denyCidrs.add(c);
        }
    }

    /** 拒绝网段条数：给自检用例当「扫描范围没走空」的下限断言 */
    public int denyCidrCount()
    {
        return denyCidrs.size();
    }

    public ValidatedTarget validate(String rawUrl)
    {
        if (rawUrl == null || rawUrl.isBlank())
        {
            throw new TargetRejectedException("URL_BLANK", "URL 为空");
        }
        if (rawUrl.length() > maxUrlLength)
        {
            throw new TargetRejectedException("URL_TOO_LONG", "URL 超过上限 " + maxUrlLength + " 字符");
        }
        String trimmed = rawUrl.trim();
        URI uri;
        try
        {
            uri = URI.create(trimmed);
        }
        catch (IllegalArgumentException e)
        {
            throw new TargetRejectedException("URL_MALFORMED", "URL 格式非法");
        }
        if (uri.getHost() == null)
        {
            // java.net.URI 按 RFC 严格解析，非 ASCII 主机名直接给不出 host。
            // 不做 IDN 归一化的话，国际化域名只会得到 HOST_MISSING —— 拒是拒了，
            // 但拒的原因是「看不懂」而不是「判过」，同形字绕过全靠这一步。
            String rebuilt = idnAsciiUrl(trimmed);
            if (rebuilt != null)
            {
                uri = URI.create(rebuilt);
            }
        }
        String scheme = uri.getScheme();
        if (scheme == null || !schemes.contains(scheme.toLowerCase()))
        {
            // 同时挡掉 file:// gopher:// ftp:// 这类协议降级
            throw new TargetRejectedException("SCHEME_NOT_ALLOWED", "仅允许 " + schemes);
        }
        if (blockUserinfo && uri.getUserInfo() != null)
        {
            throw new TargetRejectedException("USERINFO_NOT_ALLOWED", "URL 不允许包含 user:pass");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank())
        {
            throw new TargetRejectedException("HOST_MISSING", "URL 缺少有效主机名");
        }
        host = normalizeHost(host);
        int port = uri.getPort() != -1 ? uri.getPort() : ("https".equalsIgnoreCase(scheme) ? 443 : 80);
        if (!ports.contains(port))
        {
            throw new TargetRejectedException("PORT_NOT_ALLOWED", "端口 " + port + " 不在白名单");
        }
        List<InetAddress> addresses = resolveAndCheck(host);
        return new ValidatedTarget(uri, host, port, addresses);
    }

    /** 解析并逐地址校验：任一地址落到保留段就整体拒绝（宁可误杀，不可放过） */
    public List<InetAddress> resolveAndCheck(String host)
    {
        String key = host.toLowerCase();
        List<InetAddress> cached = resolutionCache.getIfPresent(key);
        if (cached != null)
        {
            return cached;
        }
        List<InetAddress> addresses;
        try
        {
            addresses = List.of(InetAddress.getAllByName(key));
        }
        catch (UnknownHostException e)
        {
            throw new TargetRejectedException("DNS_UNRESOLVED", "无法解析域名: " + key);
        }
        for (InetAddress addr : addresses)
        {
            if (isBlocked(addr))
            {
                throw new TargetRejectedException("ADDRESS_BLOCKED", "目标解析到受限地址: " + key);
            }
        }
        resolutionCache.get(key, k -> addresses);
        return addresses;
    }

    /**
     * 把国际化域名换成 punycode 后重建 URL；已是 ASCII 或结构不认识时返回 null。
     *
     * <p>自己切 authority 而不是用 {@code new URI(scheme, host, ...)}：后者会重新做一遍转义，
     * 把原本带 % 的路径改成双重编码，签名基准就和实际发出的字节不一致了。
     */
    static String idnAsciiUrl(String raw)
    {
        int sep = raw.indexOf("://");
        if (sep <= 0)
        {
            return null;
        }
        int authEnd = raw.length();
        for (int i = sep + 3; i < raw.length(); i++)
        {
            char c = raw.charAt(i);
            if (c == '/' || c == '?' || c == '#')
            {
                authEnd = i;
                break;
            }
        }
        String authority = raw.substring(sep + 3, authEnd);
        int at = authority.lastIndexOf('@');
        String userInfo = at >= 0 ? authority.substring(0, at + 1) : "";
        String hostPort = at >= 0 ? authority.substring(at + 1) : authority;
        String hostPart;
        String portPart;
        if (hostPort.startsWith("["))
        {
            int rb = hostPort.indexOf(']');
            if (rb < 0)
            {
                return null;
            }
            hostPart = hostPort.substring(0, rb + 1);
            portPart = hostPort.length() > rb + 1 ? hostPort.substring(rb + 1) : "";
        }
        else
        {
            int colon = hostPort.indexOf(':');
            hostPart = colon < 0 ? hostPort : hostPort.substring(0, colon);
            portPart = colon < 0 ? "" : hostPort.substring(colon);
        }
        if (hostPart.isEmpty() || hostPart.chars().allMatch(c -> c < 128))
        {
            return null;
        }
        String ascii;
        try
        {
            ascii = java.net.IDN.toASCII(hostPart, java.net.IDN.USE_STD3_ASCII_RULES);
        }
        catch (IllegalArgumentException e)
        {
            throw new TargetRejectedException("HOST_MALFORMED", "主机名非法");
        }
        return raw.substring(0, sep + 3) + userInfo + ascii + portPart + raw.substring(authEnd);
    }

    /** 纯地址判定（不解析）：重定向目标、受信任 origin 的网段判定都复用它 */
    public boolean isBlockedAddress(InetAddress addr)
    {
        return isBlocked(addr);
    }

    private static String normalizeHost(String host)
    {
        String h = host.toLowerCase();
        if (h.length() > 1 && h.charAt(0) == '[' && h.charAt(h.length() - 1) == ']')
        {
            // URI.getHost() 对 IPv6 字面量带方括号，不去掉就会被当成域名走 DNS，
            // 结果不是「拦住 ::1」而是「解析失败」——看着也拒了，实际是把 IPv6 内网地址绕过了 CIDR 判定
            h = h.substring(1, h.length() - 1);
        }
        if (h.endsWith("."))
        {
            // 去掉末尾点，避免校验与建连解析到的不是同一个名字
            h = h.substring(0, h.length() - 1);
        }
        boolean ascii = h.chars().allMatch(c -> c < 128);
        if (!ascii)
        {
            try
            {
                h = IDN.toASCII(h);
            }
            catch (Exception e)
            {
                throw new TargetRejectedException("HOST_MALFORMED", "主机名非法");
            }
        }
        return h;
    }

    private boolean isBlocked(InetAddress addr)
    {
        if (addr.isAnyLocalAddress() || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress() || addr.isMulticastAddress())
        {
            return true;
        }
        byte[] raw = addr.getAddress();
        byte[] v4 = ipv4IfMapped(raw);
        for (CidrMatcher cidr : denyCidrs)
        {
            if (cidr.contains(raw) || (v4 != null && cidr.contains(v4)))
            {
                return true;
            }
        }
        return false;
    }

    /** {@code ::ffff:127.0.0.1} 归一化成 4 字节，避免被 IPv4 规则漏判 */
    private static byte[] ipv4IfMapped(byte[] raw)
    {
        if (raw.length != 16)
        {
            return null;
        }
        for (int i = 0; i < 10; i++)
        {
            if (raw[i] != 0)
            {
                return null;
            }
        }
        if ((raw[10] & 0xFF) != 0xFF || (raw[11] & 0xFF) != 0xFF)
        {
            return null;
        }
        return new byte[] {raw[12], raw[13], raw[14], raw[15]};
    }
}
