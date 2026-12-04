package com.bory.mold.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.mold.domain.Mold;
import com.bory.mold.domain.MoldLifeRecord;
import com.bory.mold.domain.MoldTypeConfig;
import com.bory.mold.domain.MoldUsage;
import com.bory.mold.domain.dto.FinishUsageDTO;
import com.bory.mold.domain.vo.MoldProductionOrderView;
import com.bory.mold.domain.vo.MoldUsageVO;
import com.bory.mold.mapper.MoldLifeRecordMapper;
import com.bory.mold.mapper.MoldMapper;
import com.bory.mold.mapper.MoldUsageMapper;
import com.bory.mold.service.IMoldProductionQueryPort;
import com.bory.mold.service.impl.MoldUsageServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 下模结算单测（design §5.2 / §6.5）：双口径结算、台账幂等、锁定阈值、
 * 修正原因、基线差为负按 0、重复下模不重复扣减。
 * <p>
 * Mapper/外部服务用动态代理替身，服务实例反射注入，不依赖数据库与 Spring 容器。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
class MoldUsageFinishServiceTest
{
    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, Mold.class);
        TableInfoHelper.initTableInfo(assistant, MoldUsage.class);
    }

    @Test
    @DisplayName("产量计量下模：自动值=报工差、台账 USAGE:<id>、模具回到 AVAILABLE")
    void finishOutputQtySettlesLifeAndReleasesMold()
    {
        Fixture fx = new Fixture();

        MoldUsage result = service(fx).finishUsage(finishDto(null, null, null), "tester");

        // 自动值 = (120 + 5) - 100 = 25；800 → 725
        assertEquals(0, new BigDecimal("25").compareTo(result.getAutoOutputQty()));
        assertEquals(0, new BigDecimal("25").compareTo(result.getOutputQty()));
        assertEquals(0, new BigDecimal("25").compareTo(result.getLifeConsumption()));
        assertEquals(0, new BigDecimal("120").compareTo(result.getQualifiedQty()));
        assertEquals(0, new BigDecimal("5").compareTo(result.getScrapQty()));
        assertEquals("COMPLETED", result.getStatus());
        assertNotNull(result.getEndTime());
        assertNull(result.getEndCounter());
        assertTrue(fx.usageUpdates == 1);

        MoldLifeRecord record = fx.lifeRecords.get(0);
        assertEquals("USAGE:9001", record.getIdemKey());
        assertEquals("USAGE", record.getChangeType());
        assertEquals("USAGE", record.getSourceType());
        assertEquals("MU-202612-00001", record.getSourceRef());
        assertEquals(0, new BigDecimal("-25").compareTo(record.getChangeQty()));
        assertEquals(0, new BigDecimal("700").compareTo(record.getBeforeLife()));
        assertEquals(0, new BigDecimal("725").compareTo(record.getAfterLife()));
        assertEquals("OUTPUT_QTY", record.getLifeMethod());
        assertTrue(record.getReason().contains("下模结算"));

        // 700 + 25 = 725 → 72.5% → WARNING；未达设计寿命，回到 AVAILABLE
        assertTrue(fx.moldWrapper.getSqlSet().contains("current_life"));
        assertTrue(fx.moldWrapper.getSqlSet().contains("remaining_life"));
        assertTrue(fx.moldWrapper.getSqlSet().contains("life_rate"));
        assertTrue(fx.moldWrapper.getSqlSet().contains("life_warning_level"));
        assertNumber(fx.moldWrapper, "725");
        assertNumber(fx.moldWrapper, "275");
        assertNumber(fx.moldWrapper, "72.5000");
        assertEquals(List.of("AVAILABLE|USAGE|9001"), fx.stateCalls);
        assertTrue(fx.stateReason.contains("下模结算"));
    }

    @Test
    @DisplayName("重复下模幂等：入口见 COMPLETED 直接返回，不再扣减")
    void repeatFinishIsIdempotent()
    {
        Fixture fx = new Fixture();
        fx.entryUsage.setStatus("COMPLETED");

        MoldUsage result = service(fx).finishUsage(finishDto(null, null, null), "tester");

        assertEquals(9001L, result.getId().longValue());
        assertTrue(fx.lifeRecords.isEmpty());
        assertTrue(fx.stateCalls.isEmpty());
        assertEquals(0, fx.moldUpdates);
        assertEquals(0, fx.usageUpdates);
        assertEquals(0, fx.lockReads);
    }

    @Test
    @DisplayName("并发重复下模：后到者在 usage 锁内看到 COMPLETED，走幂等返回")
    void concurrentFinishSeesCompletedInLock()
    {
        Fixture fx = new Fixture();
        MoldUsage completed = usingUsage();
        completed.setStatus("COMPLETED");
        fx.lockedUsage = completed;

        MoldUsage result = service(fx).finishUsage(finishDto(null, null, null), "tester");

        assertEquals("COMPLETED", result.getStatus());
        assertTrue(fx.lifeRecords.isEmpty());
        assertTrue(fx.stateCalls.isEmpty());
        assertEquals(0, fx.moldUpdates);
        assertEquals(0, fx.usageUpdates);
        assertEquals(1, fx.lockReads);
    }

    @Test
    @DisplayName("模次计量下模：按结束-开始读数结算")
    void counterSettlesByReadingDiff()
    {
        Fixture fx = new Fixture();
        fx.entryUsage.setLifeMethod("COUNTER");
        fx.entryUsage.setStartCounter(new BigDecimal("1000"));

        MoldUsage result = service(fx).finishUsage(finishDto(new BigDecimal("1500"), null, null), "tester");

        assertEquals(0, new BigDecimal("500").compareTo(result.getActualCycles()));
        assertEquals(0, new BigDecimal("500").compareTo(result.getLifeConsumption()));
        assertEquals(0, new BigDecimal("1500").compareTo(result.getEndCounter()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getAutoOutputQty()));
        assertEquals(0, new BigDecimal("-500").compareTo(fx.lifeRecords.get(0).getChangeQty()));
        // 700 + 500 = 1200 ≥ 1000 → LOCKED
        assertEquals(List.of("LOCKED|USAGE|9001"), fx.stateCalls);
    }

    @Test
    @DisplayName("模次计量结束读数小于开始读数：业务异常")
    void counterRejectsEndBelowStart()
    {
        Fixture fx = new Fixture();
        fx.entryUsage.setLifeMethod("COUNTER");
        fx.entryUsage.setStartCounter(new BigDecimal("1000"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).finishUsage(finishDto(new BigDecimal("900"), null, null), "tester"));

        assertTrue(ex.getMessage().contains("不能小于开始读数"));
        assertTrue(fx.lifeRecords.isEmpty());
        assertTrue(fx.stateCalls.isEmpty());
    }

    @Test
    @DisplayName("模次计量未填结束读数：业务异常")
    void counterRequiresEndCounter()
    {
        Fixture fx = new Fixture();
        fx.entryUsage.setLifeMethod("COUNTER");
        fx.entryUsage.setStartCounter(new BigDecimal("1000"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).finishUsage(finishDto(null, null, null), "tester"));

        assertTrue(ex.getMessage().contains("必须填写结束计数器读数"));
        assertTrue(fx.lifeRecords.isEmpty());
    }

    @Test
    @DisplayName("产量基线差为负：按 0 处理，不扣寿命")
    void negativeBaselineDiffTreatedAsZero()
    {
        Fixture fx = new Fixture();
        fx.mold.setCurrentLife(new BigDecimal("100"));
        fx.entryUsage.setStartBaselineQty(new BigDecimal("200"));

        MoldUsage result = service(fx).finishUsage(finishDto(null, null, null), "tester");

        assertEquals(0, BigDecimal.ZERO.compareTo(result.getAutoOutputQty()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getOutputQty()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getLifeConsumption()));
        assertEquals(0, BigDecimal.ZERO.compareTo(fx.lifeRecords.get(0).getChangeQty()));
        // 寿命比 10% → NONE
        assertNumber(fx.moldWrapper, "10.0000");
        assertEquals(List.of("AVAILABLE|USAGE|9001"), fx.stateCalls);
    }

    @Test
    @DisplayName("确认值≠自动值且无原因：拒绝")
    void adjustedOutputRequiresReason()
    {
        Fixture fx = new Fixture();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).finishUsage(finishDto(null, new BigDecimal("30"), null), "tester"));

        assertTrue(ex.getMessage().contains("必须填写修正原因"));
        assertTrue(fx.lifeRecords.isEmpty());
        assertTrue(fx.stateCalls.isEmpty());
    }

    @Test
    @DisplayName("确认值≠自动值但给了原因：按确认值结算并留痕")
    void adjustedOutputWithReasonPasses()
    {
        Fixture fx = new Fixture();
        fx.mold.setCurrentLife(new BigDecimal("820"));

        MoldUsage result = service(fx).finishUsage(
                finishDto(null, new BigDecimal("30"), "含试模样件"), "tester");

        assertEquals(0, new BigDecimal("25").compareTo(result.getAutoOutputQty()));
        assertEquals(0, new BigDecimal("30").compareTo(result.getOutputQty()));
        assertEquals(0, new BigDecimal("30").compareTo(result.getLifeConsumption()));
        assertEquals("含试模样件", result.getAdjustReason());
        assertTrue(fx.lifeRecords.get(0).getReason().contains("含试模样件"));
        // 820 + 30 = 850 → 85.0% → ALARM
        assertNumber(fx.moldWrapper, "85.0000");
        assertEquals(List.of("AVAILABLE|USAGE|9001"), fx.stateCalls);
    }

    @Test
    @DisplayName("寿命达 design_life + life_release_qty：自动 LOCKED")
    void lockWhenLifeReachesDesignPlusRelease()
    {
        Fixture fx = new Fixture();
        fx.mold.setCurrentLife(new BigDecimal("900"));
        fx.entryUsage.setLifeMethod("COUNTER");
        fx.entryUsage.setStartCounter(new BigDecimal("1000"));

        service(fx).finishUsage(finishDto(new BigDecimal("1150"), null, null), "tester");

        // 900 + 150 = 1050 ≥ 1000 → LOCKED，寿命比 105% → CRITICAL
        assertEquals(List.of("LOCKED|USAGE|9001"), fx.stateCalls);
        assertNumber(fx.moldWrapper, "105.0000");
    }

    @Test
    @DisplayName("放行额度参与锁定判定：1050 < 1000+100 保持 AVAILABLE")
    void lifeReleaseExtendsLockThreshold()
    {
        Fixture fx = new Fixture();
        fx.mold.setCurrentLife(new BigDecimal("900"));
        fx.mold.setLifeReleaseQty(new BigDecimal("100"));
        fx.entryUsage.setLifeMethod("COUNTER");
        fx.entryUsage.setStartCounter(new BigDecimal("1000"));

        service(fx).finishUsage(finishDto(new BigDecimal("1150"), null, null), "tester");

        assertEquals(List.of("AVAILABLE|USAGE|9001"), fx.stateCalls);
    }

    @Test
    @DisplayName("已冲销的使用记录：拒绝下模")
    void cancelledUsageRejected()
    {
        Fixture fx = new Fixture();
        fx.entryUsage.setStatus("CANCELLED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).finishUsage(finishDto(null, null, null), "tester"));

        assertTrue(ex.getMessage().contains("已冲销"));
        assertTrue(fx.lifeRecords.isEmpty());
    }

    @Test
    @DisplayName("使用记录详情：产量计量未完成时返回自动值预览与名称快照")
    void selectUsageByIdPreviewsAutoOutputQty()
    {
        Fixture fx = new Fixture();
        fx.moldBatch.add(fx.mold);
        Material material = new Material();
        material.setId(2001L);
        material.setMaterialCode("M-001");
        material.setMaterialName("铝合金外壳");
        fx.materialBatch.add(material);
        fx.orderBatch.add(new MoldProductionOrderView(7001L, "MO-202612-0008", null, null));

        MoldUsageVO vo = service(fx).selectUsageById(9001L);

        assertEquals("MU-001", vo.getMoldCode());
        assertEquals("一号模具", vo.getMoldName());
        assertEquals("M-001", vo.getMaterialCode());
        assertEquals("MO-202612-0008", vo.getProductionOrderNo());
        assertEquals(0, new BigDecimal("25").compareTo(vo.getAutoOutputQty()));
        assertEquals("USING", vo.getStatus());
    }

    @Test
    @DisplayName("无物料/无工单的试用记录详情：快照为空但不抛异常")
    void selectUsageByIdToleratesMissingMaterialAndOrder()
    {
        Fixture fx = new Fixture();
        fx.moldBatch.add(fx.mold);
        fx.entryUsage.setUsageType("TRIAL");
        fx.entryUsage.setMaterialId(null);
        fx.entryUsage.setProductionOrderId(null);

        MoldUsageVO vo = service(fx).selectUsageById(9001L);

        assertEquals("MU-001", vo.getMoldCode());
        assertNull(vo.getMaterialCode());
        assertNull(vo.getProductionOrderNo());
        assertEquals("USING", vo.getStatus());
    }

    // ---------- 夹具 ----------

    private static class Fixture
    {
        private final Mold mold = inUseMold();
        private final MoldUsage entryUsage = usingUsage();
        private MoldUsage lockedUsage = entryUsage;
        private BigDecimal qualified = new BigDecimal("120");
        private BigDecimal scrap = new BigDecimal("5");
        private final List<MoldLifeRecord> lifeRecords = new ArrayList<>();
        private final List<String> stateCalls = new ArrayList<>();
        private String stateReason;
        private LambdaUpdateWrapper<Mold> moldWrapper;
        private MoldUsage updatedUsage;
        private int entryReads;
        private int lockReads;
        private int moldUpdates;
        private int usageUpdates;
        private final List<Mold> moldBatch = new ArrayList<>();
        private final List<Material> materialBatch = new ArrayList<>();
        private final List<MoldProductionOrderView> orderBatch = new ArrayList<>();
        private final List<MoldTypeConfig> typeConfigs = List.of(typeConfig());
    }

    private static Mold inUseMold()
    {
        Mold mold = new Mold();
        mold.setId(5001L);
        mold.setMoldCode("MU-001");
        mold.setMoldName("一号模具");
        mold.setTypeCode("INJECTION");
        mold.setStatus("IN_USE");
        mold.setEnabled(1);
        mold.setLifeMethod("OUTPUT_QTY");
        mold.setDesignLife(new BigDecimal("1000"));
        mold.setCurrentLife(new BigDecimal("700"));
        mold.setLifeReleaseQty(BigDecimal.ZERO);
        mold.setLifeWarningLevel("NONE");
        return mold;
    }

    private static MoldUsage usingUsage()
    {
        MoldUsage usage = new MoldUsage();
        usage.setId(9001L);
        usage.setUsageNo("MU-202612-00001");
        usage.setMoldId(5001L);
        usage.setUsageType("PRODUCTION");
        usage.setStatus("USING");
        usage.setLifeMethod("OUTPUT_QTY");
        usage.setStartBaselineQty(new BigDecimal("100"));
        usage.setStartCounter(new BigDecimal("1000"));
        usage.setProductionOrderId(7001L);
        usage.setMaterialId(2001L);
        return usage;
    }

    private static MoldTypeConfig typeConfig()
    {
        MoldTypeConfig config = new MoldTypeConfig();
        config.setTypeCode("INJECTION");
        config.setWarningRate(new BigDecimal("70"));
        config.setAlarmRate(new BigDecimal("85"));
        config.setCriticalRate(new BigDecimal("95"));
        return config;
    }

    private static FinishUsageDTO finishDto(BigDecimal endCounter, BigDecimal outputQty, String adjustReason)
    {
        FinishUsageDTO dto = new FinishUsageDTO();
        dto.setUsageId(9001L);
        dto.setEndCounter(endCounter);
        dto.setOutputQty(outputQty);
        dto.setAdjustReason(adjustReason);
        return dto;
    }

    @SuppressWarnings("unchecked")
    private static MoldUsageServiceImpl service(Fixture fx)
    {
        MoldUsageServiceImpl service = new MoldUsageServiceImpl();
        inject(service, "moldMapper", proxy(MoldMapper.class, (name, args) -> {
            switch (name)
            {
                case "selectByIdForUpdate":
                    return fx.mold;
                case "selectBatchIds":
                    return fx.moldBatch;
                case "update":
                    fx.moldWrapper = (LambdaUpdateWrapper<Mold>) args[1];
                    fx.moldUpdates++;
                    return 1;
                default:
                    throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
            }
        }));
        inject(service, "moldUsageMapper", proxy(MoldUsageMapper.class, (name, args) -> {
            switch (name)
            {
                case "selectById":
                    fx.entryReads++;
                    return fx.entryUsage;
                case "selectByIdForUpdate":
                    fx.lockReads++;
                    return fx.lockedUsage;
                case "updateById":
                    fx.updatedUsage = (MoldUsage) args[0];
                    fx.usageUpdates++;
                    return 1;
                default:
                    throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
            }
        }));
        inject(service, "materialMapper", proxy(MaterialMapper.class, (name, args) -> {
            if ("selectBatchIds".equals(name))
            {
                return fx.materialBatch;
            }
            throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
        }));
        inject(service, "productionQueryPort", proxy(IMoldProductionQueryPort.class, (name, args) ->
        {
            switch (name)
            {
                case "selectOrder":
                    return null;
                case "selectOrderNos":
                {
                    Map<Long, String> orderNos = new LinkedHashMap<>();
                    for (MoldProductionOrderView view : fx.orderBatch)
                    {
                        orderNos.put(view.id(), view.moNo());
                    }
                    return orderNos;
                }
                case "sumQualifiedQty":
                    return fx.qualified;
                case "sumScrapQty":
                    return fx.scrap;
                default:
                    throw new UnsupportedOperationException("未预期的端口调用: " + name);
            }
        }));
        inject(service, "moldStateService", proxy(IMoldStateService.class, (name, args) -> {
            if ("changeStatus".equals(name))
            {
                fx.stateCalls.add(args[1] + "|" + args[2] + "|" + args[3]);
                fx.stateReason = (String) args[4];
                return null;
            }
            throw new UnsupportedOperationException("未预期的服务调用: " + name);
        }));
        inject(service, "moldLifeRecordMapper", proxy(MoldLifeRecordMapper.class, (name, args) -> {
            if ("insert".equals(name))
            {
                fx.lifeRecords.add((MoldLifeRecord) args[0]);
                return 1;
            }
            throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
        }));
        inject(service, "moldTypeConfigService", proxy(IMoldTypeConfigService.class, (name, args) ->
        {
            if ("selectTypeList".equals(name))
            {
                return fx.typeConfigs;
            }
            throw new UnsupportedOperationException("未预期的服务调用: " + name);
        }));
        inject(service, "maintenanceHooks", List.of());
        return service;
    }

    private static void assertNumber(LambdaUpdateWrapper<Mold> wrapper, String expected)
    {
        boolean matched = wrapper.getParamNameValuePairs().values().stream()
                .filter(BigDecimal.class::isInstance)
                .map(BigDecimal.class::cast)
                .anyMatch(value -> value.compareTo(new BigDecimal(expected)) == 0);
        assertTrue(matched, "未找到期望的寿命数值：" + expected);
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = MoldUsageServiceImpl.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("注入替身失败: " + fieldName, e);
        }
    }

    @FunctionalInterface
    private interface FakeHandler
    {
        Object invoke(String methodName, Object[] args) throws Exception;
    }

    private static <T> T proxy(Class<T> type, FakeHandler handler)
    {
        InvocationHandler invocationHandler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class)
            {
                switch (method.getName())
                {
                    case "toString":
                        return type.getSimpleName() + "替身";
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "equals":
                        return proxy == args[0];
                    default:
                        throw new UnsupportedOperationException(method.getName());
                }
            }
            return handler.invoke(method.getName(), args == null ? new Object[0] : args);
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, invocationHandler));
    }
}
