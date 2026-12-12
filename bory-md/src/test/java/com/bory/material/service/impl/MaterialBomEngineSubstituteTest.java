package com.bory.material.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomItem;
import com.bory.material.domain.MaterialBomSubstitute;
import com.bory.material.domain.vo.MaterialBomRequirementSummaryVO;
import com.bory.material.domain.vo.MaterialBomSubstituteGroupVO;
import com.bory.material.domain.vo.MaterialBomTreeNodeVO;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.service.MaterialInfoFiller;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0131：BOM 展开引擎的替代组输出。
 * 锁定口径：组内 priority 升序、日粒度闭区间有效期（NULL 端视为无界）、
 * 替代系数仅 <=0/NULL 判非法（>1 为合法单位换算）、主料需求与毛需求回归不变、
 * 替代料批量一次取回（无 N+1）。
 */
class MaterialBomEngineSubstituteTest
{
    private static final Long BOM_ID = 9L;
    private static final Long ROOT_MATERIAL_ID = 100L;
    private static final LocalDate BIZ_DATE = LocalDate.of(2026, 12, 13);

    private MaterialBomMapper bomMapper;

    private MaterialBomItemMapper bomItemMapper;

    private MaterialBomSubstituteMapper bomSubstituteMapper;

    private MaterialInfoFiller materialInfoFiller;

    private MaterialBomEngineServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, MaterialBom.class);
        TableInfoHelper.initTableInfo(assistant, MaterialBomItem.class);
        TableInfoHelper.initTableInfo(assistant, MaterialBomSubstitute.class);
    }

    @BeforeEach
    void setUp()
    {
        bomMapper = mock(MaterialBomMapper.class);
        bomItemMapper = mock(MaterialBomItemMapper.class);
        bomSubstituteMapper = mock(MaterialBomSubstituteMapper.class);
        materialInfoFiller = mock(MaterialInfoFiller.class);
        service = new MaterialBomEngineServiceImpl();
        inject("bomMapper", bomMapper);
        inject("bomItemMapper", bomItemMapper);
        inject("bomSubstituteMapper", bomSubstituteMapper);
        inject("materialInfoFiller", materialInfoFiller);

        MaterialBom bom = new MaterialBom();
        bom.setId(BOM_ID);
        bom.setParentMaterialId(ROOT_MATERIAL_ID);
        bom.setBomType("1");
        bom.setBomStatus("2");
        bom.setIsDefault("1");
        bom.setBaseQty(BigDecimal.ONE);
        when(bomMapper.selectList(any())).thenReturn(List.of(bom));
        when(bomItemMapper.selectList(any())).thenReturn(List.of(
                item(91L, 300L, new BigDecimal("2")), item(92L, 400L, BigDecimal.ONE)));
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(
                ROOT_MATERIAL_ID, material(ROOT_MATERIAL_ID, "FG-100"),
                300L, material(300L, "M-300"),
                400L, material(400L, "M-400"),
                500L, material(500L, "M-500"),
                501L, material(501L, "M-501"),
                502L, material(502L, "M-502"),
                503L, material(503L, "M-503")));
        // HashMap：根节点 unitId 为 null，Map.of 不可变表 get(null) 会 NPE（生产实现返回可空 HashMap）
        when(materialInfoFiller.loadUnitNames(any()))
                .thenReturn(new java.util.HashMap<>(Map.of(200L, "件")));
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = MaterialBomEngineServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private MaterialBomItem item(Long id, Long childMaterialId, BigDecimal numerator)
    {
        MaterialBomItem item = new MaterialBomItem();
        item.setId(id);
        item.setBomId(BOM_ID);
        item.setLineNo(id.intValue());
        item.setChildMaterialId(childMaterialId);
        item.setUnitId(200L);
        item.setNumeratorQty(numerator);
        item.setDenominatorQty(BigDecimal.ONE);
        item.setScrapRate(BigDecimal.ZERO);
        item.setSupplyType("1");
        return item;
    }

    private Material material(Long id, String code)
    {
        Material material = new Material();
        material.setId(id);
        material.setMaterialCode(code);
        material.setMaterialName("品名" + id);
        material.setSpecModel("SPEC-" + id);
        return material;
    }

    private MaterialBomSubstitute sub(Long bomItemId, Long subMaterialId, String group,
                                      Integer priority, String ratio, Date effective, Date expire)
    {
        MaterialBomSubstitute sub = new MaterialBomSubstitute();
        sub.setBomItemId(bomItemId);
        sub.setSubMaterialId(subMaterialId);
        sub.setReplaceGroup(group);
        sub.setPriority(priority);
        sub.setReplaceRatio(ratio == null ? null : new BigDecimal(ratio));
        sub.setEffectiveDate(effective);
        sub.setExpireDate(expire);
        return sub;
    }

    private static Date date(LocalDate day)
    {
        return Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private MaterialBomTreeNodeVO child(MaterialBomTreeNodeVO root, Long bomItemId)
    {
        return root.getChildren().stream()
                .filter(n -> bomItemId.equals(n.getBomItemId()))
                .findFirst().orElseThrow();
    }

    @Test
    void substituteGroupsSortedByGroupThenPriorityWithMaterialInfo()
    {
        when(bomSubstituteMapper.selectList(any())).thenReturn(List.of(
                sub(91L, 502L, "A", 3, "1", null, null),
                sub(91L, 500L, "A", 2, "1", null, null),
                sub(91L, 501L, "A", 1, "1", null, null),
                sub(91L, 503L, "B", 1, "1", null, null)));

        MaterialBomTreeNodeVO root = service.expandBomTree(ROOT_MATERIAL_ID, "1", BigDecimal.ONE);
        List<MaterialBomSubstituteGroupVO> groups = child(root, 91L).getSubstituteGroups();

        assertNotNull(groups);
        assertEquals(2, groups.size());
        assertEquals("A", groups.get(0).getReplaceGroup());
        assertEquals("B", groups.get(1).getReplaceGroup());
        assertEquals(List.of(1, 2, 3), groups.get(0).getMembers().stream()
                .map(MaterialBomSubstitute::getPriority).toList());
        assertEquals("M-501", groups.get(0).getMembers().get(0).getSubMaterialCode());
        assertEquals("SPEC-501", groups.get(0).getMembers().get(0).getSubSpecModel());
        // 无替代料的行不产出附加结构，既有节点形状不变
        assertNull(child(root, 92L).getSubstituteGroups());
    }

    @Test
    void effectiveWindowFiltersClosedRangeDayGranularityAndNullUnbounded()
    {
        when(bomSubstituteMapper.selectList(any())).thenReturn(List.of(
                sub(91L, 500L, "A", 1, "1", date(BIZ_DATE), date(BIZ_DATE)),          // 两端恰为业务日 -> 保留
                sub(91L, 501L, "A", 2, "1", null, null),                              // 全空 -> 长期有效
                sub(91L, 502L, "A", 3, "1", null, date(BIZ_DATE)),                    // 今日起失效 -> 保留
                sub(91L, 503L, "A", 4, "1", date(BIZ_DATE), null),                    // 今日生效 -> 保留
                sub(91L, 500L, "B", 1, "1", date(BIZ_DATE.minusDays(2)), date(BIZ_DATE.minusDays(1))), // 已过期
                sub(91L, 501L, "B", 2, "1", date(BIZ_DATE.plusDays(1)), null)));      // 未生效

        MaterialBomTreeNodeVO root = service.expandBomTree(ROOT_MATERIAL_ID, "1", BigDecimal.ONE,
                Date.from(BIZ_DATE.atTime(10, 30).atZone(ZoneId.systemDefault()).toInstant()));  // 带时分秒，验证日粒度而非时刻比较
        List<MaterialBomSubstituteGroupVO> groups = child(root, 91L).getSubstituteGroups();

        assertEquals(1, groups.size());
        assertEquals("A", groups.get(0).getReplaceGroup());
        assertEquals(List.of(1, 2, 3, 4), groups.get(0).getMembers().stream()
                .map(MaterialBomSubstitute::getPriority).toList());
    }

    @Test
    void invalidRatioDroppedButAboveOneKept()
    {
        // 列语义「1 单位原物料 = N 单位替代料」：>1 合法（单位换算）；NULL/<=0 属脏数据过滤
        when(bomSubstituteMapper.selectList(any())).thenReturn(List.of(
                sub(91L, 500L, "A", 1, null, null, null),
                sub(91L, 501L, "A", 2, "0", null, null),
                sub(91L, 502L, "A", 3, "-1", null, null),
                sub(91L, 503L, "A", 4, "1.5", null, null)));

        MaterialBomTreeNodeVO root = service.expandBomTree(ROOT_MATERIAL_ID, "1", BigDecimal.ONE);
        List<MaterialBomSubstituteGroupVO> groups = child(root, 91L).getSubstituteGroups();

        assertEquals(1, groups.size());
        assertEquals(1, groups.get(0).getMembers().size());
        assertEquals(0, new BigDecimal("1.5").compareTo(groups.get(0).getMembers().get(0).getReplaceRatio()));
    }

    @Test
    void allInvalidMembersLeaveNoGroup()
    {
        when(bomSubstituteMapper.selectList(any())).thenReturn(List.of(
                sub(91L, 500L, "A", 1, "0", null, null),
                sub(91L, 501L, "A", 2, "1", date(BIZ_DATE.plusDays(1)), null)));

        MaterialBomTreeNodeVO root = service.expandBomTree(ROOT_MATERIAL_ID, "1", BigDecimal.ONE,
                date(BIZ_DATE));
        assertNull(child(root, 91L).getSubstituteGroups());
    }

    @Test
    void mainMaterialDemandUnchangedBySubstitutes()
    {
        // 基线：无替代料
        when(bomSubstituteMapper.selectList(any())).thenReturn(List.of());
        MaterialBomTreeNodeVO baseline = service.expandBomTree(ROOT_MATERIAL_ID, "1", new BigDecimal("3"));
        List<MaterialBomRequirementSummaryVO> baselineSummary =
                service.calculateGrossRequirements(ROOT_MATERIAL_ID, "1", new BigDecimal("3"));

        // 带替代料 + 虚拟件穿透结构不变（item 91 挂 4 条替代，含过期/非法）
        when(bomSubstituteMapper.selectList(any())).thenReturn(List.of(
                sub(91L, 500L, "A", 1, "0.5", null, null),
                sub(91L, 501L, "A", 2, "1", date(BIZ_DATE.minusDays(30)), date(BIZ_DATE.minusDays(1))),
                sub(91L, 502L, "B", 1, "1", null, null),
                sub(91L, 503L, "B", 2, "2", null, null)));
        MaterialBomTreeNodeVO withSub = service.expandBomTree(ROOT_MATERIAL_ID, "1", new BigDecimal("3"));
        List<MaterialBomRequirementSummaryVO> subSummary =
                service.calculateGrossRequirements(ROOT_MATERIAL_ID, "1", new BigDecimal("3"));

        assertEquals(2, withSub.getChildren().size());
        MaterialBomTreeNodeVO n91 = child(withSub, 91L);
        // 单层用量 = 2/1/1 × (1+0/100) = 2，毛需求 = 3 × 2 = 6
        assertEquals(0, new BigDecimal("2").compareTo(n91.getUnitUsagePerParent()));
        assertEquals(0, new BigDecimal("6").compareTo(n91.getTotalGrossQty()));
        assertEquals(2, n91.getSubstituteGroups().size());

        for (int i = 0; i < baselineSummary.size(); i++)
        {
            assertEquals(baselineSummary.get(i).getMaterialId(), subSummary.get(i).getMaterialId());
            assertEquals(0, baselineSummary.get(i).getGrossQty().compareTo(subSummary.get(i).getGrossQty()));
        }
        assertEquals(0, new BigDecimal("6").compareTo(summaryQty(baselineSummary, 300L)));
        assertEquals(0, new BigDecimal("3").compareTo(summaryQty(baselineSummary, 400L)));
    }

    private BigDecimal summaryQty(List<MaterialBomRequirementSummaryVO> summary, Long materialId)
    {
        return summary.stream().filter(s -> materialId.equals(s.getMaterialId()))
                .map(MaterialBomRequirementSummaryVO::getGrossQty).findFirst().orElseThrow();
    }

    @Test
    void substitutesLoadedInSingleBatchQuery()
    {
        List<MaterialBomSubstitute> subs = new ArrayList<>();
        subs.add(sub(91L, 500L, "A", 1, "1", null, null));
        subs.add(sub(92L, 501L, "A", 1, "1", null, null));
        when(bomSubstituteMapper.selectList(any())).thenReturn(subs);

        service.expandBomTree(ROOT_MATERIAL_ID, "1", BigDecimal.ONE);

        verify(bomSubstituteMapper, times(1)).selectList(any());
        // 物料字典也仅两次批量装载：树节点一次 + 替代料一次
        verify(materialInfoFiller, times(2)).loadMaterials(any());
        assertTrue(true);
    }
}
