package com.bory.outsource.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.InvOutsideStock;
import com.bory.outsource.domain.InvOutsideTransaction;
import com.bory.outsource.domain.dto.OutsideStockCommand;
import com.bory.outsource.domain.dto.OutsideStockSegment;
import com.bory.outsource.mapper.InvOutsideStockMapper;
import com.bory.outsource.mapper.InvOutsideTransactionMapper;
import com.bory.outsource.service.impl.OutsideStockDomainServiceImpl;
import com.bory.outsource.support.OutsourceTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 外协仓台账引擎单测：FIFO/指定批次扣减、移动平均入仓、先校验后扣减、入仓幂等。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsideStockDomainServiceImplTest
{
    private final List<InvOutsideStock> stocks = new ArrayList<>();
    private final List<InvOutsideTransaction> txns = new ArrayList<>();
    private final AtomicLong ids = new AtomicLong(1000);

    private OutsideStockDomainService service;

    private static BigDecimal d(String v) { return new BigDecimal(v); }

    private static Date at(long millis) { return new Date(millis); }

    @BeforeEach
    void setUp() throws Exception
    {
        OutsideStockDomainServiceImpl impl = new OutsideStockDomainServiceImpl();
        OutsourceTestSupport.inject(impl, "stockMapper", stockMapper());
        OutsourceTestSupport.inject(impl, "txnMapper", txnMapper());
        service = impl;
    }

    private InvOutsideStock quote(String lotNo, String qty, String cost, Date inbound)
    {
        InvOutsideStock s = new InvOutsideStock();
        s.setId(ids.incrementAndGet());
        s.setWarehouseSiteId(9L);
        s.setSupplierId(7L);
        s.setMaterialId(5L);
        s.setMaterialCode("M-001");
        s.setLotNo(lotNo);
        s.setLocationSiteId(0L);
        s.setQty(d(qty));
        s.setUnitCost(d(cost));
        s.setInboundTime(inbound);
        s.setVersion(0);
        return s;
    }

    private OutsideStockCommand cmd(String qty)
    {
        OutsideStockCommand cmd = new OutsideStockCommand();
        cmd.setTxnType("BACKFLUSH_OUT");
        cmd.setBizType("QC");
        cmd.setBizNo("QC-001");
        cmd.setDocId(11L);
        cmd.setDocLineId(12L);
        cmd.setOperator("tester");
        cmd.setWarehouseSiteId(9L);
        cmd.setSupplierId(7L);
        cmd.setMaterialId(5L);
        cmd.setMaterialCode("M-001");
        cmd.setLotNo("");
        cmd.setLocationSiteId(0L);
        cmd.setQty(d(qty));
        return cmd;
    }

    private InvOutsideStockMapper stockMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            switch (method.getName())
            {
                case "selectFifoForUpdate":
                {
                    List<InvOutsideStock> rows = new ArrayList<>();
                    for (InvOutsideStock s : stocks)
                    {
                        if (s.getWarehouseSiteId().equals(args[0]) && s.getSupplierId().equals(args[1])
                                && s.getMaterialId().equals(args[2]) && s.getQty().signum() > 0)
                        {
                            rows.add(s);
                        }
                    }
                    rows.sort(Comparator.comparing(InvOutsideStock::getInboundTime)
                            .thenComparing(InvOutsideStock::getId));
                    return rows;
                }
                case "selectByLotForUpdate":
                {
                    List<InvOutsideStock> rows = new ArrayList<>();
                    for (InvOutsideStock s : stocks)
                    {
                        if (s.getWarehouseSiteId().equals(args[0]) && s.getSupplierId().equals(args[1])
                                && s.getMaterialId().equals(args[2]) && s.getLotNo().equals(args[3])
                                && s.getQty().signum() > 0)
                        {
                            rows.add(s);
                        }
                    }
                    rows.sort(Comparator.comparing(InvOutsideStock::getInboundTime)
                            .thenComparing(InvOutsideStock::getId));
                    return rows;
                }
                case "selectByKeyForUpdate":
                {
                    for (InvOutsideStock s : stocks)
                    {
                        if (s.getWarehouseSiteId().equals(args[0]) && s.getSupplierId().equals(args[1])
                                && s.getMaterialId().equals(args[2]) && s.getLotNo().equals(args[3])
                                && s.getLocationSiteId().equals(args[4]))
                        {
                            return s;
                        }
                    }
                    return null;
                }
                case "updateById":
                    return 1;
                case "insert":
                {
                    InvOutsideStock s = (InvOutsideStock) args[0];
                    if (s.getId() == null)
                    {
                        s.setId(ids.incrementAndGet());
                    }
                    stocks.add(s);
                    return 1;
                }
                default:
                    return defaultAnswer(method.getName(), args);
            }
        };
        return OutsourceTestSupport.proxy(InvOutsideStockMapper.class, handler);
    }

    private InvOutsideTransactionMapper txnMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            switch (method.getName())
            {
                case "selectByIdempotentKey":
                {
                    for (InvOutsideTransaction t : txns)
                    {
                        if (t.getIdempotentKey().equals(args[0]))
                        {
                            return t;
                        }
                    }
                    return null;
                }
                case "insertIgnore":
                {
                    InvOutsideTransaction t = (InvOutsideTransaction) args[0];
                    for (InvOutsideTransaction existing : txns)
                    {
                        if (existing.getIdempotentKey().equals(t.getIdempotentKey()))
                        {
                            return 0;
                        }
                    }
                    if (t.getId() == null)
                    {
                        t.setId(ids.incrementAndGet());
                    }
                    txns.add(t);
                    return 1;
                }
                default:
                    return defaultAnswer(method.getName(), args);
            }
        };
        return OutsourceTestSupport.proxy(InvOutsideTransactionMapper.class, handler);
    }

    private static Object defaultAnswer(String name, Object[] args)
    {
        if ("toString".equals(name))
        {
            return "proxy";
        }
        if ("hashCode".equals(name))
        {
            return System.identityHashCode(name);
        }
        if ("equals".equals(name))
        {
            return false;
        }
        throw new UnsupportedOperationException(name);
    }

    @Test
    @DisplayName("FIFO 扣 90：先扣 1 月批次 60，再扣 2 月批次 30，两段成本 10/20")
    void deductFifoSplitsLots()
    {
        InvOutsideStock jan = quote("L1", "60", "10", at(1_700_000_000_000L));
        InvOutsideStock feb = quote("L2", "60", "20", at(1_710_000_000_000L));
        stocks.add(jan);
        stocks.add(feb);

        List<OutsideStockSegment> segments = service.deductFifo(cmd("90"));

        assertEquals(2, segments.size());
        assertEquals(0, segments.get(0).getQty().compareTo(d("60")));
        assertEquals(0, segments.get(0).getUnitCost().compareTo(d("10")));
        assertEquals("L1", segments.get(0).getLotNo());
        assertEquals(0, segments.get(1).getQty().compareTo(d("30")));
        assertEquals(0, segments.get(1).getUnitCost().compareTo(d("20")));
        assertEquals(0, jan.getQty().signum());
        assertEquals(0, feb.getQty().compareTo(d("30")));
        assertEquals(2, txns.size());
        assertEquals("OUT", txns.get(0).getDirection());
        assertEquals(0, txns.get(0).getQty().compareTo(d("60")));
        // 段携带各自流水 ID，供 Task 9 回写 outside_txn_id
        assertEquals(txns.get(0).getId(), segments.get(0).getTxnId());
        assertEquals(txns.get(1).getId(), segments.get(1).getTxnId());
        assertNotEquals(segments.get(0).getTxnId(), segments.get(1).getTxnId());
    }

    @Test
    @DisplayName("FIFO 扣 200 超量：抛 OS_OUTSIDE_STOCK_SHORT，两批数量不变、无流水")
    void deductFifoShortfallDoesNotMutate()
    {
        InvOutsideStock jan = quote("L1", "60", "10", at(1_700_000_000_000L));
        InvOutsideStock feb = quote("L2", "60", "20", at(1_710_000_000_000L));
        stocks.add(jan);
        stocks.add(feb);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.deductFifo(cmd("200")));
        assertTrue(ex.getMessage().contains("OS_OUTSIDE_STOCK_SHORT"));
        assertEquals(0, jan.getQty().compareTo(d("60")));
        assertEquals(0, feb.getQty().compareTo(d("60")));
        assertTrue(txns.isEmpty());
    }

    @Test
    @DisplayName("指定批次扣 10：只动该批次，段成本取该批成本")
    void deductByLotOnlyTouchesTargetLot()
    {
        InvOutsideStock jan = quote("L1", "60", "10", at(1_700_000_000_000L));
        InvOutsideStock feb = quote("L2", "60", "20", at(1_710_000_000_000L));
        stocks.add(jan);
        stocks.add(feb);
        OutsideStockCommand cmd = cmd("10");
        cmd.setLotNo("L2");

        List<OutsideStockSegment> segments = service.deductByLot(cmd);

        assertEquals(1, segments.size());
        assertEquals("L2", segments.get(0).getLotNo());
        assertEquals(0, segments.get(0).getUnitCost().compareTo(d("20")));
        assertEquals(0, jan.getQty().compareTo(d("60")));
        assertEquals(0, feb.getQty().compareTo(d("50")));
    }

    @Test
    @DisplayName("入仓到已有余额：数量累加、成本移动平均 15、inbound_time 不变")
    void receiveInWeightedAverage()
    {
        Date inbound = at(1_700_000_000_000L);
        InvOutsideStock row = quote("", "100", "10", inbound);
        stocks.add(row);
        OutsideStockCommand cmd = cmd("100");
        cmd.setTxnType("ISSUE_IN");
        cmd.setUnitCost(d("20"));

        Long txnId = service.receiveIn(cmd);

        assertNotNull(txnId);
        assertEquals(1, stocks.size());
        assertEquals(0, row.getQty().compareTo(d("200")));
        assertEquals(0, row.getUnitCost().compareTo(d("15")));
        assertSame(inbound, row.getInboundTime());
        assertEquals(1, row.getVersion());
        assertEquals("QC-001", row.getLastTxnNo());
        assertEquals(1, txns.size());
        assertEquals("IN", txns.get(0).getDirection());
        assertEquals(0, txns.get(0).getBeforeQty().compareTo(d("100")));
        assertEquals(0, txns.get(0).getAfterQty().compareTo(d("200")));
    }

    @Test
    @DisplayName("入仓到空余额行：inbound_time 重置为当前")
    void receiveInResetsInboundTimeWhenEmpty()
    {
        Date stale = at(1_600_000_000_000L);
        InvOutsideStock row = quote("", "0", "5", stale);
        stocks.add(row);
        OutsideStockCommand cmd = cmd("30");
        cmd.setTxnType("ISSUE_IN");
        cmd.setUnitCost(d("7"));

        service.receiveIn(cmd);

        assertNotSame(stale, row.getInboundTime());
        assertTrue(row.getInboundTime().after(stale));
        assertEquals(0, row.getUnitCost().compareTo(d("7")));
    }

    @Test
    @DisplayName("入仓重复调用：返回同一流水、库存不重复累加、流水仍 1 条")
    void receiveInIsIdempotent()
    {
        OutsideStockCommand cmd = cmd("40");
        cmd.setTxnType("ISSUE_IN");
        cmd.setUnitCost(d("9"));

        Long first = service.receiveIn(cmd);
        Long second = service.receiveIn(cmd);

        assertEquals(first, second);
        assertEquals(1, stocks.size());
        assertEquals(0, stocks.get(0).getQty().compareTo(d("40")));
        assertEquals(1, txns.size());
    }

    @Test
    @DisplayName("指定批次扣 100 超量：只针对该批次校验并发错，其余批次不受影响")
    void deductByLotShortfallDoesNotMutate()
    {
        InvOutsideStock jan = quote("L1", "60", "10", at(1_700_000_000_000L));
        InvOutsideStock feb = quote("L2", "60", "20", at(1_710_000_000_000L));
        stocks.add(jan);
        stocks.add(feb);
        OutsideStockCommand cmd = cmd("100");
        cmd.setLotNo("L2");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.deductByLot(cmd));
        assertTrue(ex.getMessage().contains("OS_OUTSIDE_STOCK_SHORT"));
        assertEquals(0, feb.getQty().compareTo(d("60")));
        assertEquals(0, jan.getQty().compareTo(d("60")));
        assertTrue(txns.isEmpty());
    }

    @Test
    @DisplayName("流水幂等键冲突：抛 OS_OUTSIDE_STOCK_TXN_DUP 让事务回滚，不静默吞流水")
    void txnKeyCollisionFailsLoud()
    {
        stocks.add(quote("L1", "60", "10", at(1_700_000_000_000L)));
        InvOutsideTransaction seeded = new InvOutsideTransaction();
        seeded.setId(ids.incrementAndGet());
        seeded.setIdempotentKey("QC:QC-001:12:BACKFLUSH_OUT:1");
        txns.add(seeded);

        // 无 Spring 事务代理时库存已在内存变更；真实事务中该异常会连同 updateById 一起回滚
        ServiceException ex = assertThrows(ServiceException.class, () -> service.deductFifo(cmd("10")));
        assertTrue(ex.getMessage().contains("OS_OUTSIDE_STOCK_TXN_DUP"));
        assertEquals(1, txns.size());
    }

    @Test
    @DisplayName("docLineId 为空：幂等键记 0")
    void idempotentKeyUsesZeroForNullDocLine()
    {
        OutsideStockCommand cmd = cmd("5");
        cmd.setTxnType("ISSUE_IN");
        cmd.setDocLineId(null);

        service.receiveIn(cmd);

        assertEquals(1, txns.size());
        assertEquals("QC:QC-001:0:ISSUE_IN:1", txns.get(0).getIdempotentKey());
    }

    @Test
    @DisplayName("命令缺必填字段：抛 OS_OUTSIDE_STOCK_CMD_INCOMPLETE")
    void incompleteCommandRejected()
    {
        OutsideStockCommand cmd = cmd("5");
        cmd.setBizNo(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.receiveIn(cmd));
        assertTrue(ex.getMessage().contains("OS_OUTSIDE_STOCK_CMD_INCOMPLETE"));
    }

    @Test
    @DisplayName("非正数量：扣减与入仓都拒绝")
    void nonPositiveQtyRejected()
    {
        stocks.add(quote("L1", "60", "10", at(1_700_000_000_000L)));
        assertThrows(ServiceException.class, () -> service.deductFifo(cmd("0")));
        OutsideStockCommand in = cmd("0");
        in.setTxnType("ISSUE_IN");
        assertThrows(ServiceException.class, () -> service.receiveIn(in));
        assertFalse(txns.size() > 0);
    }
}
