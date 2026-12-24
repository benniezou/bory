package com.bory.dataproc.outbound.exec;

import org.apache.hc.client5.http.DnsResolver;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * 只承认「调用方已经交出来的地址」的解析器（P-01 的兜底那道）。
 *
 * <p>正常路径根本走不到这里：{@link OutboundApiExecutor} 把 {@code UrlSecurityValidator}
 * 校验过的 {@link InetAddress} 直接塞进 {@code HttpHost}，HttpClient 看到目标自带地址就
 * 不再问解析器（见 {@code DefaultHttpClientConnectionOperator.connect} 的
 * {@code host.getAddress() != null} 分支）。本类存在的意义是<b>把「忘了钉扎」变成显式失败</b>：
 * 一旦将来有人改了组装逻辑没带地址，这里抛 {@link UnknownHostException}（回执 DNS_BLOCKED），
 * 而不是悄悄回落到系统 DNS —— 回落等于把校验与建连重新拆成两次解析，TOCTOU 原样复活，
 * 而且现场看不出来。
 *
 * <p>同理不提供代理支持：走代理时建连目标是代理地址，校验对象要跟着换，
 * 现在接上代理会让这道兜底变成误杀或漏放（二选一，取决于实现），需要单独设计。
 *
 * @author bory
 */
final class PinnedAddressResolver implements DnsResolver
{
    static final PinnedAddressResolver INSTANCE = new PinnedAddressResolver();

    private PinnedAddressResolver()
    {
    }

    @Override
    public InetAddress[] resolve(String host) throws UnknownHostException
    {
        throw new UnknownHostException("外呼目标未携带已校验地址，禁止在建连阶段查 DNS: " + host);
    }

    @Override
    public String resolveCanonicalHostname(String host)
    {
        // 只做 NTLM/Kerberos 的主机名规范化，不联网；原样返回即可
        return host;
    }
}
