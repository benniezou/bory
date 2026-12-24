package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundAllowlist;
import com.bory.dataproc.outbound.mapper.ApiOutboundAllowlistMapper;
import com.bory.dataproc.outbound.service.impl.ApiOutboundAllowlistServiceImpl;

/**
 * 白名单动态层的管理侧行为（缓存语义 + 校验护栏 + 删除口径）。
 *
 * <p>库是真的 H2（同一份生产 DDL），缓存是内存假件 —— 这里要证的是「命中不再打库」
 * 「空集是有效答案」「读失败不缓存」「写失败不回滚变更」这组不对称语义，
 * 用真 Redis 反而没法稳定制造故障。
 *
 * @author bory
 */
@DisplayName("外呼白名单服务：缓存语义、模式护栏、物理删除")
class OutboundAllowlistServiceTest
{
    /**
     * Redis 键前缀是运维口径（排障时要按这个前缀 SCAN），所以这里刻意写字面量而不是引用常量：
     * 实现里改名必须连带把这条用例改红。
     */
    private static final String OPS_CACHE_PREFIX = "outbound_allowlist:";

    private OutboundTestHarness db;
    private OutboundProperties props;
    private FakeCache cache;
    private ApiOutboundAllowlistServiceImpl svc;

    @BeforeEach
    void setUp()
    {
        db = OutboundTestHarness.open("allow_" + System.nanoTime());
        props = new OutboundProperties();
        cache = new FakeCache();
        svc = new ApiOutboundAllowlistServiceImpl(db.allowlistMapper, props);
        svc.bindRedisCache(cache);
    }

    @AfterEach
    void tearDown()
    {
        db.close();
    }

    /** 记录读/写次数与 TTL 的内存缓存，可按需制造故障 */
    private static final class FakeCache extends RedisCache
    {
        final Map<String, Object> store = new LinkedHashMap<>();
        final List<Integer> ttlSeconds = new ArrayList<>();
        int reads;
        int writes;
        boolean failOnRead;
        boolean failOnWrite;

        @Override
        @SuppressWarnings("unchecked")
        public <T> T getCacheObject(String key)
        {
            reads++;
            if (failOnRead)
            {
                throw new IllegalStateException("redis down");
            }
            return (T) store.get(key);
        }

        @Override
        public <T> void setCacheObject(String key, T value, Integer timeout, TimeUnit unit)
        {
            writes++;
            if (failOnWrite)
            {
                throw new IllegalStateException("redis readonly");
            }
            store.put(key, value);
            ttlSeconds.add(timeout);
        }

        @Override
        public boolean deleteObject(String key)
        {
            return store.remove(key) != null;
        }

        @Override
        public boolean deleteObject(Collection collection)
        {
            collection.forEach(store::remove);
            return true;
        }

        @Override
        public Collection<String> scanKeys(String pattern)
        {
            String prefix = pattern.endsWith("*") ? pattern.substring(0, pattern.length() - 1) : pattern;
            List<String> out = new ArrayList<>();
            for (String key : store.keySet())
            {
                if (key.startsWith(prefix))
                {
                    out.add(key);
                }
            }
            return out;
        }
    }

    /** 查询/登记三参复用：helper 直接摊成实体字段，管理侧接口只认这三个条件 */
    private static ApiOutboundAllowlist row(String tenant, String pattern, String status)
    {
        ApiOutboundAllowlist r = new ApiOutboundAllowlist();
        r.setTenantId(tenant);
        r.setHostPattern(pattern);
        r.setStatus(status);
        return r;
    }

    private List<String> patternsIn(String tenant)
    {
        return svc.selectAllowlistList(row(tenant, null, null)).stream()
                .map(ApiOutboundAllowlist::getHostPattern).toList();
    }

    // =========================================================================

    @Test
    @DisplayName("读路径：未登记也缓存空集，写操作会失效缓存")
    void emptyAnswerIsCachedThenEvictedOnWrite()
    {
        assertEquals(List.of(), svc.patternsOf("T_NONE"), "未登记租户应当返回空集而不是 null");
        assertEquals(1, cache.writes, "空答案没进缓存，每次投递都要打一次库");
        assertEquals(List.of(OPS_CACHE_PREFIX + "T_NONE"),
                List.copyOf(cache.store.keySet()), "缓存键口径与运维排障预期不符");

        svc.insertAllowlist(row("T_NONE", "late.partner.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");
        assertFalse(cache.store.containsKey(OPS_CACHE_PREFIX + "T_NONE"),
                "新增没有失效缓存，判定会一直读到旧的空答案");
        assertEquals(List.of("late.partner.example.com"), svc.patternsOf("T_NONE"));
    }

    @Test
    @DisplayName("缓存故障只降级不炸链路：读失败退回库，写失败不影响登记")
    void cacheFailureDegradesInsteadOfBreaking()
    {
        svc.insertAllowlist(row("T_C", "api.partner-c.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");

        cache.failOnRead = true;
        assertEquals(List.of("api.partner-c.example.com"), svc.patternsOf("T_C"), "Redis 抖动把已放行租户判死");
        cache.failOnRead = false;

        cache.failOnWrite = true;
        assertNotNull(svc.insertAllowlist(row("T_C", "api.partner-c2.example.com",
                ApiOutboundAllowlist.STATUS_ENABLED), "TEST").getAllowlistId(), "缓存写失败回滚了白名单变更");
        assertEquals(2L, db.allowlistMapper.selectCount(Wrappers.<ApiOutboundAllowlist>lambdaQuery()
                .eq(ApiOutboundAllowlist::getTenantId, "T_C")), "缓存写失败连带把登记一起挡掉了");
        assertEquals(List.of("api.partner-c.example.com", "api.partner-c2.example.com"), patternsIn("T_C"));
        assertEquals(2, svc.patternsOf("T_C").size(), "写失败之后判定读不到已登记的域名");
        assertFalse(cache.store.containsKey(OPS_CACHE_PREFIX + "T_C"), "假件写失败却落了键，用例自证失效");
    }

    @Test
    @DisplayName("缓存 TTL 跟随 refresh-interval，配 0 时夹到 1 秒")
    void ttlFollowsConfiguredInterval()
    {
        props.getPolicy().setRefreshInterval(Duration.ofMinutes(9));
        svc.patternsOf("T_TTL");
        assertEquals(List.of(540), cache.ttlSeconds);

        cache.ttlSeconds.clear();
        props.getPolicy().setRefreshInterval(Duration.ofSeconds(0));
        svc.patternsOf("T_TTL_ZERO");
        assertEquals(List.of(1), cache.ttlSeconds, "TTL 为 0 会让缓存变成纯开销");
    }

    @Test
    @DisplayName("库不可用：按未登记处理、异常不外抛、且失败不进缓存")
    void dbFailureIsNotCached()
    {
        svc.insertAllowlist(row("T_BRK", "api.partner-brk.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");
        assertEquals(1, svc.patternsOf("T_BRK").size());
        int writesAfterWarm = cache.writes;

        try (java.sql.Connection c = db.newConnection(); java.sql.Statement st = c.createStatement())
        {
            st.execute("DROP TABLE api_outbound_allowlist");
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
        cache.store.clear();
        assertEquals(List.of(), svc.patternsOf("T_BRK"), "库挂了应当按未登记处理，让策略回退 YAML");
        assertEquals(writesAfterWarm, cache.writes, "读失败被缓存了 —— 一次抖动会变成 TTL 内的封禁");
    }

    // =========================================================================

    @Test
    @DisplayName("登记：模式归一化 + 雪花主键回填 + 库时钟审计列")
    void insertNormalizesAndStampsAuditColumns()
    {
        ApiOutboundAllowlist saved = svc.insertAllowlist(row("T_IN", "  API.Partner-A.Example.COM ", ""), "zhangsan");
        assertNotNull(saved.getAllowlistId(), "主键没回填，前端拿不到行号");
        assertTrue(saved.getAllowlistId() > 0);
        assertEquals("api.partner-a.example.com", saved.getHostPattern());
        assertEquals(ApiOutboundAllowlist.STATUS_ENABLED, saved.getStatus(), "空状态应当落成启用");
        assertEquals("zhangsan", saved.getCreateBy());
        assertEquals("zhangsan", saved.getUpdateBy());
        Date stamped = saved.getGmtCreate();
        assertNotNull(stamped, "审计列没取库时钟");
        assertTrue(Math.abs(System.currentTimeMillis() - stamped.getTime()) < 10 * 60_000L,
                "登记时刻偏离应用时钟过多: " + stamped);
        assertEquals(stamped, readBack(saved.getAllowlistId()).getGmtCreate(), "写读两侧的审计列不一致");
        assertEquals(List.of("T_IN"), svc.selectTenants(), "租户枚举读出了别的口径");
    }

    private ApiOutboundAllowlist readBack(Long id)
    {
        return db.allowlistMapper.selectById(id);
    }

    @Test
    @DisplayName("重复登记挡成人话，且唯一键是租户内的")
    void duplicateRejectedWithFriendlyMessage()
    {
        svc.insertAllowlist(row("T_DUP", "api.partner-a.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");

        ServiceException pre = assertThrows(ServiceException.class, () -> svc.insertAllowlist(
                row("T_DUP", "API.Partner-A.Example.COM", ApiOutboundAllowlist.STATUS_DISABLED), "TEST"));
        assertTrue(pre.getMessage().contains("已登记"), "提示没说清撞了什么: " + pre.getMessage());

        assertNotNull(svc.insertAllowlist(row("T_DUP_B", "api.partner-a.example.com",
                ApiOutboundAllowlist.STATUS_ENABLED), "TEST").getAllowlistId(), "别的租户被同一条模式挡住了");
    }

    /**
     * 并发下两条预检会同时通过，唯一索引才是最终防线。
     * 这里用桩 mapper 让预检恒为「没有」，验证撞键之后报的仍是业务提示而不是 SQL 异常。
     */
    @Test
    @DisplayName("绕过预检撞唯一键时，报错仍是 ServiceException")
    void uniqueKeyRaceBecomesServiceException()
    {
        ApiOutboundAllowlistMapper blind = mock(ApiOutboundAllowlistMapper.class);
        when(blind.selectCount(any())).thenReturn(0L);
        when(blind.selectDbNow()).thenReturn(new Date());
        when(blind.insert(any(ApiOutboundAllowlist.class))).thenThrow(new org.springframework.dao.DuplicateKeyException("uk_allow_tenant_pattern"));
        ApiOutboundAllowlistServiceImpl raced = new ApiOutboundAllowlistServiceImpl(blind, props);

        ServiceException friendly = assertThrows(ServiceException.class,
                () -> raced.insertAllowlist(row("T_RACE", "api.partner-a.example.com",
                        ApiOutboundAllowlist.STATUS_ENABLED), "TEST"));
        assertTrue(friendly.getMessage().contains("已登记"), friendly.getMessage());
    }

    @Test
    @DisplayName("停用即退出判定但不删行：收紧动作要留痕")
    void disableRemovesFromDecisionAndKeepsRow()
    {
        ApiOutboundAllowlist saved = svc.insertAllowlist(
                row("T_OFF", "api.partner-off.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");
        assertEquals(1, svc.patternsOf("T_OFF").size());

        ApiOutboundAllowlist patch = new ApiOutboundAllowlist();
        patch.setAllowlistId(saved.getAllowlistId());
        patch.setHostPattern("api.partner-off.example.com");
        patch.setStatus(ApiOutboundAllowlist.STATUS_DISABLED);
        patch.setRemark("合作方退出");
        assertEquals(1, svc.updateAllowlist(patch, "boss"));

        assertEquals(List.of(), svc.patternsOf("T_OFF"), "停用行仍在判定里");
        assertEquals(1L, db.allowlistMapper.selectCount(Wrappers.<ApiOutboundAllowlist>lambdaQuery()
                .eq(ApiOutboundAllowlist::getTenantId, "T_OFF")), "停用把行删了，台账断档");
        ApiOutboundAllowlist after = db.allowlistMapper.selectById(saved.getAllowlistId());
        assertEquals("合作方退出", after.getRemark());
        assertEquals("boss", after.getUpdateBy());
        assertEquals(saved.getCreateBy(), after.getCreateBy(), "编辑覆盖了创建人");
    }

    @Test
    @DisplayName("编辑的输入边界：不换租户、不改不存在的行、缺号直接挡")
    void updateGuardsTenantAndExistence()
    {
        ApiOutboundAllowlist saved = svc.insertAllowlist(
                row("T_LOCK", "api.partner-lock.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");

        ApiOutboundAllowlist move = new ApiOutboundAllowlist();
        move.setAllowlistId(saved.getAllowlistId());
        move.setTenantId("T_STOLEN");
        move.setHostPattern("api.partner-lock.example.com");
        ServiceException tenantErr = assertThrows(ServiceException.class, () -> svc.updateAllowlist(move, "TEST"));
        assertTrue(tenantErr.getMessage().contains("不允许变更租户"), tenantErr.getMessage());

        ApiOutboundAllowlist ghost = new ApiOutboundAllowlist();
        ghost.setAllowlistId(999_999_999_999L);
        ghost.setHostPattern("api.partner-lock.example.com");
        assertThrows(ServiceException.class, () -> svc.updateAllowlist(ghost, "TEST"));
        assertThrows(ServiceException.class, () -> svc.updateAllowlist(row("T_LOCK", "x.example.com", "0"), "TEST"));
        assertThrows(ServiceException.class, () -> svc.selectAllowlistById(null));
        assertThrows(ServiceException.class, () -> svc.insertAllowlist(null, "TEST"));
        assertThrows(ServiceException.class, () -> svc.deleteAllowlist(List.of(), "TEST"));
    }

    @Test
    @DisplayName("删除是物理的：删完能重新登记同一条，删不存在的号返回 0")
    void deleteIsPhysicalAndFreesTheKey()
    {
        ApiOutboundAllowlist saved = svc.insertAllowlist(
                row("T_DEL", "api.partner-del.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");
        // 先把缓存焐热：否则「删除后没失效缓存」这条断言永远读的是未命中路径，测不出东西
        assertEquals(List.of("api.partner-del.example.com"), svc.patternsOf("T_DEL"));
        assertEquals(1, svc.deleteAllowlist(List.of(saved.getAllowlistId()), "TEST"));
        assertEquals(0L, db.allowlistMapper.selectCount(Wrappers.<ApiOutboundAllowlist>lambdaQuery()
                .eq(ApiOutboundAllowlist::getTenantId, "T_DEL")), "留了软删行，重新登记会撞唯一键");
        assertEquals(List.of(), svc.patternsOf("T_DEL"), "删除后缓存还留着旧域名");

        assertNotNull(svc.insertAllowlist(row("T_DEL", "api.partner-del.example.com",
                ApiOutboundAllowlist.STATUS_ENABLED), "TEST").getAllowlistId(), "删掉后同一条登记不回来");
        assertEquals(0, svc.deleteAllowlist(List.of(123_456_789L), "TEST"), "删不存在的号不该报错");
    }

    @Test
    @DisplayName("refreshCache 只清白名单键；没接 Redis 时返回 0 且判定仍可用")
    void refreshOnlyTouchesOwnKeys()
    {
        svc.insertAllowlist(row("T_R1", "api.one.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");
        svc.insertAllowlist(row("T_R2", "api.two.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");
        svc.patternsOf("T_R1");
        svc.patternsOf("T_R2");
        cache.store.put("sys_dict:sys_common_status", List.of("keep-me"));

        assertEquals(2, svc.refreshCache(), "整体失效把别人的键也算进去了");
        assertTrue(cache.store.containsKey("sys_dict:sys_common_status"), "误删非白名单缓存");
        assertFalse(cache.store.keySet().stream().anyMatch(k -> k.startsWith(OPS_CACHE_PREFIX)));
        assertEquals(List.of("api.one.example.com"), svc.patternsOf("T_R1"), "刷新后读不到库里的值");

        ApiOutboundAllowlistServiceImpl noCache = new ApiOutboundAllowlistServiceImpl(db.allowlistMapper, props);
        assertEquals(0, noCache.refreshCache(), "没接 Redis 时刷新接口应当安静返回 0");
        assertEquals(List.of("api.one.example.com"), noCache.patternsOf("T_R1"), "没 Redis 也要能判定");
    }

    // =========================================================================

    /**
     * 护栏走登记入口而不是直接调内部方法：只有这样才能证明它真的接在写路径上，
     * 而不是一个没人调用的校验函数。
     */
    @Test
    @DisplayName("模式护栏：只收主机名且归一化，通配至少两级")
    void patternGuardrailMatrix()
    {
        assertEquals("api.partner.example.com",
                svc.insertAllowlist(row("T_OK1", " API.Partner.Example.COM ", "0"), "TEST").getHostPattern());
        assertEquals("*.partner.example.com",
                svc.insertAllowlist(row("T_OK2", "*.partner.example.com", "0"), "TEST").getHostPattern());
        assertEquals("127.0.0.1",
                svc.insertAllowlist(row("T_OK3", "127.0.0.1", "0"), "TEST").getHostPattern());
        assertEquals(List.of("api.partner.example.com"), svc.patternsOf("T_OK1"), "入库归一化没作用到判定侧");

        for (String bad : new String[] { null, "", "   ", "*", "*.com", "*.co", "**.example.com",
                "a*b.example.com", "https://api.example.com", "api.example.com:8443", "api.example.com/hook",
                "user@api.example.com", "localhost", "oa", "api..example.com", ".example.com", "example.com.",
                "-bad.example.com", "bad-.example.com", "\u00fcndocumented.example.com", "a b.example.com",
                "a." + "b".repeat(64) + ".example.com", "x".repeat(250) + ".com" })
        {
            ServiceException e = assertThrows(ServiceException.class,
                    () -> svc.insertAllowlist(row("T_BAD", bad, "0"), "TEST"), "该挡的放过了: " + bad);
            assertNotNull(e.getMessage(), String.valueOf(bad));
        }
        assertTrue(svc.selectAllowlistList(row("T_BAD", null, null)).isEmpty(), "被拦的模式留下了脏行");

        // 状态与租户口径同级：写个 2 进去等于造一条判定永远读不到的行
        assertThrows(ServiceException.class, () -> svc.insertAllowlist(row("T_ST", "api.a.example.com", "2"), "TEST"));
        assertThrows(ServiceException.class, () -> svc.insertAllowlist(row("  ", "api.a.example.com", "0"), "TEST"));
        assertThrows(ServiceException.class, () -> svc.insertAllowlist(
                row("T_" + "L".repeat(64), "api.a.example.com", "0"), "TEST"));
    }

    @Test
    @DisplayName("列表过滤：租户与状态精确、模式按包含匹配")
    void listFiltersUseEqualityAndLiteralLike()
    {
        svc.insertAllowlist(row("T_Q", "api.alpha.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");
        svc.insertAllowlist(row("T_Q", "*.beta.example.com", ApiOutboundAllowlist.STATUS_DISABLED), "TEST");
        svc.insertAllowlist(row("T_OTHER", "api.gamma.example.com", ApiOutboundAllowlist.STATUS_ENABLED), "TEST");

        assertEquals(List.of("*.beta.example.com", "api.alpha.example.com"), patternsIn("T_Q"), "列表排序不稳定");
        assertEquals(1, svc.selectAllowlistList(row("T_Q", null, ApiOutboundAllowlist.STATUS_DISABLED)).size());
        assertEquals(List.of("api.alpha.example.com"),
                svc.selectAllowlistList(row(null, "alpha", null)).stream()
                        .map(ApiOutboundAllowlist::getHostPattern).toList());
        assertEquals(List.of("*.beta.example.com"), svc.selectAllowlistList(row(null, "*", null)).stream()
                .map(ApiOutboundAllowlist::getHostPattern).toList(), "* 被当成通配符处理了");

        // % 与 _ 是 SQL LIKE 自己的元字符，搜索框按通配展开；值走 #{} 绑定所以不构成注入，
        // 安全边界在登记侧的模式护栏。这里锁定行为，将来改成拼接要能被发现。
        assertEquals(3, svc.selectAllowlistList(row(null, "%", null)).size(), "% 的 LIKE 语义变了");
        assertEquals(3, svc.selectAllowlistList(row(null, "_", null)).size(), "元字符把查询打挂了");
        assertEquals(List.of("T_OTHER", "T_Q"), svc.selectTenants());
    }
}
