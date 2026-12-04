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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.system.service.IBusinessCodeService;
import com.bory.mold.domain.Mold;
import com.bory.mold.domain.MoldProduct;
import com.bory.mold.domain.MoldUsage;
import com.bory.mold.domain.dto.MoldUsageQuery;
import com.bory.mold.domain.dto.StartUsageDTO;
import com.bory.mold.domain.vo.MoldProductionOrderView;
import com.bory.mold.domain.vo.MoldUsageVO;
import com.bory.mold.mapper.MoldMapper;
import com.bory.mold.mapper.MoldProductMapper;
import com.bory.mold.mapper.MoldUsageMapper;
import com.bory.mold.service.IMoldProductionQueryPort;
import com.bory.mold.service.impl.MoldUsageServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/**
 * 上模服务单测（design §5.1 / §6.2）：固定校验顺序、适用产品有效期、
 * 工单状态与物料匹配、TRIAL 不绑工单、计数器与产量基线、唯一键兜底。
 * <p>
 * Mapper/外部服务用动态代理替身，服务实例反射注入，不依赖数据库与 Spring 容器。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
class MoldUsageServiceTest
{
    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, Mold.class);
        TableInfoHelper.initTableInfo(assistant, MoldProduct.class);
        TableInfoHelper.initTableInfo(assistant, MoldUsage.class);
    }

    @Test
    @DisplayName("生产上模成功：基线=合格+报废、USING 落库、状态机 IN_USE/USAGE")
    void startProductionSuccess()
    {
        Fixture fx = new Fixture();
        fx.products.add(product(2001L, 3001L, LocalDate.now().minusDays(1), LocalDate.now().plusDays(1)));
        fx.order = order(7001L, "RELEASED", 2001L);
        fx.qualified = new BigDecimal("120.5");
        fx.scrap = new BigDecimal("3.5");

        Long usageId = service(fx).startUsage(dto(null, 2001L, 3001L, 7001L), "tester");

        assertEquals(9001L, usageId.longValue());
        MoldUsage usage = fx.inserted;
        assertNotNull(usage);
        assertEquals("PRODUCTION", usage.getUsageType());
        assertEquals("USING", usage.getStatus());
        assertEquals("OUTPUT_QTY", usage.getLifeMethod());
        assertEquals(0, new BigDecimal("124.0").compareTo(usage.getStartBaselineQty()));
        assertNull(usage.getStartCounter());
        assertEquals("MU-202612-00001", usage.getUsageNo());
        assertEquals("tester", usage.getCreateBy());
        assertEquals(2001L, usage.getMaterialId().longValue());
        assertEquals(7001L, usage.getProductionOrderId().longValue());
        assertNotNull(usage.getStartTime());
        assertTrue(usage.getRemark() == null || !usage.getRemark().contains("未配置适用产品"));
        assertEquals(List.of("IN_USE|USAGE|9001"), fx.stateCalls);
        assertTrue(fx.stateReason.contains("上模登记"));
    }

    @Test
    @DisplayName("模具非 AVAILABLE：拒绝并提示当前状态")
    void rejectWhenMoldNotAvailable()
    {
        Fixture fx = new Fixture();
        fx.mold.setStatus("IN_USE");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto("TRIAL", null, null, null), "tester"));

        assertTrue(ex.getMessage().contains("使用中"));
        assertTrue(ex.getMessage().contains("只有可用状态"));
        assertNull(fx.inserted);
        assertTrue(fx.stateCalls.isEmpty());
    }

    @Test
    @DisplayName("模具停用：拒绝上模")
    void rejectWhenMoldDisabled()
    {
        Fixture fx = new Fixture();
        fx.mold.setEnabled(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto("TRIAL", null, null, null), "tester"));

        assertTrue(ex.getMessage().contains("停用"));
        assertNull(fx.inserted);
    }

    @Test
    @DisplayName("已有 USING 占用：先判后插，拒绝上模")
    void rejectWhenActiveUsageExists()
    {
        Fixture fx = new Fixture();
        fx.activeUsage = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto("TRIAL", null, null, null), "tester"));

        assertTrue(ex.getMessage().contains("请先下模"));
        assertNull(fx.inserted);
    }

    @Test
    @DisplayName("适用产品已过有效期：拒绝上模并给出有效期区间")
    void rejectProductOutsideValidity()
    {
        Fixture fx = new Fixture();
        fx.products.add(product(2001L, 3001L, LocalDate.now().minusDays(30), LocalDate.now().minusDays(1)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto("TRIAL", 2001L, 3001L, null), "tester"));

        assertTrue(ex.getMessage().contains("不在有效期内"));
        assertTrue(ex.getMessage().contains("失效"));
        assertNull(fx.inserted);
    }

    @Test
    @DisplayName("物料+BOM 不在适用产品清单：拒绝上模")
    void rejectProductNotInList()
    {
        Fixture fx = new Fixture();
        fx.products.add(product(2002L, 3002L, null, null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto("TRIAL", 2001L, 3001L, null), "tester"));

        assertTrue(ex.getMessage().contains("不在该模具的适用产品清单中"));
        assertNull(fx.inserted);
    }

    @Test
    @DisplayName("无适用产品配置：放行并在 remark 标记「未配置适用产品」")
    void allowWhenNoProductConfig()
    {
        Fixture fx = new Fixture();
        StartUsageDTO trial = dto("TRIAL", null, null, null);

        Long usageId = service(fx).startUsage(trial, "tester");

        assertEquals(9001L, usageId.longValue());
        assertEquals("TRIAL", fx.inserted.getUsageType());
        assertEquals(0, BigDecimal.ZERO.compareTo(fx.inserted.getStartBaselineQty()));
        assertTrue(fx.inserted.getRemark().contains("未配置适用产品"));
        assertEquals(List.of("IN_USE|USAGE|9001"), fx.stateCalls);
    }

    @Test
    @DisplayName("生产上模：工单状态不满足（DRAFT）被拒")
    void rejectOrderStatus()
    {
        Fixture fx = new Fixture();
        fx.products.add(product(2001L, 3001L, null, null));
        fx.order = order(7001L, "DRAFT", 2001L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto(null, 2001L, 3001L, 7001L), "tester"));

        assertTrue(ex.getMessage().contains("只有已下达"));
        assertNull(fx.inserted);
    }

    @Test
    @DisplayName("生产上模：工单产出物料与上模物料不一致被拒")
    void rejectOrderProductMismatch()
    {
        Fixture fx = new Fixture();
        fx.products.add(product(2001L, 3001L, null, null));
        fx.order = order(7001L, "IN_PROGRESS", 9999L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto(null, 2001L, 3001L, 7001L), "tester"));

        assertTrue(ex.getMessage().contains("不一致"));
        assertNull(fx.inserted);
    }

    @Test
    @DisplayName("生产上模未选工单：被拒")
    void rejectProductionWithoutOrder()
    {
        Fixture fx = new Fixture();
        fx.products.add(product(2001L, 3001L, null, null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto(null, 2001L, 3001L, null), "tester"));

        assertTrue(ex.getMessage().contains("必须选择生产工单"));
        assertNull(fx.inserted);
    }

    @Test
    @DisplayName("模次计量未填开始计数器：被拒")
    void counterRequiresStartCounter()
    {
        Fixture fx = new Fixture();
        fx.mold.setLifeMethod("COUNTER");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto("TRIAL", null, null, null), "tester"));

        assertTrue(ex.getMessage().contains("开始计数器读数"));
        assertNull(fx.inserted);
    }

    @Test
    @DisplayName("模次计量填写开始计数器：落库且基线为 0")
    void counterStoresReading()
    {
        Fixture fx = new Fixture();
        fx.mold.setLifeMethod("COUNTER");
        StartUsageDTO trial = dto("TRIAL", null, null, null);
        trial.setStartCounter(new BigDecimal("5000"));

        service(fx).startUsage(trial, "tester");

        assertEquals(0, new BigDecimal("5000").compareTo(fx.inserted.getStartCounter()));
        assertEquals("COUNTER", fx.inserted.getLifeMethod());
        assertEquals(0, BigDecimal.ZERO.compareTo(fx.inserted.getStartBaselineQty()));
    }

    @Test
    @DisplayName("uk_mold_active 并发兜底：DuplicateKeyException 转「该模具已被上模占用」")
    void duplicateKeyMapsToOccupied()
    {
        Fixture fx = new Fixture();
        fx.insertError = new DuplicateKeyException("uk_mold_active");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto("TRIAL", null, null, null), "tester"));

        assertEquals("该模具已被上模占用", ex.getMessage());
        assertTrue(fx.stateCalls.isEmpty());
    }

    @Test
    @DisplayName("未知使用类型被拒")
    void rejectUnknownUsageType()
    {
        Fixture fx = new Fixture();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).startUsage(dto("FOO", null, null, null), "tester"));

        assertTrue(ex.getMessage().contains("未知的使用类型"));
        assertNull(fx.inserted);
    }

    @Test
    @DisplayName("使用记录分页：行内补充模具编号/名称与工单号")
    void listEnrichesMoldNames()
    {
        Fixture fx = new Fixture();
        Mold mold = availableMold();
        mold.setMoldName("一号模具");
        fx.moldBatch.add(mold);
        fx.orderBatch.add(new MoldProductionOrderView(7001L, "MO-202612-0008", "IN_PROGRESS", 2001L));
        Material material = new Material();
        material.setId(2001L);
        material.setMaterialCode("M-001");
        material.setMaterialName("铝合金外壳");
        fx.materialBatch.add(material);
        MoldUsage usage = new MoldUsage();
        usage.setId(9001L);
        usage.setMoldId(5001L);
        usage.setUsageType("PRODUCTION");
        usage.setStatus("USING");
        usage.setMaterialId(2001L);
        usage.setProductionOrderId(7001L);
        fx.usageRecords.add(usage);
        MoldUsageQuery query = new MoldUsageQuery();
        query.setStatus("USING");

        IPage<MoldUsageVO> result = service(fx).selectUsagePage(new Page<>(1, 10), query);

        assertEquals(1, result.getRecords().size());
        MoldUsageVO vo = result.getRecords().get(0);
        assertEquals("MU-001", vo.getMoldCode());
        assertEquals("一号模具", vo.getMoldName());
        assertEquals("M-001", vo.getMaterialCode());
        assertEquals("铝合金外壳", vo.getMaterialName());
        assertEquals("MO-202612-0008", vo.getProductionOrderNo());
        assertEquals("USING", vo.getStatus());
    }

    // ---------- 夹具 ----------

    private static class Fixture
    {
        private final Mold mold = availableMold();
        private final List<MoldProduct> products = new ArrayList<>();
        private MoldProductionOrderView order;
        private long activeUsage;
        private BigDecimal qualified = BigDecimal.ZERO;
        private BigDecimal scrap = BigDecimal.ZERO;
        private RuntimeException insertError;
        private MoldUsage inserted;
        private final List<String> stateCalls = new ArrayList<>();
        private String stateReason;
        private final List<MoldUsage> usageRecords = new ArrayList<>();
        private final List<Mold> moldBatch = new ArrayList<>();
        private final List<Material> materialBatch = new ArrayList<>();
        private final List<MoldProductionOrderView> orderBatch = new ArrayList<>();
    }

    private static Mold availableMold()
    {
        Mold mold = new Mold();
        mold.setId(5001L);
        mold.setMoldCode("MU-001");
        mold.setStatus("AVAILABLE");
        mold.setEnabled(1);
        mold.setLifeMethod("OUTPUT_QTY");
        return mold;
    }

    private static MoldProduct product(Long materialId, Long bomId, LocalDate effective, LocalDate expiry)
    {
        MoldProduct product = new MoldProduct();
        product.setMoldId(5001L);
        product.setMaterialId(materialId);
        product.setBomId(bomId);
        product.setEnabled(1);
        product.setEffectiveDate(effective);
        product.setExpiryDate(expiry);
        return product;
    }

    private static MoldProductionOrderView order(Long id, String status, Long productId)
    {
        return new MoldProductionOrderView(id, null, status, productId);
    }

    private static StartUsageDTO dto(String usageType, Long materialId, Long bomId, Long moId)
    {
        StartUsageDTO dto = new StartUsageDTO();
        dto.setMoldId(5001L);
        dto.setUsageType(usageType);
        dto.setMaterialId(materialId);
        dto.setBomId(bomId);
        dto.setProductionOrderId(moId);
        return dto;
    }

    private static MoldUsageServiceImpl service(Fixture fx)
    {
        MoldUsageServiceImpl service = new MoldUsageServiceImpl();
        inject(service, "moldMapper", proxy(MoldMapper.class, (name, args) -> {
            switch (name)
            {
                case "selectByIdForUpdate":
                    return fx.mold;
                case "countActiveUsage":
                    return fx.activeUsage;
                case "selectBatchIds":
                    return fx.moldBatch;
                default:
                    throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
            }
        }));
        inject(service, "moldUsageMapper", proxy(MoldUsageMapper.class, (name, args) -> {
            if ("selectPage".equals(name))
            {
                @SuppressWarnings("unchecked")
                Page<MoldUsage> page = (Page<MoldUsage>) args[0];
                page.setRecords(fx.usageRecords);
                page.setTotal(fx.usageRecords.size());
                return page;
            }
            if (!"insert".equals(name))
            {
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
            }
            if (fx.insertError != null)
            {
                throw fx.insertError;
            }
            MoldUsage usage = (MoldUsage) args[0];
            usage.setId(9001L);
            fx.inserted = usage;
            return 1;
        }));
        inject(service, "moldProductMapper", proxy(MoldProductMapper.class, (name, args) -> {
            if ("selectList".equals(name))
            {
                return fx.products;
            }
            throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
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
                    return fx.order;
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
        inject(service, "businessCodeService", proxy(IBusinessCodeService.class, (name, args) -> {
            if ("generate".equals(name))
            {
                return "MU-202612-00001";
            }
            throw new UnsupportedOperationException("未预期的服务调用: " + name);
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
        return service;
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
