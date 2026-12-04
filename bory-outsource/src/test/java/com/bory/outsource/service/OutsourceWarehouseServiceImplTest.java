package com.bory.outsource.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOutsideWarehouse;
import com.bory.outsource.domain.dto.OsOutsideWarehouseSaveDTO;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOutsideWarehouseMapper;
import com.bory.outsource.service.impl.OutsourceWarehouseServiceImpl;
import com.bory.outsource.support.OutsourceTestSupport;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.supplier.domain.Supplier;
import com.bory.supplier.service.ISupplierService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 外协仓映射服务单测：唯一性、用途校验、停用/换绑在途校验与默认状态。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsourceWarehouseServiceImplTest
{
    private final Map<Long, OsOutsideWarehouse> warehouseById = new LinkedHashMap<>();

    private final Map<Long, Site> sites = new LinkedHashMap<>();

    private final Map<Long, Supplier> suppliers = new LinkedHashMap<>();

    private final List<OsOutsideWarehouse> inserted = new ArrayList<>();

    private final List<OsOutsideWarehouse> updates = new ArrayList<>();

    private final AtomicLong ids = new AtomicLong(9000);

    private long supplierMappingCount;

    private long siteMappingCount;

    private long inTransitCount;

    private boolean duplicateOnInsert;

    private Object pageWrapper;

    private OutsourceWarehouseServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsOutsideWarehouse.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsOrder.class);

        service = new OutsourceWarehouseServiceImpl();
        OutsourceTestSupport.inject(service, "warehouseMapper", warehouseMapper());
        OutsourceTestSupport.inject(service, "orderMapper", orderMapper());
        OutsourceTestSupport.inject(service, "siteMapper", siteMapper());
        OutsourceTestSupport.inject(service, "supplierService", supplierService());
    }

    private void supplier(long id, String name)
    {
        Supplier supplier = new Supplier();
        supplier.setId(id);
        supplier.setSupplierName(name);
        suppliers.put(id, supplier);
    }

    private void site(long id, String name, String usage)
    {
        Site site = new Site();
        site.setId(id);
        site.setSiteName(name);
        site.setPrimaryUsage(usage);
        sites.put(id, site);
    }

    private void warehouse(long id, long supplierId, long siteId, String status)
    {
        OsOutsideWarehouse entity = new OsOutsideWarehouse();
        entity.setId(id);
        entity.setSupplierId(supplierId);
        entity.setWarehouseSiteId(siteId);
        entity.setStatus(status);
        warehouseById.put(id, entity);
    }

    private OsOutsideWarehouseSaveDTO dto(Long supplierId, Long siteId, String status)
    {
        OsOutsideWarehouseSaveDTO dto = new OsOutsideWarehouseSaveDTO();
        dto.setSupplierId(supplierId);
        dto.setWarehouseSiteId(siteId);
        dto.setStatus(status);
        dto.setRemark("测试映射");
        return dto;
    }

    @Test
    @DisplayName("新增：回填供应商/地点名称并默认 ENABLED")
    void saveFillsNamesAndDefaultsStatus()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");

        Long id = service.saveWarehouse(dto(11L, 21L, null), "admin");

        assertNotNull(id);
        assertEquals(1, inserted.size());
        OsOutsideWarehouse saved = inserted.get(0);
        assertEquals("供应商甲", saved.getSupplierName());
        assertEquals("外协仓A", saved.getWarehouseName());
        assertEquals("ENABLED", saved.getStatus());
        assertEquals("admin", saved.getCreateBy());
        assertEquals("测试映射", saved.getRemark());
    }

    @Test
    @DisplayName("新增：供应商不存在拒绝")
    void saveRejectsMissingSupplier()
    {
        site(21L, "外协仓A", "WAREHOUSE");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveWarehouse(dto(11L, 21L, null), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_SUPPLIER_NOT_FOUND"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("新增：地点用途非 WAREHOUSE 拒绝")
    void saveRejectsNonWarehouseSite()
    {
        supplier(11L, "供应商甲");
        site(21L, "车间A", "SHOP_FLOOR");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveWarehouse(dto(11L, 21L, null), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_SITE_USAGE_INVALID"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("新增：供应商已绑定外协仓拒绝")
    void saveRejectsMappedSupplier()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");
        supplierMappingCount = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveWarehouse(dto(11L, 21L, null), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_SUPPLIER_MAPPED"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("新增：地点已被占用拒绝")
    void saveRejectsMappedSite()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");
        siteMappingCount = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveWarehouse(dto(11L, 21L, null), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_SITE_MAPPED"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("修改：停用且存在在途订单拒绝")
    void updateDisablingWithInTransitRejected()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");
        warehouse(31L, 11L, 21L, "ENABLED");
        inTransitCount = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.updateWarehouse(31L, dto(11L, 21L, "DISABLED"), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_IN_TRANSIT"), ex.getMessage());
        assertEquals(0, updates.size());
    }

    @Test
    @DisplayName("修改：无在途订单允许停用并刷新名称")
    void updateDisablingWithoutInTransit()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");
        warehouse(31L, 11L, 21L, "ENABLED");

        service.updateWarehouse(31L, dto(11L, 21L, "DISABLED"), "admin");

        assertEquals(1, updates.size());
        OsOutsideWarehouse update = updates.get(0);
        assertEquals(31L, update.getId());
        assertEquals("DISABLED", update.getStatus());
        assertEquals("供应商甲", update.getSupplierName());
        assertEquals("外协仓A", update.getWarehouseName());
        assertEquals("admin", update.getUpdateBy());
    }

    @Test
    @DisplayName("修改：缺供应商入参返回业务错误而非 NPE")
    void updateRejectsNullSupplierWithBusinessError()
    {
        site(21L, "外协仓A", "WAREHOUSE");
        warehouse(31L, 11L, 21L, "ENABLED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.updateWarehouse(31L, dto(null, 21L, "ENABLED"), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_SUPPLIER_NOT_FOUND"), ex.getMessage());
        assertEquals(0, updates.size());
    }

    @Test
    @DisplayName("修改：映射不存在拒绝")
    void updateRejectsMissingWarehouse()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.updateWarehouse(99L, dto(11L, 21L, "ENABLED"), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_NOT_FOUND"), ex.getMessage());
    }

    @Test
    @DisplayName("修改：未传状态沿用旧值，不把已停用映射恢复启用")
    void updateKeepsDisabledStatusWhenStatusOmitted()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");
        warehouse(31L, 11L, 21L, "DISABLED");

        service.updateWarehouse(31L, dto(11L, 21L, null), "admin");

        assertEquals(1, updates.size());
        assertEquals("DISABLED", updates.get(0).getStatus());
    }

    @Test
    @DisplayName("修改：站点事后停用仍允许停用既有映射")
    void updateDisablingAllowedWhenSiteDisabled()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");
        sites.get(21L).setStatus("DISABLED");
        warehouse(31L, 11L, 21L, "ENABLED");

        service.updateWarehouse(31L, dto(11L, 21L, "DISABLED"), "admin");

        assertEquals(1, updates.size());
        assertEquals("DISABLED", updates.get(0).getStatus());
    }

    @Test
    @DisplayName("修改：更换绑定且在途订单存在拒绝")
    void updateRebindingWithInTransitRejected()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");
        site(22L, "外协仓B", "WAREHOUSE");
        warehouse(31L, 11L, 21L, "ENABLED");
        inTransitCount = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.updateWarehouse(31L, dto(11L, 22L, "ENABLED"), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_IN_TRANSIT"), ex.getMessage());
        assertEquals(0, updates.size());
    }

    @Test
    @DisplayName("修改：备注传空显式清空")
    void updateClearsRemarkWhenNull()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");
        warehouse(31L, 11L, 21L, "ENABLED");
        OsOutsideWarehouseSaveDTO dto = dto(11L, 21L, "ENABLED");
        dto.setRemark(null);

        service.updateWarehouse(31L, dto, "admin");

        assertEquals("", updates.get(0).getRemark());
    }

    @Test
    @DisplayName("新增：地点已停用拒绝")
    void saveRejectsDisabledSite()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");
        sites.get(21L).setStatus("DISABLED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveWarehouse(dto(11L, 21L, null), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_SITE_DISABLED"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("新增：非法状态拒绝")
    void saveRejectsInvalidStatus()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveWarehouse(dto(11L, 21L, "PAUSED"), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_STATUS_INVALID"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("新增：并发撞唯一键包装为已占用")
    void saveWrapsDuplicateKey()
    {
        supplier(11L, "供应商甲");
        site(21L, "外协仓A", "WAREHOUSE");
        duplicateOnInsert = true;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveWarehouse(dto(11L, 21L, null), "admin"));
        assertTrue(ex.getMessage().startsWith("OS_WAREHOUSE_ALREADY_MAPPED"), ex.getMessage());
    }

    @Test
    @DisplayName("分页：供应商/状态/仓库名称过滤片段")
    void selectPageFilters()
    {
        OsOutsideWarehouse query = new OsOutsideWarehouse();
        query.setSupplierId(11L);
        query.setStatus("ENABLED");
        query.setWarehouseName("外协");

        service.selectWarehousePage(new Page<>(1, 10), query);

        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) pageWrapper;
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("supplier_id"), sql);
        assertTrue(sql.contains("status"), sql);
        assertTrue(sql.contains("warehouse_name"), sql);
        assertTrue(sql.contains("LIKE"), sql);
    }

    private OsOutsideWarehouseMapper warehouseMapper()
    {
        InvocationHandler handler = (proxy, method, args) ->
        {
            String name = method.getName();
            if ("selectById".equals(name))
            {
                return warehouseById.get((Long) args[0]);
            }
            if ("selectPage".equals(name))
            {
                pageWrapper = args[1];
                return args[0];
            }
            if ("selectCount".equals(name))
            {
                AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) args[0];
                String sql = wrapper.getSqlSegment();
                return sql.contains("warehouse_site_id") ? siteMappingCount : supplierMappingCount;
            }
            if ("insert".equals(name))
            {
                if (duplicateOnInsert)
                {
                    throw new org.springframework.dao.DuplicateKeyException("uk_os_outside_warehouse");
                }
                OsOutsideWarehouse entity = (OsOutsideWarehouse) args[0];
                entity.setId(ids.incrementAndGet());
                inserted.add(entity);
                return 1;
            }
            if ("updateById".equals(name))
            {
                updates.add((OsOutsideWarehouse) args[0]);
                return 1;
            }
            throw new UnsupportedOperationException(name);
        };
        return OutsourceTestSupport.proxy(OsOutsideWarehouseMapper.class, handler);
    }

    private OsOrderMapper orderMapper()
    {
        InvocationHandler handler = (proxy, method, args) ->
        {
            if ("selectCount".equals(method.getName()))
            {
                return inTransitCount;
            }
            throw new UnsupportedOperationException(method.getName());
        };
        return OutsourceTestSupport.proxy(OsOrderMapper.class, handler);
    }

    private SiteMapper siteMapper()
    {
        InvocationHandler handler = (proxy, method, args) ->
        {
            if ("selectById".equals(method.getName()))
            {
                return sites.get((Long) args[0]);
            }
            throw new UnsupportedOperationException(method.getName());
        };
        return OutsourceTestSupport.proxy(SiteMapper.class, handler);
    }

    private ISupplierService supplierService()
    {
        InvocationHandler handler = (proxy, method, args) ->
        {
            if ("selectSupplierById".equals(method.getName()))
            {
                return suppliers.get((Long) args[0]);
            }
            throw new UnsupportedOperationException(method.getName());
        };
        return OutsourceTestSupport.proxy(ISupplierService.class, handler);
    }
}
