package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetDepreciation;
import com.bory.asset.domain.AssetDepreciationDetail;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.asset.mapper.AssetDepreciationMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.service.impl.support.AssetDepreciationChunkProcessor;
import com.bory.asset.support.AssetTestSupport;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetDepreciationChunkProcessorTest
{
    private static final LocalDate PERIOD_END = LocalDate.of(2026, 11, 30);

    private final List<AssetDepreciationDetail> details = new ArrayList<>();
    private final AtomicReference<LambdaUpdateWrapper<AssetDepreciation>> progressUpdate = new AtomicReference<>();

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetInfo.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetDepreciation.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetDepreciationDetail.class);
    }

    @Test
    @DisplayName("一页内逐条锁行算额，写 CHARGE 明细并回填进度")
    void processPage()
    {
        AssetInfo normal = asset(1L);
        AssetInfo scrapped = asset(2L);
        scrapped.setAssetStatus("SCRAPPED");
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate = new AtomicReference<>();
        AssetDepreciationChunkProcessor processor = processor(List.of(normal, scrapped), assetUpdate);

        AssetDepreciationChunkProcessor.ChunkResult result = processor.processChunk(
                700L, "2026-11", PERIOD_END, List.of(normal, scrapped), 0, 0, BigDecimal.ZERO);

        assertEquals(2, result.processedAfter());
        assertEquals(1, result.chargedAfter());
        assertEquals(0, new BigDecimal("1583.33").compareTo(result.totalAfter()));
        assertEquals(2L, result.lastAssetId().longValue());

        assertEquals(1, details.size());
        AssetDepreciationDetail detail = details.get(0);
        assertEquals("CHARGE", detail.getEntryType());
        assertEquals(1L, detail.getAssetId().longValue());
        assertEquals(0, new BigDecimal("1583.33").compareTo(detail.getMonthDepreciationAmount()));
        assertEquals("2026-11", detail.getPeriodMonth());

        String assetSets = assetUpdate.get().getSqlSet();
        assertTrue(assetSets.contains("accumulated_depreciation"));
        assertTrue(assetSets.contains("net_value"));

        String progressSets = progressUpdate.get().getSqlSet();
        assertTrue(progressSets.contains("processed_count"));
        assertTrue(progressSets.contains("last_asset_id"));
        // 状态谓词：看门狗已冲销（FAILED）时本页 UPDATE 必须落空并整页回滚
        assertTrue(progressUpdate.get().getSqlSegment().contains("batch_status"));
        assertTrue(progressUpdate.get().getParamNameValuePairs().containsValue("RUNNING"));
    }

    @Test
    @DisplayName("整页都被跳过时游标仍前进（取本页最后一个资产ID）")
    void cursorAdvancesEvenIfAllSkipped()
    {
        AssetInfo scrapped1 = asset(5L);
        scrapped1.setAssetStatus("SCRAPPED");
        AssetInfo scrapped2 = asset(6L);
        scrapped2.setAssetStatus("SCRAPPED");
        AssetDepreciationChunkProcessor processor = processor(List.of(scrapped1, scrapped2),
                new AtomicReference<>());

        AssetDepreciationChunkProcessor.ChunkResult result = processor.processChunk(
                700L, "2026-11", PERIOD_END, List.of(scrapped1, scrapped2), 0, 0, BigDecimal.ZERO);

        assertEquals(2, result.processedAfter());
        assertEquals(0, result.chargedAfter());
        assertEquals(6L, result.lastAssetId().longValue());
        assertTrue(details.isEmpty());
    }

    /** selectByIdForUpdate 模拟锁内重读：按 id 从 page 快照取；update 记录 set 片段 */
    private AssetDepreciationChunkProcessor processor(List<AssetInfo> page,
            AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate)
    {
        details.clear();
        progressUpdate.set(null);
        AssetDepreciationChunkProcessor processor = new AssetDepreciationChunkProcessor();
        AssetTestSupport.inject(processor, AssetDepreciationChunkProcessor.class, "assetInfoMapper",
                AssetTestSupport.proxy(AssetInfoMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectByIdForUpdate":
                            Long id = (Long) a[0];
                            return page.stream().filter(x -> id.equals(x.getId())).findFirst().orElse(null);
                        case "update":
                            @SuppressWarnings("unchecked")
                            LambdaUpdateWrapper<AssetInfo> wrapper = (LambdaUpdateWrapper<AssetInfo>) a[1];
                            assetUpdate.set(wrapper);
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(processor, AssetDepreciationChunkProcessor.class, "detailMapper",
                AssetTestSupport.proxy(AssetDepreciationDetailMapper.class, (m, a) -> {
                    if (!"insert".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    details.add((AssetDepreciationDetail) a[0]);
                    return 1;
                }));
        AssetTestSupport.inject(processor, AssetDepreciationChunkProcessor.class, "depreciationMapper",
                AssetTestSupport.proxy(AssetDepreciationMapper.class, (m, a) -> {
                    if (!"update".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    @SuppressWarnings("unchecked")
                    LambdaUpdateWrapper<AssetDepreciation> wrapper = (LambdaUpdateWrapper<AssetDepreciation>) a[1];
                    progressUpdate.set(wrapper);
                    return 1;
                }));
        return processor;
    }

    private static AssetInfo asset(long id)
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(id);
        asset.setCompanyId(1L);
        asset.setAssetCode("AST-000" + id);
        asset.setAssetName("资产" + id);
        asset.setAssetStatus("IN_USE");
        asset.setDepreciationMethod("STRAIGHT_LINE");
        asset.setOriginalValue(new BigDecimal("100000.00"));
        asset.setResidualValue(new BigDecimal("5000.00"));
        asset.setAccumulatedDepreciation(BigDecimal.ZERO);
        asset.setNetValue(new BigDecimal("100000.00"));
        asset.setUsefulLifeMonths(60);
        asset.setEnableDate(LocalDate.of(2026, 1, 1));
        return asset;
    }
}
