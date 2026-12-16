package com.bory.mes.production.service.mrp;

import java.util.ArrayList;
import java.util.List;

import com.bory.mes.production.domain.MrpAllocation;
import com.bory.mes.production.domain.MrpProductionSuggestion;
import com.bory.mes.production.domain.MrpRequirement;
import com.bory.mes.production.domain.MrpShortage;
import com.bory.mes.production.domain.MrpSupply;

/**
 * 需求展开结果：一次运算产出的四类快照行 + 制造件生产建议 + 由缺口聚合出的建议输入。
 *
 * @author bory
 * @date 2026-12-01
 */
public class MrpExpansionResult
{
    private final List<MrpRequirement> requirements = new ArrayList<>();

    private final List<MrpSupply> supplies = new ArrayList<>();

    private final List<MrpAllocation> allocations = new ArrayList<>();

    private final List<MrpShortage> shortages = new ArrayList<>();

    private final List<MrpProductionSuggestion> productionSuggestions = new ArrayList<>();

    public List<MrpRequirement> getRequirements() { return requirements; }

    public List<MrpSupply> getSupplies() { return supplies; }

    public List<MrpAllocation> getAllocations() { return allocations; }

    public List<MrpShortage> getShortages() { return shortages; }

    public List<MrpProductionSuggestion> getProductionSuggestions() { return productionSuggestions; }
}
