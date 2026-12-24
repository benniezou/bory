package com.bory.dataproc.outbound.config;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

/**
 * 外呼网关配置（唯一口径）。
 *
 * <p>P-07 修正：参考实现的 GatewayProperties 字段名与 application.yml 键名两套并存
 * （baseBackoff vs base-delay、无 multiplier/max-delay），调度器读到的其实是 getter 默认值。
 * 这里只保留一套属性名，全部挂在 {@code bory.outbound.} 前缀下，并给每个字段代码级默认值，
 * 缺配置也能起来；键集合与 {@code OutboundPropertiesBindingTest} 的清单逐字对齐，
 * 新增/改名不更新清单即红。
 *
 * @author bory
 */
@Component
@ConfigurationProperties(prefix = "bory.outbound")
public class OutboundProperties
{
    /** 总开关：false 时调度入口直接返回，用于灰度与故障隔离 */
    private boolean enabled = true;

    /** HTTP 层约束：连接/读取预算、报文上限与地址校验参数。 */
    private Http http = new Http();

    /** 异步重试与租约。 */
    private Retry retry = new Retry();

    /** 舱壁：把「一个有问题的对端」和「全站」隔开。 */
    private Bulkhead bulkhead = new Bulkhead();

    /** 租户配额：同步端点必须有闸门，否则它就是开放代理。 */
    private Quota quota = new Quota();

    /** 目标策略（fail-closed）。 */
    private Policy policy = new Policy();

    /** 历史任务归档清理。 */
    private Retention retention = new Retention();

    /** 死信告警聚合。 */
    private Alert alert = new Alert();

    /** 对外机器接入层（{@code /api/v1/outbound/**}）。 */
    private Openapi openapi = new Openapi();

    public Openapi getOpenapi()
    {
        return openapi;
    }

    public void setOpenapi(Openapi openapi)
    {
        this.openapi = openapi;
    }

    public Http getHttp()
    {
        return http;
    }

    public void setHttp(Http http)
    {
        this.http = http;
    }

    public Retry getRetry()
    {
        return retry;
    }

    public void setRetry(Retry retry)
    {
        this.retry = retry;
    }

    public Bulkhead getBulkhead()
    {
        return bulkhead;
    }

    public void setBulkhead(Bulkhead bulkhead)
    {
        this.bulkhead = bulkhead;
    }

    public Quota getQuota()
    {
        return quota;
    }

    public void setQuota(Quota quota)
    {
        this.quota = quota;
    }

    public Policy getPolicy()
    {
        return policy;
    }

    public void setPolicy(Policy policy)
    {
        this.policy = policy;
    }

    public Retention getRetention()
    {
        return retention;
    }

    public void setRetention(Retention retention)
    {
        this.retention = retention;
    }

    public Alert getAlert()
    {
        return alert;
    }

    public void setAlert(Alert alert)
    {
        this.alert = alert;
    }

    public boolean isEnabled()
    {
        return enabled;
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    /** HTTP 层约束：连接/读取预算、报文上限与地址校验参数。 */
    public static class Http
    {
        /** 建立 TCP 连接上限；超过即 CONNECT_FAILED */
        private Duration connectTimeout = Duration.ofSeconds(5);

        /** 单次外呼的硬超时上限，请求自带预算只能夹到它以内 */
        private Duration readCeiling = Duration.ofSeconds(30);

        /** 响应体读取上限，超限按截断处理而不是无限缓冲 */
        private DataSize maxResponseBytes = DataSize.ofMegabytes(2);

        /** 入口允许的请求体上限，超过直接拒收 */
        private DataSize maxRequestBodyBytes = DataSize.ofKilobytes(512);

        /** 允许的协议，挡掉 file://、gopher:// 等协议降级 */
        private List<String> allowedSchemes = List.of("http", "https");

        /** 允许的目标端口；端口白名单能挡掉 22/6379/9200 这类内网探测落点 */
        private List<Integer> allowedPorts = List.of(80, 443);

        /** URL 长度上限，防超长 URL 打爆日志与索引 */
        private int maxUrlLength = 2048;

        /** 禁止 http://user:pass@host 形式的凭据内嵌 */
        private boolean blockUserinfo = true;

        /** 保留网段拒绝清单（CIDR）。不用 InetAddress.isSiteLocalAddress：它不覆盖 IPv6 ULA fc00::/7 */
        private List<String> denyCidrs = List.of();

        public Duration getConnectTimeout()
        {
            return connectTimeout;
        }

        public void setConnectTimeout(Duration connectTimeout)
        {
            this.connectTimeout = connectTimeout;
        }

        public Duration getReadCeiling()
        {
            return readCeiling;
        }

        public void setReadCeiling(Duration readCeiling)
        {
            this.readCeiling = readCeiling;
        }

        public DataSize getMaxResponseBytes()
        {
            return maxResponseBytes;
        }

        public void setMaxResponseBytes(DataSize maxResponseBytes)
        {
            this.maxResponseBytes = maxResponseBytes;
        }

        public DataSize getMaxRequestBodyBytes()
        {
            return maxRequestBodyBytes;
        }

        public void setMaxRequestBodyBytes(DataSize maxRequestBodyBytes)
        {
            this.maxRequestBodyBytes = maxRequestBodyBytes;
        }

        public List<String> getAllowedSchemes()
        {
            return allowedSchemes;
        }

        public void setAllowedSchemes(List<String> allowedSchemes)
        {
            this.allowedSchemes = allowedSchemes;
        }

        public List<Integer> getAllowedPorts()
        {
            return allowedPorts;
        }

        public void setAllowedPorts(List<Integer> allowedPorts)
        {
            this.allowedPorts = allowedPorts;
        }

        public int getMaxUrlLength()
        {
            return maxUrlLength;
        }

        public void setMaxUrlLength(int maxUrlLength)
        {
            this.maxUrlLength = maxUrlLength;
        }

        public boolean isBlockUserinfo()
        {
            return blockUserinfo;
        }

        public void setBlockUserinfo(boolean blockUserinfo)
        {
            this.blockUserinfo = blockUserinfo;
        }

        public List<String> getDenyCidrs()
        {
            return denyCidrs;
        }

        public void setDenyCidrs(List<String> denyCidrs)
        {
            this.denyCidrs = denyCidrs;
        }

    }

    /** 异步重试与租约。 */
    public static class Retry
    {
        /** 单轮领取条数，决定每秒能领多少，不是越大越好 */
        private int batchSize = 20;

        /** 默认最大尝试次数（任务行可覆盖） */
        private int maxAttempts = 5;

        /** 租约时长，必须大于单次执行最坏耗时，否则会被回收后重跑 */
        private int leaseSeconds = 300;

        /** 首次退避基准（10s 起，配合 multiplier 形成 10s/30s/90s 阶梯） */
        private Duration baseDelay = Duration.ofSeconds(10);

        /** 退避倍数 */
        private double multiplier = 3.0D;

        /** 退避上限，防止指数炸到几天后 */
        private Duration maxDelay = Duration.ofMinutes(5);

        /** 抖动比例 ±30%；缺了它对端恢复瞬间所有任务同时打过去，二次打挂 */
        private double jitterRatio = 0.30D;

        /** 对端 Retry-After 的夹取上限 */
        private Duration retryAfterCeiling = Duration.ofMinutes(5);

        /** 期望轮询间隔；Quartz sys_job 的 cron 与本地限流退还延迟都以它为基准 */
        private Duration pollInterval = Duration.ofSeconds(2);

        /** 租约回收周期（消费者崩溃后的唯一自救手段） */
        private Duration leaseSweepInterval = Duration.ofSeconds(30);

        public int getBatchSize()
        {
            return batchSize;
        }

        public void setBatchSize(int batchSize)
        {
            this.batchSize = batchSize;
        }

        public int getMaxAttempts()
        {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts)
        {
            this.maxAttempts = maxAttempts;
        }

        public int getLeaseSeconds()
        {
            return leaseSeconds;
        }

        public void setLeaseSeconds(int leaseSeconds)
        {
            this.leaseSeconds = leaseSeconds;
        }

        public Duration getBaseDelay()
        {
            return baseDelay;
        }

        public void setBaseDelay(Duration baseDelay)
        {
            this.baseDelay = baseDelay;
        }

        public double getMultiplier()
        {
            return multiplier;
        }

        public void setMultiplier(double multiplier)
        {
            this.multiplier = multiplier;
        }

        public Duration getMaxDelay()
        {
            return maxDelay;
        }

        public void setMaxDelay(Duration maxDelay)
        {
            this.maxDelay = maxDelay;
        }

        public double getJitterRatio()
        {
            return jitterRatio;
        }

        public void setJitterRatio(double jitterRatio)
        {
            this.jitterRatio = jitterRatio;
        }

        public Duration getRetryAfterCeiling()
        {
            return retryAfterCeiling;
        }

        public void setRetryAfterCeiling(Duration retryAfterCeiling)
        {
            this.retryAfterCeiling = retryAfterCeiling;
        }

        public Duration getPollInterval()
        {
            return pollInterval;
        }

        public void setPollInterval(Duration pollInterval)
        {
            this.pollInterval = pollInterval;
        }

        public Duration getLeaseSweepInterval()
        {
            return leaseSweepInterval;
        }

        public void setLeaseSweepInterval(Duration leaseSweepInterval)
        {
            this.leaseSweepInterval = leaseSweepInterval;
        }

    }

    /** 舱壁：把「一个有问题的对端」和「全站」隔开。 */
    public static class Bulkhead
    {
        /** 全局在途上限。只有 per-host 时，1000 个域名就是 5 万条在途连接，打满的是自己 */
        private int globalPermits = 2000;

        /** 单目标 host 并发上限 */
        private int perHostPermits = 50;

        /** 舱壁表容量上限；host 由调用方决定，无界等于内存泄漏 */
        private int hostCacheMaxSize = 2000;

        /** 舱壁表项的空闲回收时间 */
        private Duration hostCacheExpire = Duration.ofMinutes(10);

        public int getGlobalPermits()
        {
            return globalPermits;
        }

        public void setGlobalPermits(int globalPermits)
        {
            this.globalPermits = globalPermits;
        }

        public int getPerHostPermits()
        {
            return perHostPermits;
        }

        public void setPerHostPermits(int perHostPermits)
        {
            this.perHostPermits = perHostPermits;
        }

        public int getHostCacheMaxSize()
        {
            return hostCacheMaxSize;
        }

        public void setHostCacheMaxSize(int hostCacheMaxSize)
        {
            this.hostCacheMaxSize = hostCacheMaxSize;
        }

        public Duration getHostCacheExpire()
        {
            return hostCacheExpire;
        }

        public void setHostCacheExpire(Duration hostCacheExpire)
        {
            this.hostCacheExpire = hostCacheExpire;
        }

    }

    /** 租户配额：同步端点必须有闸门，否则它就是开放代理。 */
    public static class Quota
    {
        /** 单租户同步在途并发 */
        private int concurrencyPerTenant = 4;

        /** 单租户待执行任务数上限 */
        private int pendingPerTenant = 1000;

        /** 幂等键的有效窗口，窗口内重复投递返回原任务 */
        private Duration idempotencyWindow = Duration.ofDays(7);

        public int getConcurrencyPerTenant()
        {
            return concurrencyPerTenant;
        }

        public void setConcurrencyPerTenant(int concurrencyPerTenant)
        {
            this.concurrencyPerTenant = concurrencyPerTenant;
        }

        public int getPendingPerTenant()
        {
            return pendingPerTenant;
        }

        public void setPendingPerTenant(int pendingPerTenant)
        {
            this.pendingPerTenant = pendingPerTenant;
        }

        public Duration getIdempotencyWindow()
        {
            return idempotencyWindow;
        }

        public void setIdempotencyWindow(Duration idempotencyWindow)
        {
            this.idempotencyWindow = idempotencyWindow;
        }

    }

    /** 目标策略（fail-closed）。 */
    public static class Policy
    {
        /** 租户 -> 允许的 host 清单，支持 *.example.com；未配置的租户一律拒绝 */
        private Map<String, List<String>> tenantAllowlist = new LinkedHashMap<>();

        /** 允许的方法白名单，单独判定避免 GET 之外的写操作被顺手放开 */
        private List<String> allowedMethods = List.of("GET", "POST", "PUT", "PATCH", "DELETE");

        /** 受信任内网 origin，必须带端口，例如 https://oa.company.local:8080 */
        private List<String> trustedInternalOrigins = List.of();

        /** true = 先查动态层（api_outbound_allowlist），该租户一条都没登记才回退上面的 Map */
        private boolean dynamicEnabled = true;

        /** 动态层缓存时长：库里改了白名单最迟这么久后生效，也是新鲜度与库压力的折中 */
        private Duration refreshInterval = Duration.ofSeconds(30);

        /** 上面这些 origin 允许解析到的网段；不在段内一律拒绝（防 DNS 重绑定） */
        private List<String> trustedInternalCidrs = List.of();

        public Map<String, List<String>> getTenantAllowlist()
        {
            return tenantAllowlist;
        }

        public void setTenantAllowlist(Map<String, List<String>> tenantAllowlist)
        {
            this.tenantAllowlist = tenantAllowlist;
        }

        public List<String> getAllowedMethods()
        {
            return allowedMethods;
        }

        public void setAllowedMethods(List<String> allowedMethods)
        {
            this.allowedMethods = allowedMethods;
        }

        public List<String> getTrustedInternalOrigins()
        {
            return trustedInternalOrigins;
        }

        public void setTrustedInternalOrigins(List<String> trustedInternalOrigins)
        {
            this.trustedInternalOrigins = trustedInternalOrigins;
        }

        public List<String> getTrustedInternalCidrs()
        {
            return trustedInternalCidrs;
        }

        public void setTrustedInternalCidrs(List<String> trustedInternalCidrs)
        {
            this.trustedInternalCidrs = trustedInternalCidrs;
        }

        public boolean isDynamicEnabled()
        {
            return dynamicEnabled;
        }

        public void setDynamicEnabled(boolean dynamicEnabled)
        {
            this.dynamicEnabled = dynamicEnabled;
        }

        public Duration getRefreshInterval()
        {
            return refreshInterval;
        }

        public void setRefreshInterval(Duration refreshInterval)
        {
            this.refreshInterval = refreshInterval;
        }

    }

    /** 历史任务归档清理。 */
    public static class Retention
    {
        /** SUCCESS 任务保留天数；DEAD_LETTER/FAILED_PERMANENT 不受影响，留给人工 */
        private int retainDays = 30;

        /** 单批行数；太大单事务变长，太小调度开销占比高 */
        private int batchSize = 1000;

        /** 单次运行最多批数，防止积压过多时把库拖住 */
        private int maxBatches = 60;

        /** false 时只删不归档，仅建议非审计环境使用 */
        private boolean archiveEnabled = true;

        /** 批间喘息，避免连续长持锁 */
        private long batchSleepMillis = 50L;

        public int getRetainDays()
        {
            return retainDays;
        }

        public void setRetainDays(int retainDays)
        {
            this.retainDays = retainDays;
        }

        public int getBatchSize()
        {
            return batchSize;
        }

        public void setBatchSize(int batchSize)
        {
            this.batchSize = batchSize;
        }

        public int getMaxBatches()
        {
            return maxBatches;
        }

        public void setMaxBatches(int maxBatches)
        {
            this.maxBatches = maxBatches;
        }

        public boolean isArchiveEnabled()
        {
            return archiveEnabled;
        }

        public void setArchiveEnabled(boolean archiveEnabled)
        {
            this.archiveEnabled = archiveEnabled;
        }

        public long getBatchSleepMillis()
        {
            return batchSleepMillis;
        }

        public void setBatchSleepMillis(long batchSleepMillis)
        {
            this.batchSleepMillis = batchSleepMillis;
        }

    }

    /** 死信告警聚合。 */
    public static class Alert
    {
        /** 同一 (租户, host 分组, 结局) 的静默窗口，窗口内只发一条汇总 */
        private Duration window = Duration.ofMinutes(5);

        /** 全局每分钟告警条数上限（机器人限流的保守值） */
        private int maxPerMinute = 10;

        /** 并发发送上限，满了直接丢弃并留痕，不排队 */
        private int inFlightCap = 4;

        public Duration getWindow()
        {
            return window;
        }

        public void setWindow(Duration window)
        {
            this.window = window;
        }

        public int getMaxPerMinute()
        {
            return maxPerMinute;
        }

        public void setMaxPerMinute(int maxPerMinute)
        {
            this.maxPerMinute = maxPerMinute;
        }

        public int getInFlightCap()
        {
            return inFlightCap;
        }

        public void setInFlightCap(int inFlightCap)
        {
            this.inFlightCap = inFlightCap;
        }

    }

    /**
     * 对外机器接入层（{@code /api/v1/outbound/**}）—— 与后台 {@code /outbound/task/*} 的
     * RBAC 登录态是两套完全独立的鉴权：这里只认 X-Api-Key + X-Tenant-Id。
     *
     * <p>默认 {@code enabled=false}：没显式打开并登记 key，这条通道等于不存在（404/503），
     * 不给「先上代码、后补 key」留一个裸奔窗口。
     *
     * <p>key 只存 SHA-256 摘要，来源是部署侧（YAML/env/Vault），不落库、不进日志：
     * 与 {@code CredentialResolver} 同一口径 —— 密钥来源是部署决策，不该由代码库决定。
     */
    public static class Openapi
    {
        /** 对外接入层总开关 */
        private boolean enabled = false;

        /** 单租户每分钟请求上限（本 JVM 窗口，多节点各算各的，配额闸门仍按租户收敛） */
        private int ratePerMinute = 120;

        /** 租户 -> 允许的历史 key 摘要（hex，多个即轮换期并存） */
        private Map<String, List<String>> clients = new LinkedHashMap<>();

        /** 一行式种子（env 友好）：{@code tenant=sha256hex,tenant=sha256hex}，与 clients 合并 */
        private String clientSeed = "";

        public boolean isEnabled()
        {
            return enabled;
        }

        public void setEnabled(boolean enabled)
        {
            this.enabled = enabled;
        }

        public int getRatePerMinute()
        {
            return ratePerMinute;
        }

        public void setRatePerMinute(int ratePerMinute)
        {
            this.ratePerMinute = ratePerMinute;
        }

        public Map<String, List<String>> getClients()
        {
            return clients;
        }

        public void setClients(Map<String, List<String>> clients)
        {
            this.clients = clients;
        }

        public String getClientSeed()
        {
            return clientSeed;
        }

        public void setClientSeed(String clientSeed)
        {
            this.clientSeed = clientSeed;
        }

    }
}
