package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetDepreciation;
import com.bory.asset.mapper.AssetDepreciationMapper;
import com.bory.asset.service.impl.support.AssetDepreciationReversalService;
import com.bory.asset.support.AssetTestSupport;
import com.bory.asset.task.AssetDepreciationWatchdogTask;
import com.bory.system.service.ISysConfigService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetDepreciationWatchdogTaskTest
{
    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetDepreciation.class);
    }

    @Test
    @DisplayName("看门狗：RUNNING 超时与 FAILED 未冲销两类残留都进冲销")
    void recoverBothKinds()
    {
        List<String> reverses = new ArrayList<>();
        List<LambdaQueryWrapper<AssetDepreciation>> wrappers = new ArrayList<>();
        AssetDepreciationWatchdogTask task = task(
                List.of(batch(1L, "RUNNING")), List.of(batch(2L, "FAILED")), null, reverses, null, wrappers);

        int recovered = task.recoverStaleRuns();

        assertEquals(2, recovered);
        assertEquals(List.of("1:FAILED", "2:FAILED"), reverses);

        // 扫描谓词必须锁定（替身不过滤，唯有用 wrapper 参数证明条件正确）
        assertEquals(2, wrappers.size());
        LambdaQueryWrapper<AssetDepreciation> runningQuery = wrappers.get(0);
        // getSqlSegment 触发 WHERE 参数入表（MP 惰性生成），先调再断言
        String runningSql = runningQuery.getSqlSegment();
        assertTrue(runningSql.contains("batch_type"));
        assertTrue(runningSql.contains("batch_status"));
        assertTrue(runningSql.contains("start_time"));
        assertTrue(runningQuery.getParamNameValuePairs().values().contains("NORMAL"));
        assertTrue(runningQuery.getParamNameValuePairs().values().contains("RUNNING"));
        assertDeadlineNear(runningQuery, 30);

        LambdaQueryWrapper<AssetDepreciation> failedQuery = wrappers.get(1);
        String failedSql = failedQuery.getSqlSegment();
        assertTrue(failedSql.contains("batch_status"));
        assertTrue(failedSql.contains("reversed_by_id IS NULL"));
        assertTrue(failedQuery.getParamNameValuePairs().values().contains("NORMAL"));
        assertTrue(failedQuery.getParamNameValuePairs().values().contains("FAILED"));
    }

    @Test
    @DisplayName("看门狗：单条冲销抛错不中断整轮，返回成功条数")
    void singleFailureDoesNotAbort()
    {
        List<String> reverses = new ArrayList<>();
        AssetDepreciationWatchdogTask task = task(
                List.of(batch(1L, "RUNNING"), batch(2L, "RUNNING")), List.of(), 1L, reverses, null, new ArrayList<>());

        assertEquals(1, task.recoverStaleRuns());
        assertEquals(List.of("2:FAILED"), reverses);
    }

    @Test
    @DisplayName("看门狗：配置缺失时超时阈值回落 30 分钟，空结果不冲销")
    void defaultsStaleMinutesTo30WhenConfigMissing()
    {
        List<LambdaQueryWrapper<AssetDepreciation>> wrappers = new ArrayList<>();
        // 生产实现 SysConfigServiceImpl 缺失时返回空串，用空串而非 null 贴近现网路径
        AssetDepreciationWatchdogTask task = task(
                List.of(), List.of(), null, new ArrayList<>(), "", wrappers);

        assertEquals(0, task.recoverStaleRuns());
        assertDeadlineNear(wrappers.get(0), 30);
    }

    @Test
    @DisplayName("看门狗：配置生效时按配置分钟数扫描")
    void honorsConfiguredStaleMinutes()
    {
        List<LambdaQueryWrapper<AssetDepreciation>> wrappers = new ArrayList<>();
        AssetDepreciationWatchdogTask task = task(
                List.of(), List.of(), null, new ArrayList<>(), "120", wrappers);

        assertEquals(0, task.recoverStaleRuns());
        assertDeadlineNear(wrappers.get(0), 120);
    }

    /**
     * 第一次 selectList 返回 RUNNING 残留，第二次返回 FAILED 未冲销；reverse 替身用匿名子类
     * （JDK 动态代理只能代理接口）。failingId 命中时抛错，用于验证单条失败不中断；
     * staleMinutesConfig 为 null 或空串都表示配置缺失。
     */
    private AssetDepreciationWatchdogTask task(List<AssetDepreciation> runningRound,
            List<AssetDepreciation> failedRound, Long failingId, List<String> reverses,
            String staleMinutesConfig, List<LambdaQueryWrapper<AssetDepreciation>> wrappers)
    {
        AtomicInteger round = new AtomicInteger();
        AssetDepreciationWatchdogTask task = new AssetDepreciationWatchdogTask();
        AssetTestSupport.inject(task, AssetDepreciationWatchdogTask.class, "depreciationMapper",
                AssetTestSupport.proxy(AssetDepreciationMapper.class, (m, a) -> {
                    if (!"selectList".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    @SuppressWarnings("unchecked")
                    LambdaQueryWrapper<AssetDepreciation> wrapper = (LambdaQueryWrapper<AssetDepreciation>) a[0];
                    wrappers.add(wrapper);
                    return round.getAndIncrement() == 0 ? runningRound : failedRound;
                }));
        AssetTestSupport.inject(task, AssetDepreciationWatchdogTask.class, "reversalService",
                new AssetDepreciationReversalService()
                {
                    @Override
                    public Long reverse(Long batchId, String targetStatus, String reason)
                    {
                        if (failingId != null && failingId.equals(batchId))
                        {
                            throw new IllegalStateException("模拟并发冲突");
                        }
                        reverses.add(batchId + ":" + targetStatus);
                        return 99L;
                    }
                });
        AssetTestSupport.inject(task, AssetDepreciationWatchdogTask.class, "configService",
                AssetTestSupport.proxy(ISysConfigService.class, (m, a) -> {
                    if (!"selectConfigByKey".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    if (!"asset.depreciation.staleMinutes".equals(a[0]))
                    {
                        throw new IllegalStateException("读错配置键：" + a[0]);
                    }
                    return staleMinutesConfig;
                }));
        return task;
    }

    /** 断言查询里带了「now - minutes」附近的截止时间参数 */
    private static void assertDeadlineNear(LambdaQueryWrapper<AssetDepreciation> query, int minutes)
    {
        long now = System.currentTimeMillis();
        query.getSqlSegment();
        assertTrue(query.getParamNameValuePairs().values().stream()
                .anyMatch(v -> v instanceof Date d
                        && d.after(new Date(now - (minutes + 1) * 60_000L))
                        && d.before(new Date(now - (minutes - 1) * 60_000L))),
                "缺少 now-" + minutes + "min 附近的截止时间参数");
    }

    private static AssetDepreciation batch(Long id, String status)
    {
        AssetDepreciation batch = new AssetDepreciation();
        batch.setId(id);
        batch.setBatchNo("DEP-202612-000" + id);
        batch.setBatchType("NORMAL");
        batch.setBatchStatus(status);
        return batch;
    }
}
