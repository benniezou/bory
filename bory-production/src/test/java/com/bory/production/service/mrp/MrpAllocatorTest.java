package com.bory.production.service.mrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.bory.production.domain.MrpAllocation;
import com.bory.production.domain.MrpRequirement;
import com.bory.production.domain.MrpSupply;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 分配器单测：日期排序、部分分配、无供应、空日期排序。
 *
 * @author bory
 * @date 2026-12-01
 */
class MrpAllocatorTest
{
    @Test
    @DisplayName("需求按日期升序消耗供应，供应按可用日期升序")
    void allocatesEarlierDemandFirst()
    {
        MrpRequirement late = demand(1L, 10L, "6", LocalDate.of(2026, 2, 1));
        MrpRequirement early = demand(2L, 10L, "6", LocalDate.of(2026, 1, 1));

        List<MrpAllocation> allocations = MrpAllocator.allocate(99L, List.of(late, early),
                List.of(state(101L, 10L, "5", LocalDate.of(2026, 1, 20)), state(102L, 10L, "5", null)));

        assertEquals(0, early.getAllocatedQty().compareTo(new BigDecimal("6")));
        assertEquals(0, early.getNetQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, late.getAllocatedQty().compareTo(new BigDecimal("4")));
        assertEquals(0, late.getNetQty().compareTo(new BigDecimal("2")));
        // 早需求先吃空日期（立即可用）5 + 晚到货 1，晚需求只拿到剩余 4
        assertEquals(3, allocations.size());
        assertTrue(allocations.stream().anyMatch(a -> a.getRequirementId().equals(2L)
                && a.getSupplyId().equals(102L) && a.getQty().compareTo(new BigDecimal("5")) == 0));
        assertEquals(0, allocations.get(0).getPlanRunId().compareTo(99L));
    }

    @Test
    @DisplayName("供应不足时部分分配，净需求保留差额")
    void keepsShortageWhenSupplyInsufficient()
    {
        MrpRequirement demand = demand(1L, 10L, "10", LocalDate.of(2026, 1, 1));

        List<MrpAllocation> allocations = MrpAllocator.allocate(99L, List.of(demand),
                List.of(state(101L, 10L, "4", null)));

        assertEquals(1, allocations.size());
        assertEquals(0, allocations.get(0).getQty().compareTo(new BigDecimal("4")));
        assertEquals(0, demand.getAllocatedQty().compareTo(new BigDecimal("4")));
        assertEquals(0, demand.getNetQty().compareTo(new BigDecimal("6")));
    }

    @Test
    @DisplayName("没有供应时净需求等于毛需求，不产生分配行")
    void keepsFullNetWithoutSupply()
    {
        MrpRequirement demand = demand(1L, 10L, "8", LocalDate.of(2026, 1, 1));

        List<MrpAllocation> allocations = MrpAllocator.allocate(99L, List.of(demand), List.of());

        assertTrue(allocations.isEmpty());
        assertEquals(0, demand.getAllocatedQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, demand.getNetQty().compareTo(new BigDecimal("8")));
    }

    @Test
    @DisplayName("数量为 0 的供应行不参与分配")
    void ignoresZeroSupply()
    {
        MrpRequirement demand = demand(1L, 10L, "3", LocalDate.of(2026, 1, 1));

        List<MrpAllocation> allocations = MrpAllocator.allocate(99L, List.of(demand),
                List.of(state(101L, 10L, "0", null)));

        assertTrue(allocations.isEmpty());
        assertEquals(0, demand.getNetQty().compareTo(new BigDecimal("3")));
    }

    @Test
    @DisplayName("需求日期为空的行排最后，先满足有期限的需求")
    void sortsNullRequiredDateLast()
    {
        MrpRequirement noDate = demand(1L, 10L, "5", null);
        MrpRequirement dated = demand(2L, 10L, "5", LocalDate.of(2026, 1, 1));

        List<MrpAllocation> allocations = MrpAllocator.allocate(99L, List.of(noDate, dated),
                List.of(state(101L, 10L, "5", null)));

        assertEquals(1, allocations.size());
        assertEquals(0, dated.getNetQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, noDate.getNetQty().compareTo(new BigDecimal("5")));
    }

    private static MrpRequirement demand(long requirementId, long materialId, String gross,
            LocalDate requiredDate)
    {
        MrpRequirement row = new MrpRequirement();
        row.setId(requirementId);
        row.setMaterialId(materialId);
        row.setGrossQty(new BigDecimal(gross));
        row.setRequiredDate(requiredDate);
        return row;
    }

    private static MrpSupplyState state(long supplyId, long materialId, String qty,
            LocalDate availableDate)
    {
        MrpSupply supply = new MrpSupply();
        supply.setId(supplyId);
        supply.setMaterialId(materialId);
        supply.setQty(new BigDecimal(qty));
        supply.setAvailableDate(availableDate);
        return new MrpSupplyState(supply);
    }
}
