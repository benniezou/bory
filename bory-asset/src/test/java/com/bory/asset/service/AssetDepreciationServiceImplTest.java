package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetDepreciation;
import com.bory.asset.domain.AssetDepreciationDetail;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.dto.AssetDepreciationPreviewDTO;
import com.bory.asset.domain.vo.AssetDepreciationPreviewVO;
import com.bory.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.asset.mapper.AssetDepreciationMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.service.impl.AssetDepreciationServiceImpl;
import com.bory.asset.service.impl.support.AssetDepreciationBatchGuard;
import com.bory.asset.service.impl.support.AssetDepreciationChunkProcessor;
import com.bory.asset.service.impl.support.AssetDepreciationReversalService;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.exception.ServiceException;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetDepreciationServiceImplTest
{
    private static final AtomicReference<LambdaQueryWrapper<AssetInfo>> PREVIEW_QUERY = new AtomicReference<>();

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetInfo.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetDepreciation.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetDepreciationDetail.class);
    }

    @Test
    @DisplayName("试算：逐行金额与正式计提一致，且不写任何表")
    void previewIsReadOnly()
    {
        AssetInfo asset = asset(1L, new BigDecimal("100000.00"), new BigDecimal("5000.00"), 60);
        AssetInfo scrapped = asset(2L, new BigDecimal("100000.00"), new BigDecimal("5000.00"), 60);
        scrapped.setAssetStatus("SCRAPPED");
        AssetDepreciationServiceImpl service = previewService(List.of(asset, scrapped));

        AssetDepreciationPreviewVO vo = service.preview(previewDto("2026-11"));

        assertEquals("2026-11", vo.getPeriodMonth());
        assertEquals(2, vo.getAssetTotal().intValue());
        assertEquals(1, vo.getEligibleCount().intValue());
        assertEquals(1, vo.getSkipCount().intValue());
        assertEquals(0, new BigDecimal("1583.33").compareTo(vo.getTotalAmount()));
        assertEquals(1, vo.getLines().size());
        AssetDepreciationPreviewVO.Line line = vo.getLines().get(0);
        assertEquals(1L, line.getAssetId().longValue());
        assertEquals(0, new BigDecimal("1583.33").compareTo(line.getMonthAmount()));
        assertEquals(0, new BigDecimal("1583.33").compareTo(line.getAccumulatedAfter()));
        assertEquals(0, new BigDecimal("98416.67").compareTo(line.getNetValueAfter()));
    }

    @Test
    @DisplayName("试算明细超过 500 行时截断，汇总仍按全量")
    void previewTruncatesAtLimit()
    {
        List<AssetInfo> assets = new ArrayList<>();
        for (long i = 1; i <= 501; i++)
        {
            assets.add(asset(i, new BigDecimal("100000.00"), new BigDecimal("5000.00"), 60));
        }
        AssetDepreciationPreviewVO vo = previewService(assets).preview(previewDto("2026-11"));

        assertEquals(501, vo.getAssetTotal().intValue());
        assertEquals(501, vo.getEligibleCount().intValue());
        assertEquals(0, vo.getSkipCount().intValue());
        assertEquals(500, vo.getLines().size());
        assertTrue(vo.getTruncated());
        assertEquals(0, new BigDecimal("1583.33").multiply(new BigDecimal("501"))
                .compareTo(vo.getTotalAmount()));
    }

    @Test
    @DisplayName("已提足资产计入跳过数；候选查询按公司/状态/方法/寿命过滤并按 id 升序")
    void previewSkipsFullyDepreciated()
    {
        AssetInfo normal = asset(1L, new BigDecimal("100000.00"), new BigDecimal("5000.00"), 60);
        AssetInfo fully = asset(2L, new BigDecimal("100000.00"), new BigDecimal("5000.00"), 60);
        fully.setAccumulatedDepreciation(new BigDecimal("95000.00"));
        AssetDepreciationPreviewVO vo = previewService(List.of(normal, fully)).preview(previewDto("2026-11"));

        assertEquals(2, vo.getAssetTotal().intValue());
        assertEquals(1, vo.getEligibleCount().intValue());
        assertEquals(1, vo.getSkipCount().intValue());
        assertEquals(1, vo.getLines().size());
        assertEquals(1L, vo.getLines().get(0).getAssetId().longValue());
        assertFalse(vo.getTruncated());
        String sql = PREVIEW_QUERY.get().getSqlSegment();
        assertTrue(sql.contains("company_id"));
        assertTrue(sql.contains("asset_status"));
        assertTrue(sql.contains("depreciation_method"));
        assertTrue(sql.contains("useful_life_months"));
        assertTrue(sql.toUpperCase().contains("ORDER BY"));
        assertTrue(sql.contains("id ASC"));
    }

    @Test
    @DisplayName("编排：先查候选（2 个）→ 建 RUNNING 批（assetTotal=2）→ 一页处理 → 收尾")
    void orchestration()
    {
        List<AssetInfo> candidates = List.of(asset(1L), asset(2L));
        AtomicReference<AssetDepreciation> created = new AtomicReference<>();
        AtomicReference<int[]> chunkArgs = new AtomicReference<>();
        AtomicReference<Object[]> finalArgs = new AtomicReference<>();
        AssetDepreciationServiceImpl service = orchestrationService(candidates, created, chunkArgs, finalArgs,
                null);

        String batchNo = service.runDepreciation("2026-11");

        assertEquals("DEP-202612-0001", batchNo);
        assertEquals(2, created.get().getAssetTotal().intValue());
        assertEquals("MANUAL", created.get().getTriggerSource());
        assertEquals(2, chunkArgs.get()[0]);
        assertEquals(1, ((Integer) finalArgs.get()[0]).intValue());
        // 收尾拿到的合计来自分页累计值，不是另算
        assertEquals(0, new BigDecimal("1583.33").compareTo((BigDecimal) finalArgs.get()[1]));
    }

    @Test
    @DisplayName("编排：一页抛错时先冲销再抛出")
    void failureTriggersReversal()
    {
        List<AssetInfo> candidates = List.of(asset(1L));
        List<String> reversed = new ArrayList<>();
        AssetDepreciationServiceImpl service = orchestrationService(candidates, new AtomicReference<>(),
                new AtomicReference<>(), new AtomicReference<>(), reversed);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.runDepreciation("2026-11"));
        assertEquals("写明细失败", ex.getMessage());
        assertEquals(List.of("700:FAILED:执行失败自动回滚"), reversed);
    }

    @Test
    @DisplayName("人工冲销入口：原因必填/≤200 字，正常路径以 REVERSED 委托且 trim")
    void reverseValidatesReason()
    {
        List<String> reversed = new ArrayList<>();
        AssetDepreciationServiceImpl service = orchestrationService(List.of(), new AtomicReference<>(),
                new AtomicReference<>(), new AtomicReference<>(), reversed);

        assertEquals("冲销原因不能为空",
                assertThrows(ServiceException.class, () -> service.reverse(700L, null)).getMessage());
        assertEquals("冲销原因不能为空",
                assertThrows(ServiceException.class, () -> service.reverse(700L, "   ")).getMessage());
        assertEquals("冲销原因不能超过 200 字",
                assertThrows(ServiceException.class, () -> service.reverse(700L, "x".repeat(201))).getMessage());

        assertEquals(1L, service.reverse(700L, " 录入错误 ").longValue());
        assertEquals(List.of("700:REVERSED:录入错误"), reversed);
    }

    @Test
    @DisplayName("期间格式非法与晚于当前月时在查库前就拒绝")
    void invalidPeriodRejectedBeforeQuery()
    {
        AssetDepreciationServiceImpl service = orchestrationService(List.of(), new AtomicReference<>(),
                new AtomicReference<>(), new AtomicReference<>(), null);
        assertEquals("计提期间格式必须为 YYYY-MM：2026/12",
                assertThrows(ServiceException.class, () -> service.runDepreciation("2026/12")).getMessage());
        assertEquals("计提期间不能晚于当前月",
                assertThrows(ServiceException.class, () -> service.runDepreciation("2099-01")).getMessage());
    }

    private static AssetInfo asset(long id, BigDecimal original, BigDecimal residual, int months)
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(id);
        asset.setCompanyId(1L);
        asset.setAssetCode("AST-000" + id);
        asset.setAssetName("资产" + id);
        asset.setAssetStatus("IN_USE");
        asset.setOriginalValue(original);
        asset.setResidualValue(residual);
        asset.setResidualRate(new BigDecimal("5.00"));
        asset.setAccumulatedDepreciation(BigDecimal.ZERO);
        asset.setNetValue(original);
        asset.setUsefulLifeMonths(months);
        asset.setDepreciationMethod("STRAIGHT_LINE");
        return asset;
    }

    private static AssetInfo asset(long id)
    {
        return asset(id, new BigDecimal("100000.00"), new BigDecimal("5000.00"), 60);
    }

    private AssetDepreciationServiceImpl previewService(List<AssetInfo> assets)
    {
        PREVIEW_QUERY.set(null);
        AssetDepreciationServiceImpl service = new AssetDepreciationServiceImpl();
        AssetTestSupport.inject(service, AssetDepreciationServiceImpl.class, "assetInfoMapper",
                AssetTestSupport.proxy(AssetInfoMapper.class, (m, a) -> {
                    if (!"selectList".equals(m))
                    {
                        // 试算不允许触发 update/selectByIdForUpdate
                        throw new UnsupportedOperationException("试算不得写库：" + m);
                    }
                    @SuppressWarnings("unchecked")
                    LambdaQueryWrapper<AssetInfo> wrapper = (LambdaQueryWrapper<AssetInfo>) a[0];
                    PREVIEW_QUERY.set(wrapper);
                    return assets;
                }));
        AssetTestSupport.inject(service, AssetDepreciationServiceImpl.class, "depreciationMapper",
                AssetTestSupport.unused(AssetDepreciationMapper.class));
        AssetTestSupport.inject(service, AssetDepreciationServiceImpl.class, "detailMapper",
                AssetTestSupport.unused(AssetDepreciationDetailMapper.class));
        return service;
    }

    private static AssetDepreciationPreviewDTO previewDto(String period)
    {
        AssetDepreciationPreviewDTO dto = new AssetDepreciationPreviewDTO();
        dto.setPeriodMonth(period);
        return dto;
    }

    /** 编排替身：三个支撑 bean 用匿名子类覆写（JDK 动态代理只能代理接口） */
    private AssetDepreciationServiceImpl orchestrationService(List<AssetInfo> candidates,
            AtomicReference<AssetDepreciation> created, AtomicReference<int[]> chunkArgs,
            AtomicReference<Object[]> finalArgs, List<String> reversed)
    {
        AssetDepreciationServiceImpl service = new AssetDepreciationServiceImpl();
        AssetTestSupport.inject(service, AssetDepreciationServiceImpl.class, "assetInfoMapper",
                AssetTestSupport.proxy(AssetInfoMapper.class, (m, a) -> {
                    if (!"selectList".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    return candidates;
                }));
        AssetTestSupport.inject(service, AssetDepreciationServiceImpl.class, "batchGuard",
                new AssetDepreciationBatchGuard()
                {
                    @Override
                    public AssetDepreciation createRunning(String periodMonth, int assetTotal, String triggerSource,
                            Long jobId)
                    {
                        AssetDepreciation batch = new AssetDepreciation();
                        batch.setId(700L);
                        batch.setBatchNo("DEP-202612-0001");
                        batch.setBatchStatus("RUNNING");
                        batch.setBatchType("NORMAL");
                        batch.setTriggerSource(triggerSource);
                        batch.setAssetTotal(assetTotal);
                        batch.setStartTime(new Date());
                        created.set(batch);
                        return batch;
                    }

                    @Override
                    public void finalizePosted(Long batchId, int chargedCount, BigDecimal total, Date startTime)
                    {
                        finalArgs.set(new Object[] {chargedCount, total});
                    }
                });
        AssetTestSupport.inject(service, AssetDepreciationServiceImpl.class, "chunkProcessor",
                new AssetDepreciationChunkProcessor()
                {
                    @Override
                    public ChunkResult processChunk(Long batchId, String periodMonth, LocalDate periodEnd,
                            List<AssetInfo> page, int processedBefore, int chargedBefore, BigDecimal totalBefore)
                    {
                        if (reversed != null)
                        {
                            throw new ServiceException("写明细失败");
                        }
                        chunkArgs.set(new int[] {page.size(), 0});
                        return new ChunkResult(processedBefore + page.size(), 1,
                                new BigDecimal("1583.33"), 1L);
                    }
                });
        AssetTestSupport.inject(service, AssetDepreciationServiceImpl.class, "reversalService",
                new AssetDepreciationReversalService()
                {
                    @Override
                    public Long reverse(Long batchId, String targetStatus, String reason)
                    {
                        if (reversed == null)
                        {
                            throw new UnsupportedOperationException("reverse");
                        }
                        reversed.add(batchId + ":" + targetStatus + ":" + reason);
                        return 1L;
                    }
                });
        return service;
    }
}
