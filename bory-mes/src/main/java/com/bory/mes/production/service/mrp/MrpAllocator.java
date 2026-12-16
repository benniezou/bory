package com.bory.mes.production.service.mrp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.mes.production.domain.MrpAllocation;
import com.bory.mes.production.domain.MrpRequirement;

/**
 * MRP 分配器（纯内存，无 Spring 依赖，可直接单测）
 * <p>
 * 需求按需求日期升序、供应按可用日期升序贪心消耗：库存/预占没有可用日期视为
 * 立即可用（排最前），在途采购按最早到货日排，已占用建议按最早需求日排。
 * 需求日期为空的行视为最晚（先把有期限的需求满足掉）。
 * 分配结果回填到需求行的 allocatedQty / netQty，并按行产出 mrp_allocation。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public final class MrpAllocator
{
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(6);

    private MrpAllocator()
    {
    }

    /**
     * 对同一物料的需求行分配供应池，返回分配明细；需求行会被回填已分配量与净需求。
     */
    public static List<MrpAllocation> allocate(Long planRunId, List<MrpRequirement> demands,
            Collection<MrpSupplyState> supplies)
    {
        List<MrpAllocation> allocations = new ArrayList<>();
        if (demands == null || demands.isEmpty())
        {
            return allocations;
        }
        List<MrpRequirement> ordered = new ArrayList<>(demands);
        ordered.sort(Comparator.comparing(
                d -> d.getRequiredDate() == null ? LocalDate.MAX : d.getRequiredDate()));

        List<MrpSupplyState> lanes = new ArrayList<>();
        if (supplies != null)
        {
            for (MrpSupplyState state : supplies)
            {
                if (state != null && state.getRemaining() != null && state.getRemaining().signum() > 0)
                {
                    lanes.add(state);
                }
            }
        }
        lanes.sort(Comparator.comparing(state -> {
            LocalDate date = state.getSupply().getAvailableDate();
            return date == null ? LocalDate.MIN : date;
        }));

        for (MrpRequirement demand : ordered)
        {
            BigDecimal gross = nvl(demand.getGrossQty());
            BigDecimal need = gross;
            BigDecimal allocated = ZERO;
            for (MrpSupplyState lane : lanes)
            {
                if (need.signum() <= 0)
                {
                    break;
                }
                BigDecimal remaining = lane.getRemaining();
                if (remaining.signum() <= 0)
                {
                    continue;
                }
                BigDecimal take = need.min(remaining);
                MrpAllocation allocation = new MrpAllocation();
                allocation.setId(IdWorker.getId());
                allocation.setPlanRunId(planRunId);
                allocation.setRequirementId(demand.getId());
                allocation.setSupplyId(lane.getSupply().getId());
                allocation.setMaterialId(demand.getMaterialId());
                allocation.setQty(take);
                allocations.add(allocation);
                lane.setRemaining(remaining.subtract(take));
                allocated = allocated.add(take);
                need = need.subtract(take);
            }
            demand.setAllocatedQty(allocated);
            demand.setNetQty(gross.subtract(allocated).max(ZERO));
        }
        return allocations;
    }

    private static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? ZERO : value;
    }
}
