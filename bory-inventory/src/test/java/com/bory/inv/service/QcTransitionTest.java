package com.bory.inv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.inv.domain.InventoryBalance;
import com.bory.inv.domain.InventoryTransaction;
import com.bory.inv.domain.dto.QcTransitionCommand;
import com.bory.inv.domain.dto.QcTransitionLine;
import com.bory.inv.mapper.InventoryBalanceMapper;
import com.bory.inv.mapper.InventoryLotMapper;
import com.bory.inv.mapper.InventoryReservationMapper;
import com.bory.inv.mapper.InventoryTransactionMapper;
import com.bory.inv.service.impl.InventoryPostingServiceImpl;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * QC 库存状态转换单测：待检转可用、部分转换、状态漂移、超量、重复提交与命令校验。
 * <p>
 * 余额/流水 Mapper 用动态代理替身，直接操作内存中的余额六维表与流水清单，
 * 不依赖 Spring 容器与数据库；动态代理不经过 MyBatis，故显式初始化流水实体的 Lambda 缓存。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
class QcTransitionTest
{
    private static final String INSP_NO = "QC20261201001";

    private static final String EVENT_RELEASE = "RELEASE";

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), InventoryTransaction.class);
    }

    @Test
    @DisplayName("首轮放行：待检库存全额转可用，源行清零并成对写 OUT/IN 流水")
    void releasesPendingToAvailable()
    {
        InventoryBalance source = balance(101L, "IQC_PENDING", "10");
        Fixture fixture = new Fixture(source);

        int written = fixture.service.postQcStatusTransition(command("IQC_PENDING", "AVAILABLE", "10"));

        assertEquals(1, written);
        assertEquals(0, source.getOnHandQty().compareTo(BigDecimal.ZERO));
        InventoryBalance target = fixture.byDim.get(dimKey(301L, 11L, 12L, 13L, "LOT-1", "AVAILABLE"));
        assertNotNull(target);
        assertEquals(0, target.getOnHandQty().compareTo(new BigDecimal("10")));
        assertEquals(0, target.getAvailableQty().compareTo(new BigDecimal("10")));
        assertEquals(2, fixture.updates.size());

        assertEquals(2, fixture.transactions.size());
        InventoryTransaction out = fixture.transactions.get(0);
        assertEquals("QC_INSP:" + INSP_NO + ":RELEASE:1:AVAILABLE:OUT", out.getIdempotentKey());
        assertEquals("QC", out.getBizType());
        assertEquals("QC_INSP_LOT", out.getDocType());
        assertEquals(Long.valueOf(5001L), out.getDocId());
        assertEquals(INSP_NO, out.getDocNo());
        assertEquals("OUT", out.getDirection());
        assertEquals(0, out.getChangeQty().compareTo(new BigDecimal("10")));

        InventoryTransaction in = fixture.transactions.get(1);
        assertEquals("QC_INSP:" + INSP_NO + ":RELEASE:1:AVAILABLE:IN", in.getIdempotentKey());
        assertEquals("IN", in.getDirection());
        assertEquals(0, in.getBeforeQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, in.getAfterQty().compareTo(new BigDecimal("10")));
    }

    @Test
    @DisplayName("部分放行：只转合格数量，剩余数量仍留在待检行")
    void partialReleaseKeepsRemainderPending()
    {
        InventoryBalance source = balance(101L, "IQC_PENDING", "10");
        Fixture fixture = new Fixture(source);

        int written = fixture.service.postQcStatusTransition(command("IQC_PENDING", "AVAILABLE", "4"));

        assertEquals(1, written);
        assertEquals(0, source.getOnHandQty().compareTo(new BigDecimal("6")));
        InventoryBalance target = fixture.byDim.get(dimKey(301L, 11L, 12L, 13L, "LOT-1", "AVAILABLE"));
        assertNotNull(target);
        assertEquals(0, target.getOnHandQty().compareTo(new BigDecimal("4")));
    }

    @Test
    @DisplayName("目标行已存在：按移动加权并入成本并累加数量")
    void existingTargetAccumulatesQtyAndCost()
    {
        InventoryBalance source = balance(101L, "IQC_PENDING", "10");
        InventoryBalance available = balance(102L, "AVAILABLE", "3");
        available.setUnitCost(new BigDecimal("7.000000"));
        Fixture fixture = new Fixture(source, available);

        int written = fixture.service.postQcStatusTransition(command("IQC_PENDING", "AVAILABLE", "4"));

        assertEquals(1, written);
        assertEquals(0, available.getOnHandQty().compareTo(new BigDecimal("7")));
        // (3×7 + 4×5) ÷ 7 = 5.857143
        assertEquals(0, available.getUnitCost().compareTo(new BigDecimal("5.857143")));
        assertEquals(2, fixture.transactions.size());
    }

    @Test
    @DisplayName("库存状态漂移：来源行当前状态与命令不符时拒绝转换")
    void statusDriftRejects()
    {
        InventoryBalance source = balance(101L, "AVAILABLE", "10");
        Fixture fixture = new Fixture(source);

        ServiceException error = assertThrows(ServiceException.class,
                () -> fixture.service.postQcStatusTransition(command("IQC_PENDING", "AVAILABLE", "10")));

        assertTrue(error.getMessage().contains("库存状态已变化"));
        assertTrue(fixture.updates.isEmpty());
        assertTrue(fixture.transactions.isEmpty());
    }

    @Test
    @DisplayName("转换数量超过在库量：拒绝并保持余额不变")
    void overReleaseRejects()
    {
        InventoryBalance source = balance(101L, "IQC_PENDING", "10");
        Fixture fixture = new Fixture(source);

        ServiceException error = assertThrows(ServiceException.class,
                () -> fixture.service.postQcStatusTransition(command("IQC_PENDING", "AVAILABLE", "10.5")));

        assertTrue(error.getMessage().contains("在库量不足"));
        assertEquals(0, source.getOnHandQty().compareTo(new BigDecimal("10")));
        assertTrue(fixture.updates.isEmpty());
        assertTrue(fixture.transactions.isEmpty());
    }

    @Test
    @DisplayName("数量全为 0：不产生任何余额变更与流水")
    void zeroQtySkipsEverything()
    {
        Fixture fixture = new Fixture(balance(101L, "IQC_PENDING", "10"));

        int written = fixture.service.postQcStatusTransition(command("IQC_PENDING", "AVAILABLE", "0"));

        assertEquals(0, written);
        assertTrue(fixture.updates.isEmpty());
        assertTrue(fixture.transactions.isEmpty());
    }

    @Test
    @DisplayName("重复提交：同一检验单同一动作已有 OUT 流水时整行跳过")
    void duplicateEventIsIdempotent()
    {
        Fixture fixture = new Fixture(balance(101L, "IQC_PENDING", "10"));
        fixture.existingTx = 1L;

        int written = fixture.service.postQcStatusTransition(command("IQC_PENDING", "AVAILABLE", "10"));

        assertEquals(0, written);
        assertTrue(fixture.updates.isEmpty());
        assertTrue(fixture.transactions.isEmpty());
    }

    @Test
    @DisplayName("命令校验：检验单号/动作标识必填，转出转入状态不能相同")
    void invalidCommandsRejected()
    {
        Fixture fixture = new Fixture(balance(101L, "IQC_PENDING", "10"));

        QcTransitionCommand missingInspNo = command("IQC_PENDING", "AVAILABLE", "1");
        missingInspNo.setInspNo(" ");
        assertTrue(assertThrows(ServiceException.class,
                () -> fixture.service.postQcStatusTransition(missingInspNo)).getMessage().contains("检验单号"));

        QcTransitionCommand missingEventKey = command("IQC_PENDING", "AVAILABLE", "1");
        missingEventKey.setEventKey(null);
        assertTrue(assertThrows(ServiceException.class,
                () -> fixture.service.postQcStatusTransition(missingEventKey)).getMessage().contains("动作标识"));

        assertTrue(assertThrows(ServiceException.class,
                () -> fixture.service.postQcStatusTransition(command("IQC_PENDING", "IQC_PENDING", "1")))
                .getMessage().contains("不能相同"));
    }

    private static QcTransitionCommand command(String fromStatus, String toStatus, String qty)
    {
        QcTransitionCommand command = new QcTransitionCommand();
        command.setInspId(5001L);
        command.setInspNo(INSP_NO);
        command.setEventKey(EVENT_RELEASE);
        command.setOperator("qc-user");
        QcTransitionLine line = new QcTransitionLine();
        line.setLineNo(1);
        line.setSourceBalanceId(101L);
        line.setFromStatus(fromStatus);
        line.setToStatus(toStatus);
        line.setQty(new BigDecimal(qty));
        command.getLines().add(line);
        return command;
    }

    private static InventoryBalance balance(long id, String status, String onHand)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(id);
        balance.setMaterialId(301L);
        balance.setMaterialCode("MAT-301");
        balance.setMaterialName("轴承");
        balance.setBaseUnitId(1L);
        balance.setBaseUom("PCS");
        balance.setWarehouseSiteId(11L);
        balance.setWarehouseName("主仓");
        balance.setZoneSiteId(12L);
        balance.setZoneName("来料区");
        balance.setLocationSiteId(13L);
        balance.setLocationCode("A-01");
        balance.setLocationName("货位A01");
        balance.setLotNo("LOT-1");
        balance.setStockStatus(status);
        balance.setOnHandQty(new BigDecimal(onHand));
        balance.setReservedQty(BigDecimal.ZERO);
        balance.setFrozenQty(BigDecimal.ZERO);
        balance.setAvailableQty(new BigDecimal(onHand));
        balance.setUnitCost(new BigDecimal("5.000000"));
        balance.setVersion(0);
        return balance;
    }

    private static String dimKey(Object... args)
    {
        StringBuilder key = new StringBuilder();
        for (Object arg : args)
        {
            key.append(arg).append('|');
        }
        return key.toString();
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

    private static <T> T unused(Class<T> type)
    {
        return proxy(type, (methodName, args) -> {
            throw new UnsupportedOperationException("未预期调用: " + type.getSimpleName() + "." + methodName);
        });
    }

    /**
     * 内存版库存仓储：按 ID 与六维键索引余额，记录更新与流水写入。
     */
    private static final class Fixture
    {
        final Map<Long, InventoryBalance> byId = new HashMap<>();

        final Map<String, InventoryBalance> byDim = new HashMap<>();

        final List<InventoryBalance> updates = new ArrayList<>();

        final List<InventoryTransaction> transactions = new ArrayList<>();

        long nextBalanceId = 9000L;

        long existingTx;

        final InventoryPostingServiceImpl service;

        Fixture(InventoryBalance... balances)
        {
            for (InventoryBalance balance : balances)
            {
                byId.put(balance.getId(), balance);
                byDim.put(dimKey(balance.getMaterialId(), balance.getWarehouseSiteId(), balance.getZoneSiteId(),
                        balance.getLocationSiteId(), balance.getLotNo(), balance.getStockStatus()), balance);
            }
            service = new InventoryPostingServiceImpl(unused(InventoryLotMapper.class), balanceMapper(),
                    transactionMapper(), unused(InventoryReservationMapper.class), unused(SiteMapper.class),
                    unused(IBusinessCodeService.class));
        }

        private InventoryBalanceMapper balanceMapper()
        {
            return proxy(InventoryBalanceMapper.class, (methodName, args) -> {
                switch (methodName)
                {
                    case "selectByIdForUpdate":
                        return byId.get(((Number) args[0]).longValue());
                    case "selectForUpdate":
                        return byDim.get(dimKey(args));
                    case "updateById":
                        updates.add((InventoryBalance) args[0]);
                        return 1;
                    case "insert":
                    {
                        InventoryBalance created = (InventoryBalance) args[0];
                        if (created.getId() == null)
                        {
                            created.setId(nextBalanceId++);
                        }
                        byId.put(created.getId(), created);
                        byDim.put(dimKey(created.getMaterialId(), created.getWarehouseSiteId(),
                                created.getZoneSiteId(), created.getLocationSiteId(), created.getLotNo(),
                                created.getStockStatus()), created);
                        return 1;
                    }
                    default:
                        throw new UnsupportedOperationException("未预期的余额 Mapper 调用: " + methodName);
                }
            });
        }

        private InventoryTransactionMapper transactionMapper()
        {
            return proxy(InventoryTransactionMapper.class, (methodName, args) -> {
                switch (methodName)
                {
                    case "selectCount":
                        return existingTx;
                    case "insert":
                        transactions.add((InventoryTransaction) args[0]);
                        return 1;
                    default:
                        throw new UnsupportedOperationException("未预期的流水 Mapper 调用: " + methodName);
                }
            });
        }
    }
}
