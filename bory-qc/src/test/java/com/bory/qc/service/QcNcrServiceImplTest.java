package com.bory.qc.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.inv.domain.InventoryBalance;
import com.bory.inv.domain.dto.QcTransitionCommand;
import com.bory.inv.domain.dto.QcTransitionLine;
import com.bory.inv.mapper.InventoryBalanceMapper;
import com.bory.inv.service.IInventoryPostingService;
import com.bory.qc.domain.QcInspLot;
import com.bory.qc.domain.QcInspStockLink;
import com.bory.qc.domain.QcNcr;
import com.bory.qc.domain.dto.QcNcrDisposeDTO;
import com.bory.qc.mapper.QcInspLotMapper;
import com.bory.qc.mapper.QcInspStockLinkMapper;
import com.bory.qc.mapper.QcNcrMapper;
import com.bory.qc.service.impl.QcNcrServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * NCR 处置单测：处置方式到库存状态的映射、REWORK 不动库存、重复处置拒绝、评审流状态机。
 * <p>
 * Mapper 用动态代理替身，库存过账用代理记录命令；
 * HOLD 余额按源待检余额的六维定位，单测直接断言六维参数与转换行。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
class QcNcrServiceImplTest
{
    private static final Long NCR_ID = 700L;
    private static final Long LOT_ID = 500L;
    private static final Long LINK_ID = 1L;
    private static final Long PENDING_STOCK_ID = 9001L;
    private static final Long HOLD_STOCK_ID = 9002L;
    private static final String NCR_NO = "NCR202612010001";
    private static final String OPERATOR = "mrb";

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), QcNcr.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), QcInspStockLink.class);
    }

    @Test
    @DisplayName("处置映射：RTV/SCRAP → REJECTED，CONCESSION/DOWNGRADE → AVAILABLE")
    void dispositionMappingFollowsInventoryRules()
    {
        assertDisposition("RTV", "REJECTED");
        assertDisposition("SCRAP", "REJECTED");
        assertDisposition("CONCESSION", "AVAILABLE");
        assertDisposition("DOWNGRADE", "AVAILABLE");
    }

    @Test
    @DisplayName("REWORK：不移动库存，桥接行冻结量保留待复检，单据关闭")
    void reworkKeepsHoldStock()
    {
        Fixture fixture = new Fixture();
        fixture.ncr = ncr("OPEN");
        fixture.links.add(link("20"));
        fixture.pending = pendingBalance();
        fixture.hold = holdBalance("20");

        service(fixture).dispose(dispose("REWORK"), OPERATOR);

        assertTrue(fixture.commands.isEmpty());
        assertEquals("CLOSED", fixture.ncr.getNcrStatus());
        assertEquals("REWORK", fixture.ncr.getDispositionType());
        assertEquals(0, fixture.ncr.getQtyDisposed().compareTo(new BigDecimal("20")));
        assertEquals(0, fixture.links.get(0).getQtyHold().compareTo(new BigDecimal("20")));
    }

    @Test
    @DisplayName("已关闭的 NCR 拒绝重复处置，不产生库存转换")
    void closedNcrRejected()
    {
        Fixture fixture = new Fixture();
        fixture.ncr = ncr("CLOSED");
        fixture.links.add(link("20"));

        assertThrows(ServiceException.class, () -> service(fixture).dispose(dispose("RTV"), OPERATOR));
        assertTrue(fixture.commands.isEmpty());
    }

    @Test
    @DisplayName("评审流：OPEN→REVIEWING→DISPOSING，驳回回 OPEN，非法状态拒绝")
    void reviewFlowTransitions()
    {
        Fixture fixture = new Fixture();
        fixture.ncr = ncr("OPEN");

        QcNcrServiceImpl service = service(fixture);
        service.submitReview(NCR_ID, OPERATOR);
        assertEquals("REVIEWING", fixture.ncr.getNcrStatus());

        service.approveReview(NCR_ID, OPERATOR);
        assertEquals("DISPOSING", fixture.ncr.getNcrStatus());

        fixture.ncr.setNcrStatus("REVIEWING");
        service.rejectReview(NCR_ID, OPERATOR);
        assertEquals("OPEN", fixture.ncr.getNcrStatus());

        fixture.ncr.setNcrStatus("OPEN");
        assertThrows(ServiceException.class, () -> service.approveReview(NCR_ID, OPERATOR));
    }

    @Test
    @DisplayName("统计：各状态计数与未关闭冻结总量")
    void statsReturnsStatusCounts()
    {
        Fixture fixture = new Fixture();
        fixture.ncr = ncr("OPEN");

        Map<String, Object> stats = service(fixture).selectStats();

        assertEquals(1L, stats.get("openCount"));
        assertEquals(1L, stats.get("reviewingCount"));
        assertEquals(1L, stats.get("disposingCount"));
        assertEquals(1L, stats.get("closedCount"));
        assertEquals(0, ((BigDecimal) stats.get("openHoldQty")).compareTo(new BigDecimal("20")));
    }

    private void assertDisposition(String dispositionType, String expectedTarget)
    {
        Fixture fixture = new Fixture();
        fixture.ncr = ncr("OPEN");
        fixture.links.add(link("20"));
        fixture.pending = pendingBalance();
        fixture.hold = holdBalance("20");

        service(fixture).dispose(dispose(dispositionType), OPERATOR);

        assertEquals(1, fixture.commands.size());
        QcTransitionCommand command = fixture.commands.get(0);
        assertEquals(LOT_ID, command.getInspId());
        assertEquals("QC_IQC202612010001", command.getInspNo());
        assertEquals(NCR_NO, command.getEventKey());
        assertEquals(1, command.getLines().size());
        QcTransitionLine line = command.getLines().get(0);
        assertEquals(HOLD_STOCK_ID, line.getSourceBalanceId());
        assertEquals("HOLD", line.getFromStatus());
        assertEquals(expectedTarget, line.getToStatus());
        assertEquals(0, line.getQty().compareTo(new BigDecimal("20")));

        assertEquals("CLOSED", fixture.ncr.getNcrStatus());
        assertEquals(dispositionType, fixture.ncr.getDispositionType());
        assertEquals(0, fixture.ncr.getQtyHold().compareTo(BigDecimal.ZERO));
        assertEquals(0, fixture.ncr.getQtyDisposed().compareTo(new BigDecimal("20")));
        assertTrue(fixture.ncr.getClosedAt() != null);
        assertEquals(0, fixture.links.get(0).getQtyHold().compareTo(BigDecimal.ZERO));
    }

    private static QcNcr ncr(String status)
    {
        QcNcr ncr = new QcNcr();
        ncr.setId(NCR_ID);
        ncr.setNcrNo(NCR_NO);
        ncr.setInspId(LOT_ID);
        ncr.setMaterialId(301L);
        ncr.setMaterialCode("MAT-301");
        ncr.setMaterialName("测试物料");
        ncr.setQtyNg(new BigDecimal("20"));
        ncr.setQtyHold(new BigDecimal("20"));
        ncr.setQtyDisposed(BigDecimal.ZERO);
        ncr.setDispositionType("PENDING");
        ncr.setNcrStatus(status);
        return ncr;
    }

    private static QcInspStockLink link(String qtyHold)
    {
        QcInspStockLink link = new QcInspStockLink();
        link.setId(LINK_ID);
        link.setInspId(LOT_ID);
        link.setStockId(PENDING_STOCK_ID);
        link.setWarehouseId(11L);
        link.setLocationId(13L);
        link.setQtySource(new BigDecimal("100"));
        link.setQtyRejected(new BigDecimal(qtyHold));
        link.setQtyHold(new BigDecimal(qtyHold));
        link.setStatus("COMPLETED");
        return link;
    }

    private static InventoryBalance pendingBalance()
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(PENDING_STOCK_ID);
        balance.setMaterialId(301L);
        balance.setWarehouseSiteId(11L);
        balance.setZoneSiteId(12L);
        balance.setLocationSiteId(13L);
        balance.setLotNo("LOT-1");
        balance.setStockStatus("IQC_PENDING");
        return balance;
    }

    private static InventoryBalance holdBalance(String qty)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(HOLD_STOCK_ID);
        balance.setMaterialId(301L);
        balance.setWarehouseSiteId(11L);
        balance.setZoneSiteId(12L);
        balance.setLocationSiteId(13L);
        balance.setLotNo("LOT-1");
        balance.setStockStatus("HOLD");
        balance.setOnHandQty(new BigDecimal(qty));
        return balance;
    }

    private static QcNcrDisposeDTO dispose(String dispositionType)
    {
        QcNcrDisposeDTO dto = new QcNcrDisposeDTO();
        dto.setId(NCR_ID);
        dto.setDispositionType(dispositionType);
        dto.setDispositionOpinion("MRB 评审通过");
        return dto;
    }

    private static QcNcrServiceImpl service(Fixture fixture)
    {
        QcNcrServiceImpl service = new QcNcrServiceImpl();
        inject(service, "ncrMapper", proxy(QcNcrMapper.class, fixture::onNcrMapper));
        inject(service, "linkMapper", proxy(QcInspStockLinkMapper.class, fixture::onLinkMapper));
        inject(service, "lotMapper", proxy(QcInspLotMapper.class, fixture::onLotMapper));
        inject(service, "balanceMapper", proxy(InventoryBalanceMapper.class, fixture::onBalanceMapper));
        inject(service, "inventoryPostingService", proxy(IInventoryPostingService.class,
                (methodName, args) -> {
                    if ("postQcStatusTransition".equals(methodName))
                    {
                        QcTransitionCommand command = (QcTransitionCommand) args[0];
                        fixture.commands.add(command);
                        return command.getLines().size();
                    }
                    throw new UnsupportedOperationException("未预期的过账调用: " + methodName);
                }));
        return service;
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = QcNcrServiceImpl.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("注入替身失败: " + fieldName, e);
        }
    }

    private static final class Fixture
    {
        private QcNcr ncr;
        private QcInspLot lot = lot();
        private InventoryBalance pending;
        private InventoryBalance hold;
        private final List<QcInspStockLink> links = new ArrayList<>();
        private final List<QcNcr> ncrUpdates = new ArrayList<>();
        private final List<QcInspStockLink> linkUpdates = new ArrayList<>();
        private final List<QcTransitionCommand> commands = new ArrayList<>();

        private Object onNcrMapper(String methodName, Object[] args)
        {
            switch (methodName)
            {
                case "selectByIdForUpdate":
                    return ncr;
                case "updateById":
                    ncrUpdates.add((QcNcr) args[0]);
                    return 1;
                case "selectCount":
                    return 1L;
                case "selectMaps":
                    return List.of(Map.of("holdQty", new BigDecimal("20")));
                default:
                    throw new UnsupportedOperationException("未预期的 NCR Mapper 调用: " + methodName);
            }
        }

        private Object onLinkMapper(String methodName, Object[] args)
        {
            switch (methodName)
            {
                case "selectList":
                    return links;
                case "updateById":
                    linkUpdates.add((QcInspStockLink) args[0]);
                    return 1;
                default:
                    throw new UnsupportedOperationException("未预期的桥接 Mapper 调用: " + methodName);
            }
        }

        private Object onLotMapper(String methodName, Object[] args)
        {
            if ("selectById".equals(methodName))
            {
                return lot;
            }
            throw new UnsupportedOperationException("未预期的检验批 Mapper 调用: " + methodName);
        }

        private Object onBalanceMapper(String methodName, Object[] args)
        {
            switch (methodName)
            {
                case "selectById":
                    return pending;
                case "selectForUpdate":
                    return hold;
                default:
                    throw new UnsupportedOperationException("未预期的余额 Mapper 调用: " + methodName);
            }
        }
    }

    private static QcInspLot lot()
    {
        QcInspLot lot = new QcInspLot();
        lot.setId(LOT_ID);
        lot.setInspNo("QC_IQC202612010001");
        return lot;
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
            return handler.invoke(method.getName(), args);
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, invocationHandler));
    }
}
