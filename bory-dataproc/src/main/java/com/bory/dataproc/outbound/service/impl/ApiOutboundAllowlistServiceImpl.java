package com.bory.dataproc.outbound.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundAllowlist;
import com.bory.dataproc.outbound.mapper.ApiOutboundAllowlistMapper;
import com.bory.dataproc.outbound.policy.TenantAllowlistSource;
import com.bory.dataproc.outbound.service.IApiOutboundAllowlistService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 白名单动态层实现：既是管理入口，也是策略判定读的 {@link TenantAllowlistSource}。
 *
 * <p>读路径缓存走 Redis（有则用，没有则每次读库）：判定发生在每次投递上，
 * 而管理写入是分钟级操作 —— 不加缓存等于让运维页面的读写比放大到投递链路上。
 * 缓存键 {@code outbound_allowlist:<tenant>}，TTL 取 {@code policy.refresh-interval}：
 * 即使某个节点漏了主动失效，最迟一个 TTL 后也读到新值。
 *
 * <p>三条刻意的不对称：
 * <ul>
 *   <li><b>空集是有效答案</b>：该租户确实一条没登记时也写缓存（判定侧据此回退 YAML），
 *       不这样每次判定都要打一次库；</li>
 *   <li><b>读失败不缓存</b>：库抖一下就让租户在 TTL 内一直读到空，等于把故障做成了一次封禁；</li>
 *   <li><b>写失败只告警</b>：Redis 不可用时判定退回读库，白名单变更本身不能因为缓存挂了而回滚。</li>
 * </ul>
 *
 * <p>模式串在入库前收敛成判定侧期望的形态（小写、无协议无端口、通配后至少两级），
 * 因为 {@code AllowlistTargetPolicy.matchesAny} 是纯后缀比较：一条 {@code *.com}
 * 就把整个 .com 域放进白名单，而页面看上去只放开了「一个域名」。
 *
 * @author bory
 */
@Service
public class ApiOutboundAllowlistServiceImpl implements IApiOutboundAllowlistService, TenantAllowlistSource
{
    private static final Logger log = LoggerFactory.getLogger(ApiOutboundAllowlistServiceImpl.class);

    /** 判定读缓存的键前缀（与 sys_dict:/sys_config: 同属「改库后最迟 TTL 内全网生效」那一类） */
    static final String CACHE_PREFIX = "outbound_allowlist:";

    /** 与 api_outbound_allowlist.tenant_id 列宽一致 */
    private static final int TENANT_MAX_LEN = 64;

    private final ApiOutboundAllowlistMapper mapper;
    private final OutboundProperties props;

    /**
     * 没有 Redis 也能跑（单机部署、单测）：退化成每次读库，判定口径完全不变。
     * 因此这里 required = false，而不是让白名单管理绑死在缓存组件上。
     */
    @Autowired(required = false)
    private RedisCache redisCache;

    public ApiOutboundAllowlistServiceImpl(ApiOutboundAllowlistMapper mapper, OutboundProperties props)
    {
        this.mapper = mapper;
        this.props = props;
    }

    /** 测试装配用（生产走字段注入） */
    public void bindRedisCache(RedisCache redisCache)
    {
        this.redisCache = redisCache;
    }

    // =========================================================================
    // 判定侧（TenantAllowlistSource）
    // =========================================================================

    @Override
    public List<String> patternsOf(String tenantId)
    {
        String tenant = blankToNull(tenantId);
        if (tenant == null)
        {
            return List.of();
        }
        List<String> cached = readCache(tenant);
        if (cached != null)
        {
            return cached;
        }
        try
        {
            List<String> rows = mapper.selectEnabledPatterns(tenant);
            List<String> patterns = rows == null ? List.of() : List.copyOf(rows);
            writeCache(tenant, patterns);
            return patterns;
        }
        catch (RuntimeException e)
        {
            // 表还没建 / 库不可达：按「没登记」交给策略回退 YAML，异常不能顺着投递链路炸出去
            log.warn("动态白名单读库失败，本次按未登记处理（回退 YAML 兜底）: tenant={} err={}", tenant, e.toString());
            return List.of();
        }
    }

    // =========================================================================
    // 管理侧
    // =========================================================================

    @Override
    public List<ApiOutboundAllowlist> selectAllowlistList(ApiOutboundAllowlist query)
    {
        return mapper.selectList(buildListWrapper(query));
    }

    @Override
    public IPage<ApiOutboundAllowlist> selectAllowlistPage(Page<ApiOutboundAllowlist> page, ApiOutboundAllowlist query)
    {
        return mapper.selectPage(page, buildListWrapper(query));
    }

    @Override
    public ApiOutboundAllowlist selectAllowlistById(Long allowlistId)
    {
        if (allowlistId == null)
        {
            throw new ServiceException("白名单记录号不能为空");
        }
        return mapper.selectById(allowlistId);
    }

    @Override
    public List<String> selectTenants()
    {
        return mapper.selectDistinctTenants();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApiOutboundAllowlist insertAllowlist(ApiOutboundAllowlist row, String operator)
    {
        if (row == null)
        {
            throw new ServiceException("白名单内容不能为空");
        }
        String tenant = requireTenant(row.getTenantId());
        String pattern = normalizePattern(row.getHostPattern());
        String status = normalizeStatus(row.getStatus());
        String who = operator == null || operator.isBlank() ? "SYSTEM" : operator.trim();

        // 预检给一句人话；真正的互斥由 uk_allow_tenant_pattern 保证（并发下预检会双双通过）
        if (existsPattern(tenant, pattern, null))
        {
            throw new ServiceException("该租户已登记同样的域名模式: " + tenant + " / " + pattern);
        }

        Date now = mapper.selectDbNow();
        ApiOutboundAllowlist entity = new ApiOutboundAllowlist();
        entity.setTenantId(tenant);
        entity.setHostPattern(pattern);
        entity.setStatus(status);
        entity.setRemark(trimToNull(row.getRemark()));
        entity.setCreateBy(who);
        entity.setGmtCreate(now);
        entity.setUpdateBy(who);
        entity.setGmtModified(now);
        try
        {
            mapper.insert(entity);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该租户已登记同样的域名模式: " + tenant + " / " + pattern);
        }
        evict(tenant);
        log.info("外呼白名单新增: tenant={} pattern={} status={} operator={}", tenant, pattern, status, who);
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateAllowlist(ApiOutboundAllowlist row, String operator)
    {
        if (row == null || row.getAllowlistId() == null)
        {
            throw new ServiceException("白名单记录号不能为空");
        }
        ApiOutboundAllowlist db = mapper.selectById(row.getAllowlistId());
        if (db == null)
        {
            throw new ServiceException("白名单记录不存在: " + row.getAllowlistId());
        }
        String tenant = db.getTenantId();
        String incomingTenant = blankToNull(row.getTenantId());
        if (incomingTenant != null && !incomingTenant.equals(tenant))
        {
            // 改租等于把一条已审批的放开挪到另一个信任边界上，台账会对不上；要换租户就新增 + 停用原行
            throw new ServiceException("不允许变更租户，请新增记录并停用原记录");
        }
        String pattern = normalizePattern(row.getHostPattern());
        String status = normalizeStatus(row.getStatus());
        String who = operator == null || operator.isBlank() ? "SYSTEM" : operator.trim();
        if (existsPattern(tenant, pattern, row.getAllowlistId()))
        {
            throw new ServiceException("该租户已登记同样的域名模式: " + tenant + " / " + pattern);
        }

        // 显式 set：空 wrapper 会把没传的列一起清掉，而这里只该动模式、状态、备注与更新留痕
        LambdaUpdateWrapper<ApiOutboundAllowlist> w = Wrappers.<ApiOutboundAllowlist>lambdaUpdate()
                .eq(ApiOutboundAllowlist::getAllowlistId, row.getAllowlistId())
                .set(ApiOutboundAllowlist::getHostPattern, pattern)
                .set(ApiOutboundAllowlist::getStatus, status)
                .set(ApiOutboundAllowlist::getUpdateBy, who)
                .set(ApiOutboundAllowlist::getGmtModified, mapper.selectDbNow());
        if (row.getRemark() != null)
        {
            w.set(ApiOutboundAllowlist::getRemark, trimToNull(row.getRemark()));
        }
        int rows;
        try
        {
            rows = mapper.update(null, w);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该租户已登记同样的域名模式: " + tenant + " / " + pattern);
        }
        evict(tenant);
        if (rows > 0)
        {
            log.info("外呼白名单变更: id={} tenant={} {} -> {} status={} operator={}",
                    row.getAllowlistId(), tenant, db.getHostPattern(), pattern, status, who);
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteAllowlist(List<Long> allowlistIds, String operator)
    {
        if (allowlistIds == null || allowlistIds.isEmpty())
        {
            throw new ServiceException("请选择要删除的白名单记录");
        }
        List<ApiOutboundAllowlist> rows = mapper.selectByIds(allowlistIds);
        if (rows == null || rows.isEmpty())
        {
            return 0;
        }
        // 物理删除（表刻意没有 del_flag）：软删行会占住 uk_allow_tenant_pattern，
        // 「删掉再登记同一条」直接撞唯一键。收紧用停用，清除痕迹才用删除。
        int deleted = mapper.deleteByIds(rows.stream().map(ApiOutboundAllowlist::getAllowlistId).toList());
        Set<String> tenants = new LinkedHashSet<>();
        for (ApiOutboundAllowlist row : rows)
        {
            tenants.add(row.getTenantId());
        }
        evictAll(tenants);
        log.info("外呼白名单删除 {} 条: tenants={} operator={}", deleted, tenants,
                operator == null || operator.isBlank() ? "SYSTEM" : operator.trim());
        return deleted;
    }

    @Override
    public int refreshCache()
    {
        if (redisCache == null)
        {
            return 0;
        }
        try
        {
            Collection<String> keys = redisCache.scanKeys(CACHE_PREFIX + "*");
            if (keys == null || keys.isEmpty())
            {
                return 0;
            }
            redisCache.deleteObject(keys);
            return keys.size();
        }
        catch (RuntimeException e)
        {
            log.warn("白名单缓存整体失效失败（TTL 到点自然刷新）: {}", e.toString());
            return 0;
        }
    }

    // =========================================================================
    // 缓存
    // =========================================================================

    /** 命中返回不可变清单（含空集），未命中或异常返回 null —— 用 null 区分「没缓存」与「缓存了空」 */
    private List<String> readCache(String tenant)
    {
        if (redisCache == null)
        {
            return null;
        }
        try
        {
            Object value = redisCache.getCacheObject(CACHE_PREFIX + tenant);
            if (!(value instanceof List<?> list))
            {
                return null;
            }
            List<String> out = new ArrayList<>(list.size());
            for (Object item : list)
            {
                if (!(item instanceof String s))
                {
                    // 序列化器换型 / 脏键：当成未命中重读库，而不是把 ClassCastException 抛进投递链路
                    log.warn("白名单缓存值形态异常，忽略缓存: tenant={} type={}", tenant,
                            item == null ? "null" : item.getClass().getName());
                    return null;
                }
                out.add(s);
            }
            return List.copyOf(out);
        }
        catch (RuntimeException e)
        {
            log.warn("白名单缓存读失败，退回读库: tenant={} err={}", tenant, e.toString());
            return null;
        }
    }

    private void writeCache(String tenant, List<String> patterns)
    {
        if (redisCache == null)
        {
            return;
        }
        try
        {
            redisCache.setCacheObject(CACHE_PREFIX + tenant, patterns, cacheTtlSeconds(), TimeUnit.SECONDS);
        }
        catch (RuntimeException e)
        {
            log.warn("白名单缓存写失败（不影响判定，下次读库）: tenant={} err={}", tenant, e.toString());
        }
    }

    private void evict(String tenant)
    {
        if (redisCache == null || tenant == null)
        {
            return;
        }
        try
        {
            redisCache.deleteObject(CACHE_PREFIX + tenant);
        }
        catch (RuntimeException e)
        {
            log.warn("白名单缓存失效失败，最迟 {} 秒后各节点自然刷新: tenant={} err={}",
                    cacheTtlSeconds(), tenant, e.toString());
        }
    }

    private void evictAll(Set<String> tenants)
    {
        for (String tenant : tenants)
        {
            evict(tenant);
        }
    }

    /** 下限 1 秒：配置写 0 会让「缓存」变成每次读写各打一次库 + 一次空 TTL 的 setex */
    private int cacheTtlSeconds()
    {
        long seconds = props.getPolicy().getRefreshInterval().getSeconds();
        return (int) Math.max(1L, Math.min(seconds, Integer.MAX_VALUE));
    }

    // =========================================================================
    // 校验
    // =========================================================================

    private boolean existsPattern(String tenant, String pattern, Long excludeId)
    {
        return mapper.selectCount(Wrappers.<ApiOutboundAllowlist>lambdaQuery()
                .eq(ApiOutboundAllowlist::getTenantId, tenant)
                .eq(ApiOutboundAllowlist::getHostPattern, pattern)
                .ne(excludeId != null, ApiOutboundAllowlist::getAllowlistId, excludeId)) > 0;
    }

    private LambdaQueryWrapper<ApiOutboundAllowlist> buildListWrapper(ApiOutboundAllowlist query)
    {
        LambdaQueryWrapper<ApiOutboundAllowlist> w = Wrappers.lambdaQuery();
        if (query != null)
        {
            String tenant = blankToNull(query.getTenantId());
            String status = blankToNull(query.getStatus());
            String pattern = blankToNull(query.getHostPattern());
            w.eq(tenant != null, ApiOutboundAllowlist::getTenantId, tenant);
            w.eq(status != null, ApiOutboundAllowlist::getStatus, status);
            // 通配行以 * 开头，前缀匹配会让输入 "*.ex" 变成通配符本身，这里用包含匹配并把 * 当普通字符
            w.like(pattern != null, ApiOutboundAllowlist::getHostPattern, pattern);
        }
        w.orderByAsc(ApiOutboundAllowlist::getTenantId).orderByAsc(ApiOutboundAllowlist::getHostPattern);
        return w;
    }

    private static String requireTenant(String raw)
    {
        String tenant = blankToNull(raw);
        if (tenant == null)
        {
            throw new ServiceException("租户不能为空");
        }
        if (tenant.length() > TENANT_MAX_LEN)
        {
            throw new ServiceException("租户长度不能超过 " + TENANT_MAX_LEN + " 个字符");
        }
        return tenant;
    }

    /**
     * 模式串归一化 + 护栏。判定侧是纯字符串后缀比较，所以「看着安全」的写法必须在这里挡掉：
     * <ul>
     *   <li>{@code *.com} / {@code *.co} —— 通配后无二级域，一条顶全域；</li>
     *   <li>{@code *} —— 全放开；</li>
     *   <li>带协议/端口/路径/ userinfo 的串 —— 判定只看 host，写进去等于让台账口径与判定口径不一致；</li>
     *   <li>单标签名（{@code localhost}、{@code oa}） —— 出网目标不该依赖本机解析名。</li>
     * </ul>
     * 公共后缀（{@code *.co.uk}）不做清单校验：那需要 PSL 名单，代价远大于收益，
     * 由登记备注 + 操作日志留痕兜住。
     */
    static String normalizePattern(String raw)
    {
        if (raw == null || raw.isBlank())
        {
            throw new ServiceException("域名模式不能为空");
        }
        String p = raw.trim().toLowerCase(Locale.ROOT);
        if (p.length() > 253)
        {
            throw new ServiceException("域名模式过长（上限 253 字符）");
        }
        boolean wildcard = p.startsWith("*.");
        String host = wildcard ? p.substring(2) : p;
        if (host.indexOf('*') >= 0 || host.indexOf('?') >= 0)
        {
            throw new ServiceException("通配只允许写成前缀 *.example.com 的形式");
        }
        if (host.indexOf(':') >= 0 || host.indexOf('/') >= 0 || host.indexOf('@') >= 0
                || host.indexOf('#') >= 0 || host.indexOf(' ') >= 0)
        {
            throw new ServiceException("域名模式不含协议、端口、路径与用户信息，只写主机名");
        }
        String[] labels = host.split("\\.", -1);
        if (labels.length < 2)
        {
            throw new ServiceException(wildcard
                    ? "通配模式至少两级（*.example.com），*.com 这类会放开整个顶级域"
                    : "请填写完整主机名（含点），单标签名不参与出网判定");
        }
        for (String label : labels)
        {
            if (!isLegalLabel(label))
            {
                throw new ServiceException("域名模式含非法标签: " + label);
            }
        }
        return wildcard ? "*." + host : host;
    }

    /** RFC1123 主机标签（首尾字母数字、中间可含短横），外加 IPv4 的数字标签 */
    private static boolean isLegalLabel(String label)
    {
        if (label.isEmpty() || label.length() > 63)
        {
            return false;
        }
        for (int i = 0; i < label.length(); i++)
        {
            char c = label.charAt(i);
            boolean alnum = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
            if (!alnum && (i == 0 || i == label.length() - 1 || c != '-'))
            {
                return false;
            }
        }
        return true;
    }

    private static String normalizeStatus(String raw)
    {
        String status = raw == null ? ApiOutboundAllowlist.STATUS_ENABLED : raw.trim();
        if (status.isEmpty())
        {
            return ApiOutboundAllowlist.STATUS_ENABLED;
        }
        if (!ApiOutboundAllowlist.STATUS_ENABLED.equals(status)
                && !ApiOutboundAllowlist.STATUS_DISABLED.equals(status))
        {
            throw new ServiceException("状态只允许 0（启用）或 1（停用）");
        }
        return status;
    }

    private static String blankToNull(String s)
    {
        if (s == null)
        {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String trimToNull(String s)
    {
        return s == null ? null : s.trim();
    }
}
