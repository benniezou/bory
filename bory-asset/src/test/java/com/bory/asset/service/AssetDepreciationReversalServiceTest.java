package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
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
import com.bory.asset.service.impl.support.AssetDepreciationReversalService;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.exception.ServiceException;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 冲销验收测试：实现在 Task 8 已落地（分批计提的失败补偿依赖它），本类锁定 spec §4.7 语义。
 * 若断言失败，说明实现与断言语义不一致——改实现，不要改断言迁就实现。
 */
class AssetDepreciationReversalServiceTest
{
    private static final Long BATCH_ID = 700L;
    private static final Long REVERSAL_ID = 900L;

    private final List<AssetDepreciationDetail> insertedDetails = new ArrayList<>();
    private final AtomicReference<AssetDepreciation> insertedBatch = new AtomicReference<>();
    private final List<LambdaUpdateWrapper<AssetDepreciation>> batchUpdates = new ArrayList<>();
    private final AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate = new AtomicReference<>();
    /** 写入顺序取证：spec §4.7 要求「冲销批 + 负额明细全部写完，最后才置原批终态」 */
    private final List<String> events = new ArrayList<>();

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetInfo.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetDepreciation.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetDepreciationDetail.class);
    }

    @Test
    @DisplayName("已过账批次冲销：写负额明细、回滚资产累计折旧、原批最后置 REVERSED")
    void reversePostedBatch()
    {
        AssetDepreciationReversalService service = service(batch("POSTED"),
                List.of(charge(11L, 1L, "1583.33", "11583.33", "88416.67")), asset(1L, "11583.33"));

        Long reversalId = service.reverse(BATCH_ID, "REVERSED", "录入错误");

        assertEquals(REVERSAL_ID, reversalId);
        assertEquals("REVERSAL", insertedBatch.get().getBatchType());
        assertEquals("POSTED", insertedBatch.get().getBatchStatus());
        assertEquals(BATCH_ID, insertedBatch.get().getReversalOfId().longValue());
        assertEquals("2026-11", insertedBatch.get().getPeriodMonth());
        assertEquals("DEP-202612-0002", insertedBatch.get().getBatchNo());
        assertEquals("录入错误", insertedBatch.get().getErrorMessage());

        // 汇总在明细算完后经 UPDATE 回填（insert 时还是 0），逐列 + WHERE 指向冲销批
        LambdaUpdateWrapper<AssetDepreciation> summaryUpdate = findBatchUpdate("total_depreciation_amount");
        assertTrue(summaryUpdate.getSqlSet().contains("asset_total"));
        assertTrue(summaryUpdate.getSqlSet().contains("processed_count"));
        assertTrue(summaryUpdate.getSqlSet().contains("asset_count"));
        assertTrue(hasDecimal(summaryUpdate, "-1583.33"));
        assertEquals(3, Collections.frequency(summaryUpdate.getParamNameValuePairs().values(), 1));
        // getSqlSegment 触发 WHERE 参数入表（MP 惰性生成），先调再断言
        assertTrue(summaryUpdate.getSqlSegment().contains("id ="));
        assertTrue(summaryUpdate.getParamNameValuePairs().containsValue(REVERSAL_ID));

        assertEquals(1, insertedDetails.size());
        AssetDepreciationDetail line = insertedDetails.get(0);
        assertEquals(REVERSAL_ID, line.getDepreciationId().longValue());
        assertEquals("REVERSAL", line.getEntryType());
        assertEquals(11L, line.getReversalOfDetailId().longValue());
        assertEquals(0, new BigDecimal("-1583.33").compareTo(line.getMonthDepreciationAmount()));
        assertEquals(0, new BigDecimal("10000.00").compareTo(line.getAccumulatedAfter()));

        assertTrue(hasDecimal(assetUpdate.get(), "10000.00"));
        assertTrue(hasDecimal(assetUpdate.get(), "90000.00"));

        LambdaUpdateWrapper<AssetDepreciation> originUpdate = findBatchUpdate("reversed_by_id");
        assertTrue(originUpdate.getSqlSet().contains("batch_status"));
        assertTrue(originUpdate.getParamNameValuePairs().containsValue("REVERSED"));
        assertTrue(originUpdate.getParamNameValuePairs().containsValue(REVERSAL_ID));
        assertTrue(originUpdate.getParamNameValuePairs().containsValue("录入错误"));

        // 顺序不能颠倒：建批 → 逐行明细 → 汇总回填 → 最后置原批终态（闸门最后释放）
        assertEquals(List.of("batch.insert", "detail.insert", "summary.update", "origin.finalize"), events);
    }

    @Test
    @DisplayName("执行中批次拒绝人工冲销，且零副作用")
    void rejectManualReverseOnRunning()
    {
        AssetDepreciationReversalService service = service(batch("RUNNING"), List.of(), asset(1L, "0"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reverse(BATCH_ID, "REVERSED", "录入错误"));

        assertEquals("执行中的批次不能人工冲销：DEP-202612-0001", ex.getMessage());
        assertNull(insertedBatch.get());
        assertTrue(insertedDetails.isEmpty());
        assertTrue(batchUpdates.isEmpty());
        assertNull(assetUpdate.get());
    }

    @Test
    @DisplayName("失败批次已冲销时幂等返回，不再写新批")
    void idempotentForAlreadyReversedFailure()
    {
        AssetDepreciation origin = batch("FAILED");
        origin.setReversedById(REVERSAL_ID);
        AssetDepreciationReversalService service = service(origin, List.of(), asset(1L, "0"));

        assertEquals(REVERSAL_ID, service.reverse(BATCH_ID, "FAILED", "看门狗补偿"));

        assertNull(insertedBatch.get());
        assertTrue(insertedDetails.isEmpty());
        assertTrue(batchUpdates.isEmpty());
    }

    @Test
    @DisplayName("资产已逻辑删除时不回写累计折旧，但负额明细照写")
    void skipDeletedAssetUpdate()
    {
        AssetInfo deleted = asset(1L, "11583.33");
        deleted.setDelFlag("2");
        AssetDepreciationReversalService service = service(batch("POSTED"),
                List.of(charge(11L, 1L, "1583.33", "11583.33", "88416.67")), deleted);

        service.reverse(BATCH_ID, "REVERSED", "录入错误");

        assertNull(assetUpdate.get());
        assertEquals(1, insertedDetails.size());
        assertEquals(0, new BigDecimal("11583.33").compareTo(insertedDetails.get(0).getAccumulatedAfter()));
    }

    @Test
    @DisplayName("资产已报废时不回写累计折旧，但负额明细照写")
    void skipScrappedAssetUpdate()
    {
        AssetInfo scrapped = asset(1L, "11583.33");
        scrapped.setAssetStatus("SCRAPPED");
        AssetDepreciationReversalService service = service(batch("POSTED"),
                List.of(charge(11L, 1L, "1583.33", "11583.33", "88416.67")), scrapped);

        service.reverse(BATCH_ID, "REVERSED", "录入错误");

        assertNull(assetUpdate.get());
        assertEquals(1, insertedDetails.size());
        assertEquals(0, new BigDecimal("11583.33").compareTo(insertedDetails.get(0).getAccumulatedAfter()));
    }

    @Test
    @DisplayName("累计折旧减负后为负时夹到 0，净值回到原值")
    void clampsNegativeAccumulatedToZero()
    {
        AssetDepreciationReversalService service = service(batch("POSTED"),
                List.of(charge(11L, 1L, "1583.33", "1000.00", "99000.00")), asset(1L, "1000.00"));

        service.reverse(BATCH_ID, "REVERSED", "录入错误");

        assertTrue(hasDecimal(assetUpdate.get(), "0"));
        assertTrue(hasDecimal(assetUpdate.get(), "100000.00"));
        assertEquals(0, BigDecimal.ZERO.compareTo(insertedDetails.get(0).getAccumulatedAfter()));
    }

    @Test
    @DisplayName("执行中批次可由补偿路径冲销为 FAILED")
    void reverseRunningBatchAsCompensation()
    {
        AssetDepreciationReversalService service = service(batch("RUNNING"),
                List.of(charge(11L, 1L, "1583.33", "11583.33", "88416.67")), asset(1L, "11583.33"));

        Long reversalId = service.reverse(BATCH_ID, "FAILED", "执行失败自动回滚");

        assertEquals(REVERSAL_ID, reversalId);
        assertEquals(1, insertedDetails.size());
        LambdaUpdateWrapper<AssetDepreciation> originUpdate = findBatchUpdate("reversed_by_id");
        assertTrue(originUpdate.getParamNameValuePairs().containsValue("FAILED"));
    }

    @Test
    @DisplayName("已过账批次也可由补偿路径冲销为 FAILED")
    void reversePostedBatchAsCompensation()
    {
        AssetDepreciationReversalService service = service(batch("POSTED"),
                List.of(charge(11L, 1L, "1583.33", "11583.33", "88416.67")), asset(1L, "11583.33"));

        assertEquals(REVERSAL_ID, service.reverse(BATCH_ID, "FAILED", "执行失败自动回滚"));

        assertTrue(findBatchUpdate("reversed_by_id").getParamNameValuePairs().containsValue("FAILED"));
    }

    @Test
    @DisplayName("FAILED 未回指的批次可由看门狗补做冲销")
    void resumeFailedBatchWithoutReversal()
    {
        AssetDepreciationReversalService service = service(batch("FAILED"),
                List.of(charge(11L, 1L, "1583.33", "11583.33", "88416.67")), asset(1L, "11583.33"));

        assertEquals(REVERSAL_ID, service.reverse(BATCH_ID, "FAILED", "看门狗补偿"));

        assertEquals("REVERSAL", insertedBatch.get().getBatchType());
        assertEquals(1, insertedDetails.size());
    }

    @Test
    @DisplayName("FAILED 未回指的批次只接受看门狗补偿，拒绝人工冲销")
    void rejectManualReverseOnFailedWithoutReversal()
    {
        AssetDepreciationReversalService service = service(batch("FAILED"), List.of(), asset(1L, "0"));

        assertEquals("失败批次只能由看门狗补偿：DEP-202612-0001",
                assertThrows(ServiceException.class,
                        () -> service.reverse(BATCH_ID, "REVERSED", "录入错误")).getMessage());
        assertNull(insertedBatch.get());
        assertTrue(batchUpdates.isEmpty());
    }

    @Test
    @DisplayName("NORMAL 批次已 REVERSED 时拒绝再次冲销")
    void rejectReversedStatus()
    {
        AssetDepreciationReversalService service = service(batch("REVERSED"), List.of(), asset(1L, "0"));

        assertEquals("批次状态不允许冲销：DEP-202612-0001 / REVERSED",
                assertThrows(ServiceException.class,
                        () -> service.reverse(BATCH_ID, "REVERSED", "重复冲销")).getMessage());
        assertNull(insertedBatch.get());
        assertTrue(batchUpdates.isEmpty());
    }

    @Test
    @DisplayName("非法冲销目标状态被拒绝")
    void rejectUnknownTargetStatus()
    {
        AssetDepreciationReversalService service = service(batch("POSTED"), List.of(), asset(1L, "0"));

        assertEquals("非法冲销目标状态：DONE",
                assertThrows(ServiceException.class,
                        () -> service.reverse(BATCH_ID, "DONE", "乱传")).getMessage());
        assertNull(insertedBatch.get());
        assertTrue(batchUpdates.isEmpty());
    }

    @Test
    @DisplayName("批次不存在时拒绝")
    void rejectMissingBatch()
    {
        AssetDepreciationReversalService service = service(null, List.of(), asset(1L, "0"));

        assertEquals("折旧批次不存在：700",
                assertThrows(ServiceException.class,
                        () -> service.reverse(BATCH_ID, "REVERSED", "录入错误")).getMessage());
    }

    @Test
    @DisplayName("冲销批次不能再被冲销")
    void rejectReversalOfReversal()
    {
        AssetDepreciation origin = batch("POSTED");
        origin.setBatchType("REVERSAL");
        AssetDepreciationReversalService service = service(origin, List.of(), asset(1L, "0"));

        assertEquals("冲销批次不能再被冲销：DEP-202612-0001",
                assertThrows(ServiceException.class,
                        () -> service.reverse(BATCH_ID, "REVERSED", "重复冲销")).getMessage());
        assertNull(insertedBatch.get());
        assertTrue(batchUpdates.isEmpty());
    }

    private AssetDepreciationReversalService service(AssetDepreciation origin,
            List<AssetDepreciationDetail> charges, AssetInfo asset)
    {
        insertedDetails.clear();
        insertedBatch.set(null);
        batchUpdates.clear();
        assetUpdate.set(null);
        events.clear();
        AssetDepreciationReversalService service = new AssetDepreciationReversalService();
        AssetTestSupport.inject(service, AssetDepreciationReversalService.class, "depreciationMapper",
                AssetTestSupport.proxy(AssetDepreciationMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectByIdForUpdate":
                            return origin;
                        case "insert":
                            AssetDepreciation row = (AssetDepreciation) a[0];
                            row.setId(REVERSAL_ID);
                            insertedBatch.set(row);
                            events.add("batch.insert");
                            return 1;
                        case "update":
                            @SuppressWarnings("unchecked")
                            LambdaUpdateWrapper<AssetDepreciation> wrapper = (LambdaUpdateWrapper<AssetDepreciation>) a[1];
                            batchUpdates.add(wrapper);
                            events.add(wrapper.getSqlSet().contains("reversed_by_id") ? "origin.finalize" : "summary.update");
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(service, AssetDepreciationReversalService.class, "detailMapper",
                AssetTestSupport.proxy(AssetDepreciationDetailMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectList":
                            return charges;
                        case "insert":
                            insertedDetails.add((AssetDepreciationDetail) a[0]);
                            events.add("detail.insert");
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(service, AssetDepreciationReversalService.class, "assetInfoMapper",
                AssetTestSupport.proxy(AssetInfoMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectByIdForUpdate":
                            return asset;
                        case "update":
                            @SuppressWarnings("unchecked")
                            LambdaUpdateWrapper<AssetInfo> wrapper = (LambdaUpdateWrapper<AssetInfo>) a[1];
                            assetUpdate.set(wrapper);
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(service, AssetDepreciationReversalService.class, "businessCodeService",
                AssetTestSupport.proxy(IBusinessCodeService.class, (m, a) -> {
                    if (!"generate".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    return "DEP-202612-0002";
                }));
        return service;
    }

    private LambdaUpdateWrapper<AssetDepreciation> findBatchUpdate(String column)
    {
        return batchUpdates.stream().filter(w -> w.getSqlSet().contains(column)).findFirst()
                .orElseThrow(() -> new AssertionError("没有命中 " + column + " 的 update"));
    }

    private static boolean hasDecimal(LambdaUpdateWrapper<?> wrapper, String expected)
    {
        BigDecimal target = new BigDecimal(expected);
        return wrapper.getParamNameValuePairs().values().stream()
                .anyMatch(v -> v instanceof BigDecimal b && b.compareTo(target) == 0);
    }

    private static AssetDepreciation batch(String status)
    {
        AssetDepreciation batch = new AssetDepreciation();
        batch.setId(BATCH_ID);
        batch.setCompanyId(1L);
        batch.setPeriodMonth("2026-11");
        batch.setBatchNo("DEP-202612-0001");
        batch.setBatchType("NORMAL");
        batch.setBatchStatus(status);
        batch.setTriggerSource("MANUAL");
        batch.setAssetTotal(1);
        batch.setProcessedCount(1);
        batch.setAssetCount(1);
        batch.setTotalDepreciationAmount(new BigDecimal("1583.33"));
        return batch;
    }

    private static AssetDepreciationDetail charge(Long id, Long assetId, String amount,
            String accumulatedAfter, String netValueAfter)
    {
        AssetDepreciationDetail detail = new AssetDepreciationDetail();
        detail.setId(id);
        detail.setCompanyId(1L);
        detail.setDepreciationId(BATCH_ID);
        detail.setPeriodMonth("2026-11");
        detail.setAssetId(assetId);
        detail.setAssetCode("AST-0001");
        detail.setAssetName("资产1");
        detail.setOriginalValue(new BigDecimal("100000.00"));
        detail.setEntryType("CHARGE");
        detail.setMonthDepreciationAmount(new BigDecimal(amount));
        detail.setAccumulatedAfter(new BigDecimal(accumulatedAfter));
        detail.setNetValueAfter(new BigDecimal(netValueAfter));
        return detail;
    }

    private static AssetInfo asset(Long id, String accumulated)
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(id);
        asset.setCompanyId(1L);
        asset.setAssetCode("AST-0001");
        asset.setAssetName("资产1");
        asset.setAssetStatus("IN_USE");
        asset.setDelFlag("0");
        asset.setOriginalValue(new BigDecimal("100000.00"));
        asset.setAccumulatedDepreciation(new BigDecimal(accumulated));
        asset.setNetValue(new BigDecimal("100000.00").subtract(new BigDecimal(accumulated)));
        return asset;
    }
}
