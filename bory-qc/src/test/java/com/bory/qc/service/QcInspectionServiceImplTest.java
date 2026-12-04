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

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.inv.domain.dto.QcTransitionCommand;
import com.bory.inv.domain.dto.QcTransitionLine;
import com.bory.inv.mapper.InventoryBalanceMapper;
import com.bory.inv.service.IInventoryPostingService;
import com.bory.qc.domain.QcInspLot;
import com.bory.qc.domain.QcInspResult;
import com.bory.qc.domain.QcInspStockLink;
import com.bory.qc.domain.QcNcr;
import com.bory.qc.domain.dto.QcJudgeDecision;
import com.bory.qc.domain.dto.QcJudgeSubmitDTO;
import com.bory.qc.mapper.QcBaselineMapper;
import com.bory.qc.mapper.QcInspLotMapper;
import com.bory.qc.mapper.QcInspResultMapper;
import com.bory.qc.mapper.QcInspStockLinkMapper;
import com.bory.qc.mapper.QcItemMapper;
import com.bory.qc.mapper.QcNcrMapper;
import com.bory.qc.service.impl.QcInspectionServiceImpl;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 检验判定单测：数量守恒、重复判定拒绝、全合格放行、部分冻结生成 NCR、收货作废保护。
 * <p>
 * Mapper 用动态代理替身，库存过账服务用代理记录转换命令并返回行数，
 * 判定逻辑全部在服务内完成，不依赖 Spring 容器与数据库。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
class QcInspectionServiceImplTest
{
    private static final Long LOT_ID = 500L;
    private static final Long LINK_ID = 1L;
    private static final Long STOCK_ID = 9001L;
    private static final String INSP_NO = "QC_IQC202612010001";
    private static final String OPERATOR = "tester";

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), QcInspLot.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), QcInspStockLink.class);
    }

    @Test
    @DisplayName("全合格判定：单笔 AVAILABLE 转换、批结单 RELEASED、不生成 NCR")
    void judgeReleasesAllWhenFullyPass()
    {
        Fixture fixture = new Fixture();
        fixture.lot = lot("PENDING");
        fixture.links.add(link(LINK_ID, "100"));

        service(fixture).completeJudge(judge(LINK_ID, "100", "0"), OPERATOR);

        assertEquals(1, fixture.commands.size());
        QcTransitionCommand command = fixture.commands.get(0);
        assertEquals(LOT_ID, command.getInspId());
        assertEquals(INSP_NO, command.getInspNo());
        assertEquals("RELEASE", command.getEventKey());
        assertEquals(OPERATOR, command.getOperator());
        assertEquals(1, command.getLines().size());
        QcTransitionLine line = command.getLines().get(0);
        assertEquals(STOCK_ID, line.getSourceBalanceId());
        assertEquals("IQC_PENDING", line.getFromStatus());
        assertEquals("AVAILABLE", line.getToStatus());
        assertEquals(0, line.getQty().compareTo(new BigDecimal("100")));

        assertTrue(fixture.ncrs.isEmpty());
        assertEquals("COMPLETED", fixture.lot.getInspStatus());
        assertEquals("RELEASED", fixture.lot.getReleaseStatus());
        assertEquals(0, fixture.lot.getQtyPass().compareTo(new BigDecimal("100")));
        assertEquals(0, fixture.lot.getQtyRej().compareTo(BigDecimal.ZERO));
        assertEquals(OPERATOR, fixture.lot.getInspectorName());

        assertEquals(1, fixture.linkUpdates.size());
        QcInspStockLink link = fixture.links.get(0);
        assertEquals("COMPLETED", link.getStatus());
        assertEquals(0, link.getQtyReleased().compareTo(new BigDecimal("100")));
        assertEquals(0, link.getQtyHold().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("部分冻结判定：两笔转换 AVAILABLE/HOLD、批 PARTIAL_RELEASED 并生成 NCR")
    void judgeSplitsAndCreatesNcrWhenPartialHold()
    {
        Fixture fixture = new Fixture();
        fixture.lot = lot("PENDING");
        fixture.links.add(link(LINK_ID, "100"));

        service(fixture).completeJudge(judge(LINK_ID, "80", "20"), OPERATOR);

        assertEquals(1, fixture.commands.size());
        List<QcTransitionLine> lines = fixture.commands.get(0).getLines();
        assertEquals(2, lines.size());
        assertEquals("AVAILABLE", lines.get(0).getToStatus());
        assertEquals(0, lines.get(0).getQty().compareTo(new BigDecimal("80")));
        assertEquals("HOLD", lines.get(1).getToStatus());
        assertEquals(0, lines.get(1).getQty().compareTo(new BigDecimal("20")));

        assertEquals(1, fixture.ncrs.size());
        QcNcr ncr = fixture.ncrs.get(0);
        assertEquals(LOT_ID, ncr.getInspId());
        assertEquals(STOCK_ID, ncr.getSourceStockId());
        assertEquals("IQC", ncr.getSourceType());
        assertEquals(0, ncr.getQtyNg().compareTo(new BigDecimal("20")));
        assertEquals(0, ncr.getQtyHold().compareTo(new BigDecimal("20")));
        assertEquals("PENDING", ncr.getDispositionType());
        assertEquals("OPEN", ncr.getNcrStatus());
        assertEquals("NCR-001", ncr.getNcrNo());

        assertEquals("PARTIAL_RELEASED", fixture.lot.getReleaseStatus());
        assertEquals(0, fixture.lot.getQtyRej().compareTo(new BigDecimal("20")));
    }

    @Test
    @DisplayName("数量不守恒：判定前抛错，不产生任何库存转换")
    void rejectsQuantityMismatch()
    {
        Fixture fixture = new Fixture();
        fixture.lot = lot("PENDING");
        fixture.links.add(link(LINK_ID, "100"));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service(fixture).completeJudge(judge(LINK_ID, "80", "10"), OPERATOR));

        assertTrue(exception.getMessage().contains("待检数量"));
        assertTrue(fixture.commands.isEmpty());
        assertTrue(fixture.ncrs.isEmpty());
        assertEquals("PENDING", fixture.lot.getInspStatus());
    }

    @Test
    @DisplayName("已完成判定：拒绝重复提交，不再调用库存转换")
    void rejectsJudgeWhenAlreadyCompleted()
    {
        Fixture fixture = new Fixture();
        fixture.lot = lot("COMPLETED");
        fixture.links.add(link(LINK_ID, "100"));

        assertThrows(ServiceException.class,
                () -> service(fixture).completeJudge(judge(LINK_ID, "100", "0"), OPERATOR));

        assertTrue(fixture.commands.isEmpty());
    }

    @Test
    @DisplayName("收货作废保护：存在已完成检验批时拒绝，未完成批次批量取消")
    void cancelLotsForReceiptGuardsCompleted()
    {
        Fixture rejected = new Fixture();
        rejected.receiptLots.add(lot("COMPLETED"));

        assertThrows(ServiceException.class,
                () -> service(rejected).cancelLotsForReceipt(8001L, OPERATOR));
        assertTrue(rejected.lotUpdates.isEmpty());

        Fixture cancelled = new Fixture();
        cancelled.receiptLots.add(lot("PENDING"));

        service(cancelled).cancelLotsForReceipt(8001L, OPERATOR);

        assertEquals(1, cancelled.lotUpdates.size());
        assertEquals("CANCELLED", cancelled.lotUpdates.get(0).getInspStatus());
        assertEquals(1, cancelled.linkBatchUpdates);
    }

    private static QcInspLot lot(String status)
    {
        QcInspLot lot = new QcInspLot();
        lot.setId(LOT_ID);
        lot.setInspNo(INSP_NO);
        lot.setInspType("IQC");
        lot.setInspStatus(status);
        lot.setInspResult("NONE");
        lot.setReleaseStatus("NOT_RELEASED");
        lot.setMaterialId(301L);
        lot.setMaterialCode("MAT-301");
        lot.setMaterialName("测试物料");
        lot.setWarehouseId(11L);
        lot.setSourceNo("GR-001");
        return lot;
    }

    private static QcInspStockLink link(Long id, String qtySource)
    {
        QcInspStockLink link = new QcInspStockLink();
        link.setId(id);
        link.setInspId(LOT_ID);
        link.setStockId(STOCK_ID);
        link.setWarehouseId(11L);
        link.setLocationId(13L);
        link.setQtySource(new BigDecimal(qtySource));
        link.setQtyReleased(BigDecimal.ZERO);
        link.setQtyRejected(BigDecimal.ZERO);
        link.setQtyHold(BigDecimal.ZERO);
        link.setStatus("PENDING");
        return link;
    }

    private static QcJudgeSubmitDTO judge(Long linkId, String passQty, String holdQty)
    {
        QcJudgeSubmitDTO dto = new QcJudgeSubmitDTO();
        dto.setInspId(LOT_ID);
        dto.setInspResult("PASS");
        QcJudgeDecision decision = new QcJudgeDecision();
        decision.setLinkId(linkId);
        decision.setPassQty(new BigDecimal(passQty));
        decision.setHoldQty(new BigDecimal(holdQty));
        dto.getDecisions().add(decision);
        return dto;
    }

    private static QcInspectionServiceImpl service(Fixture fixture)
    {
        QcInspectionServiceImpl service = new QcInspectionServiceImpl();
        inject(service, "lotMapper", proxy(QcInspLotMapper.class, fixture::onLotMapper));
        inject(service, "linkMapper", proxy(QcInspStockLinkMapper.class, fixture::onLinkMapper));
        inject(service, "resultMapper", proxy(QcInspResultMapper.class, fixture::onResultMapper));
        inject(service, "ncrMapper", proxy(QcNcrMapper.class, fixture::onNcrMapper));
        inject(service, "itemMapper", unused(QcItemMapper.class));
        inject(service, "baselineMapper", unused(QcBaselineMapper.class));
        inject(service, "balanceMapper", unused(InventoryBalanceMapper.class));
        inject(service, "siteMapper", unused(SiteMapper.class));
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
        inject(service, "businessCodeService", proxy(IBusinessCodeService.class,
                (methodName, args) -> {
                    if ("generate".equals(methodName))
                    {
                        return "NCR-001";
                    }
                    throw new UnsupportedOperationException("未预期的发号调用: " + methodName);
                }));
        return service;
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = QcInspectionServiceImpl.class.getDeclaredField(fieldName);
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
        private QcInspLot lot;
        private final List<QcInspStockLink> links = new ArrayList<>();
        private final List<QcInspLot> receiptLots = new ArrayList<>();
        private final List<QcInspLot> lotUpdates = new ArrayList<>();
        private final List<QcInspStockLink> linkUpdates = new ArrayList<>();
        private final List<QcNcr> ncrs = new ArrayList<>();
        private final List<QcInspResult> results = new ArrayList<>();
        private final List<QcTransitionCommand> commands = new ArrayList<>();
        private int linkBatchUpdates;

        private Object onLotMapper(String methodName, Object[] args)
        {
            switch (methodName)
            {
                case "selectByIdForUpdate":
                    return lot;
                case "updateById":
                    lotUpdates.add((QcInspLot) args[0]);
                    return 1;
                case "selectList":
                    return receiptLots;
                case "selectCount":
                    return 0L;
                default:
                    throw new UnsupportedOperationException("未预期的检验批 Mapper 调用: " + methodName);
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
                case "update":
                    linkBatchUpdates++;
                    return 1;
                default:
                    throw new UnsupportedOperationException("未预期的桥接 Mapper 调用: " + methodName);
            }
        }

        private Object onResultMapper(String methodName, Object[] args)
        {
            if ("insert".equals(methodName))
            {
                results.add((QcInspResult) args[0]);
                return 1;
            }
            throw new UnsupportedOperationException("未预期的结果 Mapper 调用: " + methodName);
        }

        private Object onNcrMapper(String methodName, Object[] args)
        {
            if ("insert".equals(methodName))
            {
                ncrs.add((QcNcr) args[0]);
                return 1;
            }
            throw new UnsupportedOperationException("未预期的 NCR Mapper 调用: " + methodName);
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
}
