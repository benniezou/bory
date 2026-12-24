package com.bory.dataproc.support;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.config.JdbcGuardProperties;
import org.springframework.stereotype.Component;

/**
 * 数据源 JDBC 连接护栏（Q114/BORY-12-0329）。
 *
 * <p>三道闸门，全部作用于用户可控的连接配置（testConnection 整实体入参、
 * dispatch_source.jdbc_url / host / port 列）：</p>
 * <ol>
 *   <li>scheme 白名单：只放行 {@code bory.dataproc.jdbc.allowed-schemes} 内的驱动，
 *       且必须与数据源登记的 dbType 一致；仅接受 {@code jdbc:<scheme>://}（oracle 为
 *       {@code jdbc:oracle:thin:@host:port}）的直连形状，loadbalance/replication 等
 *       子协议会携带未受检的备选主机，一律拒绝；</li>
 *   <li>host 白名单：清单为空走"仅内网+环回"默认模式（见 {@link JdbcGuardProperties}），
 *       配置后走"默认拒绝+显式放行"；host/port 拼接路径同样受检；</li>
 *   <li>危险参数黑名单：autoDeserialize / allowLoadLocalInfile / queryInterceptors /
 *       socketFactory 等驱动侧反序列化或任意类加载参数，无条件拒绝、不可配置放行。
 *       匹配前做两轮百分号解码并小写化，抵御编码绕过。</li>
 * </ol>
 *
 * <p>校验失败抛 ServiceException：本模块惯例是排障文案原样回显给配置人员（见
 * DispatchSourceServiceImpl 类注释），拒绝理由要能直接看懂该改哪里。</p>
 *
 * @author bory
 */
@Component
public class JdbcUrlGuard
{
    /** 危险 JDBC 连接参数（小写）：驱动侧类加载/反序列化/拦截器/多语句等 RCE 或数据外带入口 */
    private static final Set<String> DANGEROUS_PARAMS = Set.of(
            // MySQL Connector/J
            "autodeserialize", "allowloadlocalinfile", "allowurlinlocalinfile",
            "allowloadlocalinfileinmysqlindex", "queryinterceptors", "statementinterceptors",
            "exceptioninterceptors", "allowmultiqueries", "propertiestransform",
            "authenticationplugins", "defaultauthenticationplugin", "disabledauthenticationplugins",
            "serverrsapublickeyfile",
            // PostgreSQL (pgjdbc)
            "socketfactory", "sslfactory", "sslfactoryarg", "loggerfile");

    /** dbType 关键字（大写）到期望 scheme 的映射，用于 URL 与登记类型的一致性校验 */
    private static final Map<String, String> DB_TYPE_SCHEME = Map.of(
            "MYSQL", "mysql", "SQLSERVER", "sqlserver", "MSSQL", "sqlserver",
            "ORACLE", "oracle", "POSTGRESQL", "postgresql", "DAMENG", "dm");

    /** scheme 别名归一（配置或 URL 里写 mssql/postgres 也认） */
    private static final Map<String, String> SCHEME_ALIAS = Map.of(
            "mssql", "sqlserver", "sqlserver", "sqlserver",
            "postgres", "postgresql", "postgresql", "postgresql",
            "mysql", "mysql", "mariadb", "mysql", "maria", "mysql", "oracle", "oracle", "dm", "dm");

    /** 各 scheme 未显式给端口时的默认端口（仅用于审计摘要，不参与放行判断） */
    private static final Map<String, Integer> DEFAULT_PORTS = Map.of(
            "mysql", 3306, "sqlserver", 1433, "oracle", 1521, "postgresql", 5432, "dm", 5236);

    private final JdbcGuardProperties properties;

    public JdbcUrlGuard(JdbcGuardProperties properties)
    {
        this.properties = properties;
    }

    /** 连接目标摘要（scheme + host + port），绝不含参数段与凭据段，可安全落审计日志 */
    public record JdbcTarget(String scheme, String host, int port)
    {
        public String label()
        {
            return scheme + "://" + host + (port > 0 ? ":" + port : "");
        }
    }

    /**
     * 校验用户登记的完整 jdbcUrl（scheme 白名单 + 与 dbType 一致性 + host 白名单 + 危险参数黑名单）。
     *
     * @return 审计摘要；不合法一律抛 ServiceException
     */
    public JdbcTarget assertUrlAllowed(String jdbcUrl, String dbType)
    {
        JdbcTarget target = parse(jdbcUrl, dbType);
        Set<String> schemes = new LinkedHashSet<>();
        for (String s : normalizedList(properties.getAllowedSchemes()))
        {
            schemes.add(normalizeScheme(s));
        }
        if (!schemes.contains(target.scheme()))
        {
            throw new ServiceException("JDBC 协议不在允许清单内: " + target.scheme()
                    + "，可在 bory.dataproc.jdbc.allowed-schemes 中登记");
        }
        assertParamsNotDangerous(jdbcUrl);
        assertHostAllowed(target);
        return target;
    }

    /** 校验 host/port 拼接路径的目标主机（scheme 由 dbType 决定，天然受控） */
    public JdbcTarget assertHostPortAllowed(String dbType, String host, Integer port)
    {
        String scheme = schemeOfDbType(dbType);
        if (StringUtils.isEmpty(host))
        {
            throw new ServiceException("数据源主机名为空");
        }
        int p = port == null ? -1 : port;
        if (p < 1 || p > 65535)
        {
            throw new ServiceException("非法的端口号: " + port);
        }
        JdbcTarget target = new JdbcTarget(scheme == null ? "" : scheme, host.trim().toLowerCase(Locale.ROOT), p);
        assertHostAllowed(target);
        return target;
    }

    /**
     * 已判合法的 jdbcUrl 生成审计摘要（testConnection 留痕用）。
     * 只回显 scheme/host:port，绝不带出 URL 里可能内嵌的 user/password 参数。
     */
    public String auditLabelOfUrl(String jdbcUrl, String dbType)
    {
        return parse(jdbcUrl, dbType).label();
    }

    /** 结构解析（不含放行策略）：jdbc:<scheme>://[user:pass@]host[:port][/db][?参数] */
    private JdbcTarget parse(String jdbcUrl, String dbType)
    {
        String url = jdbcUrl == null ? "" : jdbcUrl.trim();
        if (!url.regionMatches(true, 0, "jdbc:", 0, 5) || url.length() <= 5)
        {
            throw new ServiceException("不是合法的 JDBC URL（须以 jdbc: 开头）");
        }
        if (url.indexOf('\r') >= 0 || url.indexOf('\n') >= 0 || url.indexOf('\0') >= 0)
        {
            throw new ServiceException("JDBC URL 含非法控制字符");
        }
        String rest = url.substring(5);
        int cut = rest.length();
        for (int i = 0; i < rest.length(); i++)
        {
            char c = rest.charAt(i);
            if (c == ':' || c == '/')
            {
                cut = i;
                break;
            }
        }
        String scheme = normalizeScheme(rest.substring(0, cut));
        if (scheme.isEmpty())
        {
            throw new ServiceException("JDBC URL 缺少协议名");
        }
        String afterScheme = rest.substring(cut);
        // dbType 一致性：防止借 URL 换驱动绕开参数黑名单/驱动假设（DriverManager 按 URL 自选驱动）
        String expected = schemeOfDbType(dbType);
        if (expected != null && !expected.equals(scheme))
        {
            throw new ServiceException("JDBC URL 协议(" + scheme + ")与登记的数据库类型(" + dbType + ")不一致");
        }
        if ("oracle".equals(scheme))
        {
            return parseOracle(url, afterScheme);
        }
        // 只接受 jdbc:<scheme>:// 直连形状；loadbalance/replication 等子协议带未受检的备选主机
        if (!afterScheme.startsWith("://"))
        {
            throw new ServiceException("不支持的 JDBC URL 形状（仅接受 jdbc:<scheme>://host 直连，拒绝子协议形式）");
        }
        String authority = afterScheme.substring(3);
        int end = authority.length();
        for (int i = 0; i < authority.length(); i++)
        {
            char c = authority.charAt(i);
            if (c == '/' || c == '?' || c == ';' || c == '&')
            {
                end = i;
                break;
            }
        }
        authority = authority.substring(0, end);
        int at = authority.lastIndexOf('@');
        if (at >= 0)
        {
            // URL 内嵌凭据段不进白名单判断，也不落日志；建连以登记的 userName/password 为准
            authority = authority.substring(at + 1);
        }
        if (authority.isEmpty())
        {
            throw new ServiceException("JDBC URL 缺少主机名");
        }
        return toTarget(scheme, authority);
    }

    /** oracle 仅放行 jdbc:oracle:thin:@host:port[/sid|:SID]，TNS 描述串主机不可校验，拒绝 */
    private JdbcTarget parseOracle(String url, String afterScheme)
    {
        String thinPrefix = ":thin:@";
        if (!afterScheme.regionMatches(true, 0, thinPrefix, 0, thinPrefix.length()))
        {
            throw new ServiceException("Oracle 仅支持 jdbc:oracle:thin:@host:port 形式");
        }
        String target = afterScheme.substring(thinPrefix.length());
        if (target.isEmpty() || target.charAt(0) == '(')
        {
            throw new ServiceException("不允许 Oracle TNS 描述串（主机无法白名单校验）");
        }
        int slash = target.indexOf('/');
        String head = slash < 0 ? target : target.substring(0, slash);
        int colon = head.indexOf(':');
        String host = colon < 0 ? head : head.substring(0, colon);
        int port = -1;
        if (colon >= 0)
        {
            String portStr = head.substring(colon + 1);
            int colon2 = portStr.indexOf(':');
            if (colon2 >= 0)
            {
                portStr = portStr.substring(0, colon2);
            }
            port = parseIntOrThrow(portStr);
        }
        else
        {
            port = DEFAULT_PORTS.getOrDefault("oracle", 1521);
        }
        return toTarget("oracle", host + ":" + port);
    }

    /** 从 host[:port]（含 [IPv6]:port）拆出审计摘要 */
    private JdbcTarget toTarget(String scheme, String hostPort)
    {
        String host;
        int port = -1;
        if (hostPort.startsWith("["))
        {
            int close = hostPort.indexOf(']');
            if (close < 0)
            {
                throw new ServiceException("非法的 IPv6 主机写法");
            }
            host = hostPort.substring(0, close + 1);
            String rest = hostPort.substring(close + 1);
            if (rest.startsWith(":"))
            {
                port = parseIntOrThrow(rest.substring(1).split("[/?;&]")[0]);
            }
            else if (!rest.isEmpty())
            {
                throw new ServiceException("非法的 IPv6 主机写法");
            }
        }
        else
        {
            int colon = hostPort.lastIndexOf(':');
            if (colon < 0)
            {
                host = hostPort;
            }
            else
            {
                host = hostPort.substring(0, colon);
                port = parseIntOrThrow(hostPort.substring(colon + 1).split("[/?;&]")[0]);
            }
        }
        if (host.isEmpty())
        {
            throw new ServiceException("JDBC URL 缺少主机名");
        }
        if (port > 65535)
        {
            throw new ServiceException("非法的端口号: " + port);
        }
        if (port < 0)
        {
            port = DEFAULT_PORTS.getOrDefault(scheme, -1);
        }
        return new JdbcTarget(scheme, host.toLowerCase(Locale.ROOT), port);
    }

    private int parseIntOrThrow(String v)
    {
        try
        {
            int p = Integer.parseInt(v.trim());
            if (p < 1 || p > 65535)
            {
                throw new ServiceException("非法的端口号: " + v);
            }
            return p;
        }
        catch (NumberFormatException e)
        {
            throw new ServiceException("非法的端口号: " + v);
        }
    }

    /** host 白名单判定（精确主机名 + CIDR；两清单皆空 = 仅放行环回/site-local） */
    private void assertHostAllowed(JdbcTarget target)
    {
        String host = target.host();
        if (StringUtils.isEmpty(host))
        {
            throw new ServiceException("数据源主机名为空");
        }
        // [IPv6] 字面量剥掉方括号再比对/解析（InetAddress 不接受带括号写法）
        if (host.startsWith("[") && host.endsWith("]"))
        {
            host = host.substring(1, host.length() - 1);
        }
        List<String> hosts = normalizedList(properties.getAllowedHosts());
        List<String> cidrs = normalizedList(properties.getAllowedCidrs());
        boolean strict = !hosts.isEmpty() || !cidrs.isEmpty();
        if (strict)
        {
            if (hosts.contains(host))
            {
                return;
            }
            for (InetAddress addr : resolve(host))
            {
                if (cidrs.isEmpty() || !matchesAnyCidr(cidrs, addr))
                {
                    throw new ServiceException("数据源主机不在允许清单内: " + host
                            + "，可登记到 bory.dataproc.jdbc.allowed-hosts/allowed-cidrs");
                }
            }
            return;
        }
        // 默认模式：环回/内网放行，公网与链路本地(云元数据 169.254.0.0/16)等一律拒绝
        for (InetAddress addr : resolve(host))
        {
            if (addr.isLinkLocalAddress() || addr.isAnyLocalAddress() || addr.isMulticastAddress()
                    || !(addr.isSiteLocalAddress() || addr.isLoopbackAddress()))
            {
                throw new ServiceException("数据源主机不在允许的网络范围: " + host
                        + "（默认仅放行内网/环回地址，公网主机请登记到 bory.dataproc.jdbc.allowed-hosts）");
            }
        }
    }

    /** 解析主机全部地址；解析失败即拒绝（连不上的主机没有放行意义） */
    private List<InetAddress> resolve(String host)
    {
        try
        {
            InetAddress[] addrs = InetAddress.getAllByName(host);
            List<InetAddress> out = new ArrayList<>();
            for (InetAddress a : addrs)
            {
                out.add(a);
            }
            return out;
        }
        catch (UnknownHostException e)
        {
            throw new ServiceException("无法解析数据源主机: " + host);
        }
    }

    private boolean matchesAnyCidr(List<String> cidrs, InetAddress addr)
    {
        for (String cidr : cidrs)
        {
            if (matchesCidr(cidr, addr))
            {
                return true;
            }
        }
        return false;
    }

    /** CIDR 匹配（IPv4/IPv6），非法网段配置视为不匹配 */
    static boolean matchesCidr(String cidr, InetAddress addr)
    {
        if (StringUtils.isEmpty(cidr))
        {
            return false;
        }
        int slash = cidr.indexOf('/');
        try
        {
            String netPart = slash < 0 ? cidr : cidr.substring(0, slash);
            int bits = slash < 0 ? 8 * addr.getAddress().length
                    : Integer.parseInt(cidr.substring(slash + 1).trim());
            InetAddress base = InetAddress.getByName(netPart.trim());
            byte[] a = addr.getAddress();
            byte[] b = base.getAddress();
            if (a.length != b.length || bits < 0 || bits > a.length * 8)
            {
                return false;
            }
            for (int i = 0; i < a.length; i++)
            {
                int remain = bits - i * 8;
                if (remain <= 0)
                {
                    return true;
                }
                int mask = remain >= 8 ? 0xFF : (0xFF << (8 - remain)) & 0xFF;
                if ((a[i] & mask) != (b[i] & mask))
                {
                    return false;
                }
            }
            return true;
        }
        catch (UnknownHostException | NumberFormatException e)
        {
            return false;
        }
    }

    /** 危险参数黑名单：两轮 URL 解码 + 小写化后按 "<参数名>=" 匹配，抵御编码与大小写绕道 */
    private void assertParamsNotDangerous(String jdbcUrl)
    {
        String decoded = jdbcUrl.toLowerCase(Locale.ROOT);
        for (int i = 0; i < 2; i++)
        {
            String next = percentDecode(decoded);
            if (next.equals(decoded))
            {
                break;
            }
            decoded = next;
        }
        for (String param : DANGEROUS_PARAMS)
        {
            if (decoded.contains(param + "=") || decoded.contains(param + "%26")
                    || decoded.contains(param + "%3b") || decoded.contains(param + "%3d"))
            {
                throw new ServiceException("JDBC 连接参数不被允许: " + param + "（存在安全风险，已从白名单入口拒绝）");
            }
        }
    }

    /** 宽松百分号解码：非法转义保持原样，保证黑名单匹配只多不少 */
    static String percentDecode(String s)
    {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++)
        {
            char c = s.charAt(i);
            if (c == '%' && i + 2 < s.length())
            {
                int hi = Character.digit(s.charAt(i + 1), 16);
                int lo = Character.digit(s.charAt(i + 2), 16);
                if (hi >= 0 && lo >= 0)
                {
                    sb.append((char) ((hi << 4) | lo));
                    i += 2;
                    continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    /** dbType → 归一 scheme；未知类型返回 null（由调用方的类型开关兜底报错） */
    private String schemeOfDbType(String dbType)
    {
        if (StringUtils.isEmpty(dbType))
        {
            return null;
        }
        return DB_TYPE_SCHEME.get(dbType.trim().toUpperCase(Locale.ROOT));
    }

    private String normalizeScheme(String raw)
    {
        String s = raw.trim().toLowerCase(Locale.ROOT);
        return SCHEME_ALIAS.getOrDefault(s, s);
    }

    private List<String> normalizedList(List<String> in)
    {
        Set<String> out = new LinkedHashSet<>();
        for (String v : in)
        {
            if (StringUtils.isNotEmpty(v))
            {
                out.add(normalizeForList(v));
            }
        }
        return new ArrayList<>(out);
    }

    private String normalizeForList(String v)
    {
        String s = v.trim().toLowerCase(Locale.ROOT);
        // 主机清单里 mssql 等别名不掺和；scheme 清单才做别名归一
        return s;
    }
}
