package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.bory.asset.domain.dto.AssetCapitalizationSourceCommand;
import com.bory.asset.service.IAssetCapitalizationService;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.inv.domain.dto.InboundCommand;
import com.bory.inv.domain.dto.InboundLine;
import com.bory.inv.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.PurchaseReceiptItem;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.PurchaseReceiptItemMapper;
import com.bory.purchase.mapper.PurchaseReceiptMapper;
import com.bory.purchase.service.IPurchaseOrderService;
import com.bory.purchase.service.support.PurchaseInfoFiller;
import com.bory.qc.domain.QcBaseline;
import com.bory.qc.domain.dto.QcReceiptLotCommand;
import com.bory.qc.service.IQcBaselineService;
import com.bory.qc.service.IQcInspectionService;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.supplier.domain.Supplier;
import com.bory.system.service.IBusinessCodeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 采购收货「合格行必须指定入库仓库/库位」的回归单测（DEF-003）。
 * <p>
 * 覆盖四种情形：合格行缺仓库、缺库位必须整单拒绝且不落库；全部拒收不强制仓储信息；
 * 仓储齐全时必须调用过账并携带正确库区/库位，命中检验基线时同步建批。
 * Mapper 与下游服务均用动态代理替身，不依赖 Spring 容器与数据库。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
class PurchaseReceiptServiceImplTest
{
    private static final long PO_ID = 100L;

    private static final long PO_ITEM_ID = 200L;

    private static final long MATERIAL_ID = 300L;

    private static final long UNIT_ID = 1L;

    private static final long WAREHOUSE_ID = 11L;

    private static final long ZONE_ID = 12L;

    private static final long LOCATION_ID = 13L;

    private static final long SUPPLIER_ID = 500L;

    @BeforeEach
    void bindLoginUser()
    {
        SysUser user = new SysUser();
        user.setUserName("tester");
        LoginUser loginUser = new LoginUser(user, Collections.emptySet());
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(loginUser, null));
    }

    @AfterEach
    void clearLoginUser()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("合格行缺入库仓库：整单拒绝，错误信息带行号，且不写收货单")
    void qualifiedLineWithoutWarehouseRejected()
    {
        Fixture fixture = new Fixture(false);

        ServiceException error = assertThrows(ServiceException.class,
                () -> fixture.service.createReceipt(receipt(qualified("10"), null, LOCATION_ID)));

        assertTrue(error.getMessage().contains("第 1 行"));
        assertTrue(error.getMessage().contains("入库仓库"));
        assertTrue(fixture.receiptInserts.isEmpty());
        assertTrue(fixture.itemInserts.isEmpty());
        assertTrue(fixture.inboundCommands.isEmpty());
    }

    @Test
    @DisplayName("合格行缺入库库位：整单拒绝，错误信息带行号，且不写收货单")
    void qualifiedLineWithoutLocationRejected()
    {
        Fixture fixture = new Fixture(false);

        ServiceException error = assertThrows(ServiceException.class,
                () -> fixture.service.createReceipt(receipt(qualified("10"), WAREHOUSE_ID, null)));

        assertTrue(error.getMessage().contains("第 1 行"));
        assertTrue(error.getMessage().contains("入库库位"));
        assertTrue(fixture.receiptInserts.isEmpty());
        assertTrue(fixture.itemInserts.isEmpty());
        assertTrue(fixture.inboundCommands.isEmpty());
    }

    @Test
    @DisplayName("全部拒收：合格数量为 0 时不强制仓储信息，落单但不过账不建批")
    void allRejectedNeedsNoStorage()
    {
        Fixture fixture = new Fixture(false);

        PurchaseReceiptItem line = new PurchaseReceiptItem();
        line.setPoItemId(PO_ITEM_ID);
        line.setArrivalQty(new BigDecimal("5"));
        line.setQualifiedQty(BigDecimal.ZERO);
        line.setUnqualifiedQty(BigDecimal.ZERO);
        line.setRejectedQty(new BigDecimal("5"));

        Long receiptId = fixture.service.createReceipt(receipt(line, null, null));

        assertNotNull(receiptId);
        assertEquals(1, fixture.receiptInserts.size());
        assertEquals(1, fixture.itemInserts.size());
        assertTrue(fixture.inboundCommands.isEmpty());
        assertTrue(fixture.qcCommands.isEmpty());
    }

    @Test
    @DisplayName("仓储齐全：按库位父节点推导库区过账，命中基线时同步建检验批")
    void storageCompletePostsInventoryAndCreatesQcLots()
    {
        Fixture fixture = new Fixture(true);

        Long receiptId = fixture.service.createReceipt(
                receipt(qualified("10"), WAREHOUSE_ID, LOCATION_ID));

        assertNotNull(receiptId);
        assertEquals(1, fixture.inboundCommands.size());
        InboundCommand command = fixture.inboundCommands.get(0);
        assertEquals("PURCHASE_RECEIPT", command.getDocType());
        assertEquals(receiptId, command.getDocId());
        assertEquals(WAREHOUSE_ID, command.getWarehouseSiteId());
        assertEquals(1, command.getLines().size());
        InboundLine inboundLine = command.getLines().get(0);
        assertEquals(MATERIAL_ID, inboundLine.getMaterialId());
        assertEquals(0, inboundLine.getQty().compareTo(new BigDecimal("10")));
        assertEquals("PCS", inboundLine.getBaseUom());
        // 库区不由前端提交，按库位 parentId 推导
        assertEquals(ZONE_ID, inboundLine.getZoneSiteId());
        assertEquals(LOCATION_ID, inboundLine.getLocationSiteId());
        assertTrue(inboundLine.isIqcRequired());

        assertEquals(1, fixture.qcCommands.size());
        QcReceiptLotCommand qcCommand = fixture.qcCommands.get(0);
        assertEquals(receiptId, qcCommand.getReceiptId());
        assertEquals(1, qcCommand.getLines().size());
        assertEquals(LOCATION_ID, qcCommand.getLines().get(0).getLocationId());
        assertEquals(ZONE_ID, qcCommand.getLines().get(0).getZoneSiteId());
    }

    private static PurchaseReceipt receipt(PurchaseReceiptItem line, Long warehouseId, Long locationId)
    {
        line.setWarehouseId(warehouseId);
        line.setLocationId(locationId);
        PurchaseReceipt receipt = new PurchaseReceipt();
        receipt.setPoId(PO_ID);
        receipt.setItems(new ArrayList<>(List.of(line)));
        return receipt;
    }

    /** 一行 10 件、全部合格的收货明细 */
    private static PurchaseReceiptItem qualified(String qty)
    {
        PurchaseReceiptItem line = new PurchaseReceiptItem();
        line.setPoItemId(PO_ITEM_ID);
        line.setArrivalQty(new BigDecimal(qty));
        line.setQualifiedQty(new BigDecimal(qty));
        line.setUnqualifiedQty(BigDecimal.ZERO);
        line.setRejectedQty(BigDecimal.ZERO);
        return line;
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

    private static void inject(Object target, String field, Object value) throws ReflectiveOperationException
    {
        Field declared = target.getClass().getDeclaredField(field);
        declared.setAccessible(true);
        declared.set(target, value);
    }

    /** 物料填充器替身：不查库，直接给固定主档与单位名 */
    private static final class StubMaterialInfoFiller extends MaterialInfoFiller
    {
        @Override
        public Map<Long, Material> loadMaterials(Collection<Long> ids)
        {
            Material material = new Material();
            material.setId(MATERIAL_ID);
            material.setMaterialCode("MAT-300");
            material.setMaterialName("轴承");
            material.setSpecModel("6204");
            return Map.of(MATERIAL_ID, material);
        }

        @Override
        public Map<Long, String> loadUnitNames(Collection<Long> ids)
        {
            return Map.of(UNIT_ID, "PCS");
        }
    }

    /** 采购单填充器替身：只保留过账链路会用到的方法，其余置空 */
    private static final class StubPurchaseInfoFiller extends PurchaseInfoFiller
    {
        @Override
        public void fillReceipt(PurchaseReceipt receipt)
        {
            receipt.setSupplierName("测试供应商");
        }

        @Override
        public Map<Long, Supplier> loadSuppliers(Collection<Long> supplierIds)
        {
            return Collections.emptyMap();
        }
    }

    /**
     * 收货依赖装配：订单已生效未关闭，凭证/地点/基线均可控，过账与建批只记录不落库。
     */
    private static final class Fixture
    {
        final List<PurchaseReceipt> receiptInserts = new ArrayList<>();

        final List<PurchaseReceiptItem> itemInserts = new ArrayList<>();

        final List<InboundCommand> inboundCommands = new ArrayList<>();

        final List<QcReceiptLotCommand> qcCommands = new ArrayList<>();

        final PurchaseReceiptServiceImpl service = new PurchaseReceiptServiceImpl();

        private long nextReceiptId = 9001L;

        private long nextItemId = 9101L;

        Fixture(boolean baselineHit)
        {
            try
            {
                inject(service, "purchaseReceiptMapper", receiptMapper());
                inject(service, "purchaseReceiptItemMapper", receiptItemMapper());
                inject(service, "purchaseOrderMapper", orderMapper());
                inject(service, "purchaseOrderItemMapper", orderItemMapper());
                inject(service, "purchaseOrderService", orderService());
                inject(service, "businessCodeService", codeService());
                inject(service, "infoFiller", new StubPurchaseInfoFiller());
                inject(service, "inventoryPostingService", postingService());
                inject(service, "materialInfoFiller", new StubMaterialInfoFiller());
                inject(service, "siteMapper", siteMapper());
                inject(service, "qcBaselineService", baselineService(baselineHit));
                inject(service, "qcInspectionService", inspectionService());
                inject(service, "assetCapitalizationService", capitalizationService());
            }
            catch (ReflectiveOperationException e)
            {
                throw new IllegalStateException("收货单测依赖注入失败", e);
            }
        }

        private PurchaseReceiptMapper receiptMapper()
        {
            return proxy(PurchaseReceiptMapper.class, (methodName, args) -> {
                switch (methodName)
                {
                    case "insert":
                    {
                        PurchaseReceipt inserted = (PurchaseReceipt) args[0];
                        inserted.setId(nextReceiptId++);
                        receiptInserts.add(inserted);
                        return 1;
                    }
                    case "updateById":
                        return 1;
                    case "selectById":
                        return null;
                    default:
                        throw new UnsupportedOperationException("未预期的收货单 Mapper 调用: " + methodName);
                }
            });
        }

        private PurchaseReceiptItemMapper receiptItemMapper()
        {
            return proxy(PurchaseReceiptItemMapper.class, (methodName, args) -> {
                if (!"insert".equals(methodName))
                {
                    throw new UnsupportedOperationException("未预期的收货明细 Mapper 调用: " + methodName);
                }
                PurchaseReceiptItem inserted = (PurchaseReceiptItem) args[0];
                inserted.setId(nextItemId++);
                itemInserts.add(inserted);
                return 1;
            });
        }

        private PurchaseOrderMapper orderMapper()
        {
            return proxy(PurchaseOrderMapper.class, (methodName, args) -> {
                if (!"selectById".equals(methodName))
                {
                    throw new UnsupportedOperationException("未预期的订单 Mapper 调用: " + methodName);
                }
                PurchaseOrder order = new PurchaseOrder();
                order.setId(PO_ID);
                order.setPoNo("PO20261203001");
                order.setSupplierId(SUPPLIER_ID);
                order.setAuditStatus("2");
                order.setPoStatus("1");
                return order;
            });
        }

        private PurchaseOrderItemMapper orderItemMapper()
        {
            return proxy(PurchaseOrderItemMapper.class, (methodName, args) -> {
                switch (methodName)
                {
                    case "selectList":
                    {
                        PurchaseOrderItem item = new PurchaseOrderItem();
                        item.setId(PO_ITEM_ID);
                        item.setPoId(PO_ID);
                        item.setLineNo(10);
                        item.setMaterialId(MATERIAL_ID);
                        item.setUnitId(UNIT_ID);
                        item.setOrderQty(new BigDecimal("100"));
                        item.setReceivedQty(BigDecimal.ZERO);
                        item.setQualifiedQty(BigDecimal.ZERO);
                        item.setAssetFlag("0");
                        item.setUnitPrice(new BigDecimal("5.000000"));
                        return new ArrayList<>(List.of(item));
                    }
                    case "updateById":
                        return 1;
                    default:
                        throw new UnsupportedOperationException("未预期的订单明细 Mapper 调用: " + methodName);
                }
            });
        }

        private IPurchaseOrderService orderService()
        {
            return proxy(IPurchaseOrderService.class, (methodName, args) -> null);
        }

        private IBusinessCodeService codeService()
        {
            return proxy(IBusinessCodeService.class, (methodName, args) -> {
                if (!"generate".equals(methodName))
                {
                    throw new UnsupportedOperationException("未预期的发号服务调用: " + methodName);
                }
                return "GR20261203001";
            });
        }

        private IInventoryPostingService postingService()
        {
            return proxy(IInventoryPostingService.class, (methodName, args) -> {
                switch (methodName)
                {
                    case "postInbound":
                        inboundCommands.add((InboundCommand) args[0]);
                        return 1;
                    default:
                        throw new UnsupportedOperationException("未预期的库存服务调用: " + methodName);
                }
            });
        }

        private SiteMapper siteMapper()
        {
            return proxy(SiteMapper.class, (methodName, args) -> {
                if (!"selectById".equals(methodName))
                {
                    throw new UnsupportedOperationException("未预期的地点 Mapper 调用: " + methodName);
                }
                long id = ((Number) args[0]).longValue();
                if (id == WAREHOUSE_ID)
                {
                    return site(WAREHOUSE_ID, "WH01", "主仓", 0L);
                }
                if (id == ZONE_ID)
                {
                    return site(ZONE_ID, "ZONE01", "来料区", WAREHOUSE_ID);
                }
                if (id == LOCATION_ID)
                {
                    return site(LOCATION_ID, "BIN01", "货位A01", ZONE_ID);
                }
                return null;
            });
        }

        private static Site site(long id, String code, String name, Long parentId)
        {
            Site site = new Site();
            site.setId(id);
            site.setSiteCode(code);
            site.setSiteName(name);
            site.setParentId(parentId);
            return site;
        }

        private IQcBaselineService baselineService(boolean hit)
        {
            return proxy(IQcBaselineService.class, (methodName, args) -> {
                if (!"resolveIqcBaselines".equals(methodName))
                {
                    throw new UnsupportedOperationException("未预期的基线服务调用: " + methodName);
                }
                if (!hit)
                {
                    return Collections.emptyMap();
                }
                QcBaseline baseline = new QcBaseline();
                baseline.setId(7001L);
                baseline.setMaterialId(MATERIAL_ID);
                return Map.of(MATERIAL_ID, baseline);
            });
        }

        private IQcInspectionService inspectionService()
        {
            return proxy(IQcInspectionService.class, (methodName, args) -> {
                if (!"createLotsFromReceipt".equals(methodName))
                {
                    throw new UnsupportedOperationException("未预期的检验服务调用: " + methodName);
                }
                qcCommands.add((QcReceiptLotCommand) args[0]);
                return 1;
            });
        }

        private IAssetCapitalizationService capitalizationService()
        {
            return proxy(IAssetCapitalizationService.class, (methodName, args) -> {
                if (!"onReceiptConfirmed".equals(methodName))
                {
                    throw new UnsupportedOperationException("未预期的资产服务调用: " + methodName);
                }
                return 0;
            });
        }
    }
}
