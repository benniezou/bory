package com.bory.production.service.mrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.production.domain.MrpRequirement;
import com.bory.production.domain.MrpSupply;
import com.bory.production.domain.vo.MrpBomItemRowVO;
import com.bory.production.domain.vo.MrpRequirementVO;
import com.bory.production.domain.vo.MrpSupplySumVO;
import com.bory.production.mapper.MrpSourceMapper;
import com.bory.system.service.IBusinessCodeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 需求展开器单测：多级展开与单耗、虚拟件穿透、客供料、无 BOM 回退、环与深度截断。
 * <p>
 * BOM 查询 / 供应收集 / 物料信息三个协作组件用匿名子类替身注入，
 * 不依赖 Spring 容器与数据库。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
class MrpDemandExpanderTest
{
    private static final long MO_ID = 9001L;

    @Test
    @DisplayName("逐层展开：制造件库存抵扣后再下推，子件毛需求=父净需求×单耗")
    void expandsLayersAndAllocatesStock() throws Exception
    {
        MrpDemandExpander expander = expander(
                Map.of(1L, List.of(bomItem(1L, 2L, "1", "1", "0", "1")),
                        2L, List.of(bomItem(2L, 3L, "3", "2", "0", "1"))),
                Map.of(2L, List.of(supplyState(201L, 2L, "4"))));

        MrpExpansionResult result = expander.expand(List.of(top(1L, "10")), 77L, "tester");

        assertEquals(3, result.getRequirements().size());
        MrpRequirement a = findFirst(result, 1L);
        MrpRequirement b = findFirst(result, 2L);
        MrpRequirement c = findFirst(result, 3L);
        assertEquals(MrpDemandExpander.STATE_EXPANDED, a.getBomState());
        assertEquals(Integer.valueOf(1), b.getMaterialLevel());
        assertEquals(a.getId(), b.getParentId());
        assertEquals(Integer.valueOf(2), c.getMaterialLevel());
        assertEquals(b.getId(), c.getParentId());
        assertEquals(MrpDemandExpander.SUPPLY_MAKE, b.getSupplyType());
        assertEquals(MrpDemandExpander.SUPPLY_BUY, c.getSupplyType());
        assertEquals(0, b.getAllocatedQty().compareTo(new BigDecimal("4")));
        assertEquals(0, b.getNetQty().compareTo(new BigDecimal("6")));
        // C = B 净需求 6 × (3 / 2) = 9
        assertEquals(0, c.getGrossQty().compareTo(new BigDecimal("9")));
        assertEquals(1, result.getAllocations().size());
        assertEquals(b.getId(), result.getAllocations().get(0).getRequirementId());
        assertEquals(1, result.getShortages().size());
        assertEquals(Long.valueOf(3L), result.getShortages().get(0).getMaterialId());
    }

    @Test
    @DisplayName("虚拟件穿透：不参与分配，净需求全额传给子件")
    void phantomPassesThroughWithoutAllocation() throws Exception
    {
        MrpDemandExpander expander = expander(
                Map.of(1L, List.of(bomItem(1L, 2L, "1", "1", "0", "3")),
                        2L, List.of(bomItem(2L, 3L, "2", "1", "0", "1"))),
                Map.of(2L, List.of(supplyState(201L, 2L, "5"))));

        MrpExpansionResult result = expander.expand(List.of(top(1L, "10")), 78L, "tester");

        MrpRequirement phantom = findFirst(result, 2L);
        assertEquals(MrpDemandExpander.SUPPLY_PHANTOM, phantom.getSupplyType());
        assertEquals(0, phantom.getAllocatedQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, phantom.getNetQty().compareTo(new BigDecimal("10")));
        assertTrue(result.getAllocations().isEmpty());
        // 穿透后 C = 10 × 2 = 20
        assertEquals(0, findFirst(result, 3L).getGrossQty().compareTo(new BigDecimal("20")));
        assertEquals(1, result.getShortages().size());
        assertEquals(Long.valueOf(3L), result.getShortages().get(0).getMaterialId());
    }

    @Test
    @DisplayName("客供料：不分配、不展开、不产生缺口")
    void customerSuppliedChildIsSkipped() throws Exception
    {
        MrpDemandExpander expander = expander(
                Map.of(1L, List.of(bomItem(1L, 2L, "1", "1", "0", "4"))), Map.of());

        MrpExpansionResult result = expander.expand(List.of(top(1L, "10")), 79L, "tester");

        assertEquals(2, result.getRequirements().size());
        MrpRequirement supplied = findFirst(result, 2L);
        assertEquals(MrpDemandExpander.SUPPLY_CUSTOMER, supplied.getSupplyType());
        assertEquals(MrpDemandExpander.STATE_CUSTOMER, supplied.getBomState());
        assertEquals(0, supplied.getNetQty().compareTo(new BigDecimal("10")));
        assertTrue(result.getShortages().isEmpty());
        assertTrue(result.getAllocations().isEmpty());
    }

    @Test
    @DisplayName("无 BOM 的物料回退为采购叶子并产生缺口")
    void noBomFallsBackToBuyLeaf() throws Exception
    {
        MrpDemandExpander expander = expander(Map.of(), Map.of());

        MrpExpansionResult result = expander.expand(List.of(top(1L, "7")), 80L, "tester");

        assertEquals(1, result.getRequirements().size());
        MrpRequirement row = result.getRequirements().get(0);
        assertEquals(MrpDemandExpander.SUPPLY_BUY, row.getSupplyType());
        assertEquals(MrpDemandExpander.STATE_LEAF, row.getBomState());
        assertEquals(1, result.getShortages().size());
        assertEquals(0, result.getShortages().get(0).getShortageQty().compareTo(new BigDecimal("7")));
    }

    @Test
    @DisplayName("BOM 环：子件标记 CYCLE_CUT，保留缺口且不再展开")
    void cycleChildBecomesShortage() throws Exception
    {
        MrpDemandExpander expander = expander(
                Map.of(1L, List.of(bomItem(1L, 2L, "1", "1", "0", "1")),
                        2L, List.of(bomItem(2L, 1L, "1", "1", "0", "1"))),
                Map.of());

        MrpExpansionResult result = expander.expand(List.of(top(1L, "10")), 81L, "tester");

        assertEquals(3, result.getRequirements().size());
        MrpRequirement cut = findLast(result, 1L);
        assertEquals(Integer.valueOf(2), cut.getMaterialLevel());
        assertEquals(MrpDemandExpander.STATE_CYCLE_CUT, cut.getBomState());
        assertEquals(MrpDemandExpander.SUPPLY_BUY, cut.getSupplyType());
        assertEquals(1, result.getShortages().size());
        assertEquals(MrpDemandExpander.STATE_CYCLE_CUT, result.getShortages().get(0).getBomState());
        assertEquals(cut.getId(), result.getShortages().get(0).getRequirementId());
    }

    @Test
    @DisplayName("超过 8 层：第 8 层标记 DEPTH_CUT 并按采购叶子留缺口")
    void deepChainStopsAtMaxLevel() throws Exception
    {
        Map<Long, List<MrpBomItemRowVO>> boms = new LinkedHashMap<>();
        for (long parent = 1L; parent <= 9L; parent++)
        {
            boms.put(parent, List.of(bomItem(parent, parent + 1L, "1", "1", "0", "1")));
        }
        MrpDemandExpander expander = expander(boms, Map.of());

        MrpExpansionResult result = expander.expand(List.of(top(1L, "1")), 82L, "tester");

        assertEquals(MrpDemandExpander.MAX_LEVEL + 1, result.getRequirements().size());
        MrpRequirement bottom = findFirst(result, 9L);
        assertEquals(Integer.valueOf(MrpDemandExpander.MAX_LEVEL), bottom.getMaterialLevel());
        assertEquals(MrpDemandExpander.STATE_DEPTH_CUT, bottom.getBomState());
        assertEquals(1, result.getShortages().size());
        assertEquals(Long.valueOf(9L), result.getShortages().get(0).getMaterialId());
    }

    @Test
    @DisplayName("顶层无有效毛需求时不产生任何快照行")
    void emptyTopDemandProducesNothing() throws Exception
    {
        MrpDemandExpander expander = expander(Map.of(), Map.of());

        MrpExpansionResult result = expander.expand(List.of(top(1L, "0")), 83L, "tester");

        assertTrue(result.getRequirements().isEmpty());
        assertTrue(result.getShortages().isEmpty());
        assertTrue(result.getAllocations().isEmpty());
    }

    private static MrpDemandExpander expander(Map<Long, List<MrpBomItemRowVO>> boms,
            Map<Long, List<MrpSupplyState>> pools) throws Exception
    {
        MrpDemandExpander expander = new MrpDemandExpander();
        inject(expander, "sourceMapper", sourceMapper(boms));
        inject(expander, "supplyCollector", collector(pools));
        inject(expander, "materialInfoFiller", materialFiller());
        inject(expander, "businessCodeService", (IBusinessCodeService) ruleCode -> "MPS-TEST-00001");
        return expander;
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static MrpSourceMapper sourceMapper(Map<Long, List<MrpBomItemRowVO>> boms)
    {
        return new MrpSourceMapper()
        {
            @Override
            public List<MrpBomItemRowVO> selectDefaultBomItemsByParents(List<Long> parentIds)
            {
                List<MrpBomItemRowVO> rows = new ArrayList<>();
                for (Long parentId : parentIds)
                {
                    rows.addAll(boms.getOrDefault(parentId, List.of()));
                }
                return rows;
            }

            @Override
            public List<MrpSupplySumVO> selectPoInTransit(List<Long> materialIds, int windowDays)
            {
                return List.of();
            }

            @Override
            public List<MrpSupplySumVO> selectClaimedSuggestions(List<Long> materialIds)
            {
                return List.of();
            }

            @Override
            public List<MrpSupplySumVO> selectOpenProductionSuggestions(List<Long> materialIds)
            {
                return List.of();
            }

            @Override
            public List<MrpSupplySumVO> selectMrpWorkOrderSupply(List<Long> materialIds)
            {
                return List.of();
            }
        };
    }

    private static MrpSupplyCollector collector(Map<Long, List<MrpSupplyState>> pools)
    {
        return new MrpSupplyCollector()
        {
            @Override
            public Map<Long, List<MrpSupplyState>> load(Collection<Long> materialIds, Long planRunId,
                    String operator, List<MrpSupply> snapshotRows)
            {
                Map<Long, List<MrpSupplyState>> loaded = new LinkedHashMap<>();
                for (Long materialId : materialIds)
                {
                    List<MrpSupplyState> states = pools.get(materialId);
                    if (states != null && !states.isEmpty())
                    {
                        loaded.put(materialId, states);
                        for (MrpSupplyState state : states)
                        {
                            snapshotRows.add(state.getSupply());
                        }
                    }
                }
                return loaded;
            }
        };
    }

    private static MaterialInfoFiller materialFiller()
    {
        return new MaterialInfoFiller()
        {
            @Override
            public Map<Long, Material> loadMaterials(Collection<Long> ids)
            {
                return Map.of();
            }
        };
    }

    private static MrpRequirementVO top(long materialId, String gross)
    {
        MrpRequirementVO vo = new MrpRequirementVO();
        vo.setMoId(MO_ID);
        vo.setMoNo("MO-SMOKE-1");
        vo.setMaterialId(materialId);
        vo.setMaterialCode("M-" + materialId);
        vo.setMaterialName("物料" + materialId);
        vo.setGrossReqQty(new BigDecimal(gross));
        vo.setRequiredDate(LocalDate.of(2026, 12, 10));
        return vo;
    }

    private static MrpBomItemRowVO bomItem(long parentId, long childId, String numerator,
            String denominator, String scrapRate, String supplyType)
    {
        MrpBomItemRowVO item = new MrpBomItemRowVO();
        item.setBomId(parentId * 1000 + childId);
        item.setParentMaterialId(parentId);
        item.setChildMaterialId(childId);
        item.setBaseQty(BigDecimal.ONE);
        item.setNumeratorQty(new BigDecimal(numerator));
        item.setDenominatorQty(new BigDecimal(denominator));
        item.setScrapRate(new BigDecimal(scrapRate));
        item.setSupplyType(supplyType);
        return item;
    }

    private static MrpSupplyState supplyState(long supplyId, long materialId, String qty)
    {
        MrpSupply supply = new MrpSupply();
        supply.setId(supplyId);
        supply.setMaterialId(materialId);
        supply.setQty(new BigDecimal(qty));
        return new MrpSupplyState(supply);
    }

    private static MrpRequirement findFirst(MrpExpansionResult result, long materialId)
    {
        return result.getRequirements().stream()
                .filter(row -> Long.valueOf(materialId).equals(row.getMaterialId()))
                .findFirst().orElseThrow();
    }

    private static MrpRequirement findLast(MrpExpansionResult result, long materialId)
    {
        List<MrpRequirement> matches = result.getRequirements().stream()
                .filter(row -> Long.valueOf(materialId).equals(row.getMaterialId())).toList();
        assertNotNull(matches);
        return matches.get(matches.size() - 1);
    }
}
