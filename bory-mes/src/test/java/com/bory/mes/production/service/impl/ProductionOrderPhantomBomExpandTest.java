package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomItem;
import com.bory.material.domain.vo.MaterialBomTreeNodeVO;
import com.bory.material.service.IMaterialBomEngineService;
import com.bory.material.service.IMaterialBomService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionOrderMaterialMapper;
import com.bory.mes.production.service.impl.ProductionOrderServiceImpl;
import com.bory.system.number.service.BusinessNumberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0176（8.5-17）：工单建单用料快照对虚拟件（BOM 供应方式=3）多层穿透。
 * <p>
 * 锁定口径：虚拟件自身不出现在用料行，其下层（含多层虚拟链）按「用量 × 累计折算系数」
 * 落进用料行；遇非虚拟件（半成品）停层，其子件属于下级工单不进本单快照；
 * 无已发布下级 BOM 的虚拟件保留为自身领料行（修复原直接丢弃导致的缺料）；
 * 环引用依赖引擎显式业务异常透出；反冲（供应方式=2）叶子行映射 BACKFLUSH。
 * </p>
 */
class ProductionOrderPhantomBomExpandTest
{
    private static final long PRODUCT_ID = 1L;
    private static final long PHANTOM_ID = 2L;
    private static final long PHANTOM2_ID = 3L;
    private static final long LEAF_S1_ID = 4L;
    private static final long LEAF_BF_ID = 5L;
    private static final long DEEP_BELOW_SEMI_ID = 6L;
    private static final long PLAIN_M_ID = 7L;
    private static final long PHANTOM_NO_BOM_ID = 8L;
    private static final long SEMI_ID = 9L;

    private ProductionOrderMapper moMapper;

    private ProductionOrderMaterialMapper moMaterialMapper;

    private IMaterialBomService materialBomService;

    private IMaterialBomEngineService materialBomEngineService;

    private ProductionOrderServiceImpl service;

    /** 物料档案：id -> Material，loadMaterials 按需返回 */
    private final Map<Long, Material> materialDb = new LinkedHashMap<>();

    @BeforeEach
    void setUp()
    {
        moMapper = mock(ProductionOrderMapper.class);
        moMaterialMapper = mock(ProductionOrderMaterialMapper.class);
        materialBomService = mock(IMaterialBomService.class);
        materialBomEngineService = mock(IMaterialBomEngineService.class);
        MaterialInfoFiller filler = mock(MaterialInfoFiller.class);
        when(filler.loadMaterials(anyCollection())).thenAnswer(inv ->
        {
            Collection<Long> ids = inv.getArgument(0);
            Map<Long, Material> out = new HashMap<>();
            for (Long id : ids)
            {
                Material m = materialDb.get(id);
                if (m != null)
                {
                    out.put(id, m);
                }
            }
            return out;
        });
        when(filler.loadUnitNames(anyCollection())).thenAnswer(inv ->
        {
            Collection<Long> unitIds = inv.getArgument(0);
            Map<Long, String> out = new HashMap<>();
            for (Long id : unitIds)
            {
                out.put(id, "PCS");
            }
            return out;
        });

        materialDb.clear();
        materialDb.put(PRODUCT_ID, material(PRODUCT_ID, "FG01", "成品"));
        materialDb.put(PHANTOM_ID, material(PHANTOM_ID, "PH01", "虚拟件"));
        materialDb.put(PHANTOM2_ID, material(PHANTOM2_ID, "PH02", "二级虚拟件"));
        materialDb.put(LEAF_S1_ID, material(LEAF_S1_ID, "S01", "子件一"));
        materialDb.put(LEAF_BF_ID, material(LEAF_BF_ID, "S02", "反冲子件"));
        materialDb.put(DEEP_BELOW_SEMI_ID, material(DEEP_BELOW_SEMI_ID, "S03", "半成品之下"));
        materialDb.put(PLAIN_M_ID, material(PLAIN_M_ID, "M01", "普通子件"));
        materialDb.put(PHANTOM_NO_BOM_ID, material(PHANTOM_NO_BOM_ID, "PH03", "无下级BOM虚拟件"));
        materialDb.put(SEMI_ID, material(SEMI_ID, "SE01", "半成品"));

        service = new ProductionOrderServiceImpl();
        inject(service, "moMapper", moMapper);
        inject(service, "moMaterialMapper", moMaterialMapper);
        inject(service, "materialBomService", materialBomService);
        inject(service, "materialInfoFiller", filler);
        inject(service, "businessNumberService", numberService());
        // 修复后实现才会持有引擎字段；红阶段字段不存在时跳过注入，让断言以行为差异失败
        injectOptional(service, "materialBomEngineService", materialBomEngineService);
    }

    @Test
    void phantomDrillsThroughMultiLevelAndStopsAtFirstRealMaterial()
    {
        // 成品 BOM：虚拟件 PH01（用量 2、损耗 10%）+ 普通件 M01（用量 1）
        useBom(bom(item(10, PHANTOM_ID, "3", "2", "10"), item(20, PLAIN_M_ID, "1", "1", "0")));
        // PH01 展开树（targetQty=1）：二级虚拟件 PH02 -> 叶子 S01（毛量 3）；半成品 SE01（毛量 1.5）其下 S03 不应出现
        MaterialBomTreeNodeVO s1 = node(LEAF_S1_ID, "1", "3", false);
        MaterialBomTreeNodeVO ph2 = node(PHANTOM2_ID, "3", "0", true);
        ph2.getChildren().add(s1);
        MaterialBomTreeNodeVO deep = node(DEEP_BELOW_SEMI_ID, "1", "7", false);
        MaterialBomTreeNodeVO semi = node(SEMI_ID, "1", "1.5", true);
        semi.getChildren().add(deep);
        MaterialBomTreeNodeVO root = node(PHANTOM_ID, "3", "0", true);
        root.getChildren().add(ph2);
        root.getChildren().add(semi);
        when(materialBomEngineService.expandBomTree(eq(PHANTOM_ID), anyString(), any(BigDecimal.class)))
                .thenReturn(root);

        List<ProductionOrderMaterial> lines = createAndCaptureLines();

        // 虚拟件 PH01/PH02 不落行；S01、SE01 折算进单行；SE01 之下 S03 停层不出
        assertEquals(3, lines.size(), "用料行应为 S01 + SE01 + M01：" + lines);
        ProductionOrderMaterial s1Line = lineOf(lines, LEAF_S1_ID);
        // 单耗 = 虚拟件折算系数 2×(1+10/100)=2.2 × 叶子毛量 3 = 6.6；损耗并入单耗后行损耗率记 0
        assertQty("6.6", s1Line.getUnitUsageQty());
        assertQty("0", s1Line.getScrapRate());
        assertQty("660", s1Line.getRequiredQty());
        assertEquals("PICK", s1Line.getSupplyType());
        ProductionOrderMaterial semiLine = lineOf(lines, SEMI_ID);
        assertQty("3.3", semiLine.getUnitUsageQty());
        assertQty("330", semiLine.getRequiredQty());
        assertQty("1", lineOf(lines, PLAIN_M_ID).getUnitUsageQty());
        assertQty("100", lineOf(lines, PLAIN_M_ID).getRequiredQty());
        assertTrue(lines.stream().noneMatch(l -> Long.valueOf(PHANTOM_ID).equals(l.getMaterialId())));
        assertTrue(lines.stream().noneMatch(l -> Long.valueOf(PHANTOM2_ID).equals(l.getMaterialId())));
        assertTrue(lines.stream().noneMatch(l -> Long.valueOf(DEEP_BELOW_SEMI_ID).equals(l.getMaterialId())));
        verify(materialBomEngineService).expandBomTree(eq(PHANTOM_ID), eq("1"), eq(BigDecimal.ONE));
    }

    @Test
    void phantomWithoutPublishedSubBomKeepsItsOwnPickLine()
    {
        useBom(bom(item(10, PHANTOM_NO_BOM_ID, "3", "1", "0")));
        when(materialBomEngineService.expandBomTree(eq(PHANTOM_NO_BOM_ID), anyString(), any(BigDecimal.class)))
                .thenReturn(node(PHANTOM_NO_BOM_ID, "3", "0", false));

        List<ProductionOrderMaterial> lines = createAndCaptureLines();

        assertEquals(1, lines.size());
        assertEquals(Long.valueOf(PHANTOM_NO_BOM_ID), lineOf(lines, PHANTOM_NO_BOM_ID).getMaterialId());
        assertQty("1", lineOf(lines, PHANTOM_NO_BOM_ID).getUnitUsageQty());
        assertQty("100", lineOf(lines, PHANTOM_NO_BOM_ID).getRequiredQty());
        assertEquals("PICK", lineOf(lines, PHANTOM_NO_BOM_ID).getSupplyType());
    }

    @Test
    void backflushLeafUnderPhantomMapsToBackflushSupply()
    {
        useBom(bom(item(10, PHANTOM_ID, "3", "1", "0")));
        MaterialBomTreeNodeVO root = node(PHANTOM_ID, "3", "0", true);
        root.getChildren().add(node(LEAF_BF_ID, "2", "2", false));
        when(materialBomEngineService.expandBomTree(eq(PHANTOM_ID), anyString(), any(BigDecimal.class)))
                .thenReturn(root);

        List<ProductionOrderMaterial> lines = createAndCaptureLines();

        assertEquals(1, lines.size());
        assertEquals("BACKFLUSH", lineOf(lines, LEAF_BF_ID).getSupplyType());
        assertQty("2", lineOf(lines, LEAF_BF_ID).getUnitUsageQty());
    }

    @Test
    void engineCycleErrorPropagatesAsBusinessException()
    {
        useBom(bom(item(10, PHANTOM_ID, "3", "2", "0"), item(20, PLAIN_M_ID, "1", "1", "0")));
        when(materialBomEngineService.expandBomTree(eq(PHANTOM_ID), anyString(), any(BigDecimal.class)))
                .thenThrow(new ServiceException("展开BOM时发现循环引用，物料ID: " + PHANTOM_ID));

        ServiceException ex = assertThrows(ServiceException.class, () -> createMo());
        assertTrue(ex.getMessage().contains("循环引用"), ex.getMessage());
        verify(moMapper, never()).insert(any(ProductionOrder.class));
    }

    @Test
    void phantomTreeReferencingOrderProductRejected()
    {
        useBom(bom(item(10, PHANTOM_ID, "3", "1", "0")));
        MaterialBomTreeNodeVO root = node(PHANTOM_ID, "3", "0", true);
        root.getChildren().add(node(PRODUCT_ID, "1", "1", false));
        when(materialBomEngineService.expandBomTree(eq(PHANTOM_ID), anyString(), any(BigDecimal.class)))
                .thenReturn(root);

        ServiceException ex = assertThrows(ServiceException.class, () -> createMo());
        assertTrue(ex.getMessage().contains("产出物料自身"), ex.getMessage());
        verify(moMapper, never()).insert(any(ProductionOrder.class));
    }

    @Test
    void plainBomExpansionDoesNotTouchEngineAndKeepsPerLineScrap()
    {
        useBom(bom(item(10, PLAIN_M_ID, "1", "2", "50"), item(20, LEAF_BF_ID, "2", "1", "0")));

        List<ProductionOrderMaterial> lines = createAndCaptureLines();

        assertEquals(2, lines.size());
        assertQty("2", lineOf(lines, PLAIN_M_ID).getUnitUsageQty());
        assertQty("50", lineOf(lines, PLAIN_M_ID).getScrapRate());
        assertQty("300", lineOf(lines, PLAIN_M_ID).getRequiredQty());
        assertEquals("BACKFLUSH", lineOf(lines, LEAF_BF_ID).getSupplyType());
        verifyNoInteractions(materialBomEngineService);
    }

    // ---------------- helpers ----------------

    private void useBom(MaterialBom bom)
    {
        when(materialBomService.selectDefaultPublishedBom(PRODUCT_ID)).thenReturn(bom);
    }

    private List<ProductionOrderMaterial> createAndCaptureLines()
    {
        createMo();
        ArgumentCaptor<ProductionOrderMaterial> captor =
                ArgumentCaptor.forClass(ProductionOrderMaterial.class);
        verify(moMaterialMapper, org.mockito.Mockito.times(lineInsertCount))
                .insert(captor.capture());
        return new ArrayList<>(captor.getAllValues());
    }

    private int lineInsertCount;

    private Long createMo()
    {
        ProductionOrder mo = new ProductionOrder();
        mo.setProductId(PRODUCT_ID);
        mo.setPlanQty(new BigDecimal("100"));
        org.mockito.Mockito.doAnswer(inv ->
        {
            lineInsertCount++;
            return 1;
        }).when(moMaterialMapper).insert(any(ProductionOrderMaterial.class));
        return service.createMo(mo, "tester");
    }

    private static ProductionOrderMaterial lineOf(List<ProductionOrderMaterial> lines, long materialId)
    {
        return lines.stream().filter(l -> Long.valueOf(materialId).equals(l.getMaterialId()))
                .findFirst().orElseThrow(() -> new AssertionError("缺少用料行 materialId=" + materialId));
    }

    private static void assertQty(String expected, BigDecimal actual)
    {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "expected=" + expected + " actual=" + actual);
    }

    private static Material material(long id, String code, String name)
    {
        Material m = new Material();
        m.setId(id);
        m.setMaterialCode(code);
        m.setMaterialName(name);
        m.setSpecModel(code + "-SP");
        m.setStatus("0");
        m.setBaseUnitId(100L);
        m.setBaseUnitName("PCS");
        return m;
    }

    private static MaterialBom bom(MaterialBomItem... items)
    {
        MaterialBom bom = new MaterialBom();
        bom.setId(10L);
        bom.setBomNo("BOM-001");
        bom.setBomVersion("V1");
        bom.setBaseQty(BigDecimal.ONE);
        bom.setParentMaterialId(PRODUCT_ID);
        List<MaterialBomItem> list = new ArrayList<>();
        for (MaterialBomItem item : items)
        {
            list.add(item);
        }
        bom.setItems(list);
        return bom;
    }

    private static MaterialBomItem item(int lineNo, long childMaterialId, String supplyType,
            String numerator, String scrapRate)
    {
        MaterialBomItem item = new MaterialBomItem();
        item.setLineNo(lineNo);
        item.setChildMaterialId(childMaterialId);
        item.setSupplyType(supplyType);
        item.setNumeratorQty(new BigDecimal(numerator));
        item.setDenominatorQty(BigDecimal.ONE);
        item.setScrapRate(new BigDecimal(scrapRate));
        return item;
    }

    private static MaterialBomTreeNodeVO node(long materialId, String supplyType,
            String totalGrossQty, boolean hasSubBom)
    {
        MaterialBomTreeNodeVO vo = new MaterialBomTreeNodeVO();
        vo.setMaterialId(materialId);
        vo.setSupplyType(supplyType);
        vo.setTotalGrossQty(new BigDecimal(totalGrossQty));
        vo.setHasSubBom(hasSubBom);
        return vo;
    }

    private static BusinessNumberService numberService()
    {
        BusinessNumberService numbers = mock(BusinessNumberService.class);
        when(numbers.generate(anyString(), any(), any())).thenReturn("MO-TEST-0001");
        return numbers;
    }

    private static void inject(Object target, String field, Object value)
    {
        try
        {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (NoSuchFieldException e)
        {
            throw new IllegalStateException("字段不存在: " + field, e);
        }
        catch (IllegalAccessException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static void injectOptional(Object target, String field, Object value)
    {
        try
        {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (NoSuchFieldException ignored)
        {
            // 红阶段实现尚未引入该字段
        }
        catch (IllegalAccessException e)
        {
            throw new IllegalStateException(e);
        }
    }
}
