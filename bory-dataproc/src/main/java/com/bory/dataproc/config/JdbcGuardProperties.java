package com.bory.dataproc.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 数据源 JDBC 安全护栏配置（Q114/BORY-12-0329），对应 application.yml 的 bory.dataproc.jdbc 段。
 *
 * <p>口径（工程参数，非业务裁定）：</p>
 * <ul>
 *   <li>allowed-schemes：外部传入 jdbcUrl 的协议白名单，默认收敛为本仓已带驱动的
 *       mysql / sqlserver(mssql 别名) / oracle / postgresql / dm；</li>
 *   <li>allowed-hosts / allowed-cidrs：主机显式放行清单。两者都为空时走保守默认——
 *       仅放行环回与内网网段(site-local)，公网与链路本地段(含 169.254.169.254 元数据)一律拒绝；
 *       任一清单非空后切换为"默认拒绝+显式放行"模式，未登记的公网主机必须在此登记。
 *       现网数据源多为内网 MySQL/MSSQL，故"拒绝内网"不作默认硬规则；</li>
 *   <li>test-rate-per-minute：testConnection 每用户每分钟次数上限，默认 10。
 *       危险参数黑名单在 {@code JdbcUrlGuard} 内无条件拒绝，不开放配置。</li>
 * </ul>
 *
 * @author bory
 */
@Component
@ConfigurationProperties(prefix = "bory.dataproc.jdbc")
public class JdbcGuardProperties
{
    /** 允许的 JDBC scheme（jdbc: 后首段），默认本仓已用驱动 */
    private List<String> allowedSchemes = new ArrayList<>(List.of("mysql", "sqlserver", "oracle", "postgresql", "dm"));

    /** 主机精确放行清单（小写主机名/域名）；与 allowed-cidrs 全空时走"仅内网+环回"默认模式 */
    private List<String> allowedHosts = new ArrayList<>();

    /** 网段放行清单（CIDR，如 10.0.0.0/8）；非空后同样进入"默认拒绝+显式放行"模式 */
    private List<String> allowedCidrs = new ArrayList<>();

    /** testConnection 每用户每分钟限流次数 */
    private int testRatePerMinute = 10;

    public List<String> getAllowedSchemes()
    {
        return allowedSchemes == null ? List.of() : allowedSchemes;
    }

    public void setAllowedSchemes(List<String> allowedSchemes)
    {
        this.allowedSchemes = allowedSchemes;
    }

    public List<String> getAllowedHosts()
    {
        return allowedHosts == null ? List.of() : allowedHosts;
    }

    public void setAllowedHosts(List<String> allowedHosts)
    {
        this.allowedHosts = allowedHosts;
    }

    public List<String> getAllowedCidrs()
    {
        return allowedCidrs == null ? List.of() : allowedCidrs;
    }

    public void setAllowedCidrs(List<String> allowedCidrs)
    {
        this.allowedCidrs = allowedCidrs;
    }

    public int getTestRatePerMinute()
    {
        return testRatePerMinute <= 0 ? 10 : testRatePerMinute;
    }

    public void setTestRatePerMinute(int testRatePerMinute)
    {
        this.testRatePerMinute = testRatePerMinute;
    }
}
