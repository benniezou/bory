package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetDepreciation;
import com.bory.asset.mapper.AssetDepreciationMapper;
import com.bory.asset.service.impl.support.AssetDepreciationBatchGuard;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.exception.ServiceException;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class AssetDepreciationBatchGuardTest
{
    private static final AtomicReference<LambdaQueryWrapper<AssetDepreciation>> ACTIVE_QUERY =
            new AtomicReference<>();

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetDepreciation.class);
    }

    @Test
    @DisplayName("建 RUNNING 批：账期闸门按公司+期间判定，批次带 asset_total/trigger_source")
    void createRunningScopedGate()
    {
        AtomicReference<AssetDepreciation> inserted = new AtomicReference<>();
        AssetDepreciationBatchGuard guard = guard(0L, inserted, null);

        AssetDepreciation batch = guard.createRunning("2026-11", 2, "MANUAL", 9L);

        assertEquals("RUNNING", batch.getBatchStatus());
        assertEquals("NORMAL", batch.getBatchType());
        assertEquals("2026-11", batch.getPeriodMonth());
        assertEquals(2, batch.getAssetTotal().intValue());
        assertEquals("MANUAL", batch.getTriggerSource());
        assertEquals(9L, batch.getJobId().longValue());
        assertEquals("DEP-202612-0001", batch.getBatchNo());
        assertEquals(0, new java.math.BigDecimal("0").compareTo(batch.getTotalDepreciationAmount()));
        assertEquals(1, inserted.get().getId().longValue());

        String sql = ACTIVE_QUERY.get().getSqlSegment();
        assertTrue(sql.contains("company_id"));
        assertTrue(sql.contains("period_month"));
        assertTrue(sql.contains("batch_type"));
        assertTrue(sql.contains("batch_status"));
    }

    @Test
    @DisplayName("同期间已有活批次时拒绝建批")
    void duplicateActivePeriodRejected()
    {
        AssetDepreciationBatchGuard guard = guard(1L, new AtomicReference<>(), null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> guard.createRunning("2026-11", 0, "MANUAL", null));
        assertEquals("本期已计提：2026-11", ex.getMessage());
    }

    @Test
    @DisplayName("并发越过预检时唯一键兜底，同样转「本期已计提」")
    void duplicateKeyMappedToFriendlyMessage()
    {
        AssetDepreciationBatchGuard guard = guard(0L, new AtomicReference<>(), new DuplicateKeyException("uk"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> guard.createRunning("2026-11", 0, "MANUAL", null));
        assertEquals("本期已计提：2026-11", ex.getMessage());
    }

    @Test
    @DisplayName("收尾 POSTED 回填资产数/合计/结束时间/耗时")
    void finalizePostedWritesSummary()
    {
        AtomicReference<LambdaUpdateWrapper<AssetDepreciation>> update = new AtomicReference<>();
        AssetDepreciationBatchGuard guard = guard(0L, new AtomicReference<>(), null, update);

        guard.finalizePosted(700L, 2, new BigDecimal("3166.66"), new Date());

        String sets = update.get().getSqlSet();
        assertTrue(sets.contains("batch_status"));
        assertTrue(sets.contains("asset_count"));
        assertTrue(sets.contains("total_depreciation_amount"));
        assertTrue(sets.contains("finish_time"));
        assertTrue(sets.contains("cost_millis"));
        // 状态谓词：已被看门狗/人工置终态的批次不得翻回 POSTED
        assertTrue(update.get().getSqlSegment().contains("batch_status"));
        assertTrue(update.get().getParamNameValuePairs().containsValue("RUNNING"));
    }

    private AssetDepreciationBatchGuard guard(long active, AtomicReference<AssetDepreciation> inserted,
            RuntimeException insertFailure)
    {
        return guard(active, inserted, insertFailure, new AtomicReference<>());
    }

    private AssetDepreciationBatchGuard guard(long active, AtomicReference<AssetDepreciation> inserted,
            RuntimeException insertFailure, AtomicReference<LambdaUpdateWrapper<AssetDepreciation>> update)
    {
        ACTIVE_QUERY.set(null);
        AssetDepreciationBatchGuard guard = new AssetDepreciationBatchGuard();
        AssetTestSupport.inject(guard, AssetDepreciationBatchGuard.class, "depreciationMapper",
                AssetTestSupport.proxy(AssetDepreciationMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectCount":
                            @SuppressWarnings("unchecked")
                            LambdaQueryWrapper<AssetDepreciation> wrapper =
                                    (LambdaQueryWrapper<AssetDepreciation>) a[0];
                            ACTIVE_QUERY.set(wrapper);
                            return active;
                        case "insert":
                            AssetDepreciation batch = (AssetDepreciation) a[0];
                            if (insertFailure != null)
                            {
                                throw insertFailure;
                            }
                            batch.setId(1L);
                            inserted.set(batch);
                            return 1;
                        case "update":
                            @SuppressWarnings("unchecked")
                            LambdaUpdateWrapper<AssetDepreciation> updateWrapper =
                                    (LambdaUpdateWrapper<AssetDepreciation>) a[1];
                            update.set(updateWrapper);
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(guard, AssetDepreciationBatchGuard.class, "businessCodeService",
                AssetTestSupport.proxy(IBusinessCodeService.class, (m, a) -> "DEP-202612-0001"));
        return guard;
    }
}
