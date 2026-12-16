package com.bory.mes.production.service.mrp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.inventory.domain.vo.MaterialHeldQty;
import com.bory.inventory.service.IInventoryAllocationService;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.mes.production.domain.MrpSupply;
import com.bory.mes.production.domain.vo.MrpSupplySumVO;
import com.bory.mes.production.mapper.MrpSourceMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * MRP 供应池收集器（无状态，每次调用按物料集合批量加载）
 * <p>
 * 六类供应：
 * <ul>
 * <li>STOCK：inv_balance 中 AVAILABLE 状态的 available_qty 合计（已扣下达预占）；</li>
 * <li>RESERVATION：未结案工单有效预占（reserved − fulfilled，经库存分配服务按开放工单
 * 集合汇总）。available_qty 已扣过预占，这里必须把预占作为独立供应补回，否则工单需求会
 * 被重复建议（阶段二/三两次踩坑）；</li>
 * <li>PO：已生效、未完成、未收完，且到货日落在 90 天窗口内（没有到货日视为有效）；</li>
 * <li>SUGGESTION：OPEN ∪ 已转采购申请且申请未删，重跑不重复建议；</li>
 * <li>PRODUCTION_SUGGESTION：OPEN 生产建议（已承诺未建单），重跑不重复建议制造件；</li>
 * <li>MRP_ORDER：MRP 下推工单的剩余产出（plan − completed），建单后接管建议供应，
 * 完工入库后归零改由库存接手，三者不重叠。</li>
 * </ul>
 * 只对本次需求涉及的物料查询，物料集合分批 IN（每批 500），不做全表供应快照。
 * 数量为 0 的来源不落快照行，避免 mrp_supply 虚胖。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Component
public class MrpSupplyCollector
{
    /** 在途采购到货时间窗（天）：库里 2015 年起的历史未关单不能当供应 */
    public static final int PO_WINDOW_DAYS = 90;

    /** IN 查询每批物料数 */
    private static final int IN_BATCH = 500;

    public static final String TYPE_STOCK = "STOCK";

    public static final String TYPE_RESERVATION = "RESERVATION";

    public static final String TYPE_PO = "PO";

    public static final String TYPE_SUGGESTION = "SUGGESTION";

    public static final String TYPE_PRODUCTION_SUGGESTION = "PRODUCTION_SUGGESTION";

    public static final String TYPE_MRP_ORDER = "MRP_ORDER";

    /** 预占来源单据类型：生产工单（与 ProductionOrderServiceImpl.SOURCE_DOC_TYPE 一致） */
    private static final String SOURCE_DOC_PRODUCTION_ORDER = "PRODUCTION_ORDER";

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(6);

    @Autowired
    private IInventoryPostingService postingService;

    @Autowired
    private IInventoryAllocationService allocationService;

    @Autowired
    private ProductionOrderMapper moMapper;

    @Autowired
    private MrpSourceMapper sourceMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    /**
     * 按物料加载供应池，并把非零供应行追加到快照列表。
     *
     * @return 物料ID -> 供应池行（含剩余量状态）
     */
    public Map<Long, List<MrpSupplyState>> load(Collection<Long> materialIds, Long planRunId,
            String operator, List<MrpSupply> snapshotRows)
    {
        Map<Long, List<MrpSupplyState>> pools = new LinkedHashMap<>();
        List<Long> ids = materialIds == null ? List.of()
                : materialIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty())
        {
            return pools;
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(ids);
        Map<Long, BigDecimal> lockedQty = toQtyMap(allocationService.sumHeldBySourceDocIds(
                SOURCE_DOC_PRODUCTION_ORDER, moMapper.selectOpenOrderIds()));

        for (Long materialId : ids)
        {
            BigDecimal stock = scale6(postingService.sumAvailable(materialId, null));
            if (stock.signum() > 0)
            {
                add(pools, snapshotRows, build(planRunId, operator, TYPE_STOCK, materialId, materials,
                        stock, null, null));
            }
            BigDecimal locked = lockedQty.getOrDefault(materialId, ZERO);
            if (locked.signum() > 0)
            {
                add(pools, snapshotRows, build(planRunId, operator, TYPE_RESERVATION, materialId, materials,
                        locked, null, "工单有效预占"));
            }
        }

        for (List<Long> batch : partition(ids))
        {
            for (MrpSupplySumVO sum : sourceMapper.selectPoInTransit(batch, PO_WINDOW_DAYS))
            {
                BigDecimal qty = scale6(sum.getQty());
                if (qty.signum() > 0)
                {
                    add(pools, snapshotRows, build(planRunId, operator, TYPE_PO, sum.getMaterialId(), materials,
                            qty, sum.getAvailableDate(), "在途采购 " + nvlCount(sum.getSourceCount()) + " 行"));
                }
            }
            for (MrpSupplySumVO sum : sourceMapper.selectClaimedSuggestions(batch))
            {
                BigDecimal qty = scale6(sum.getQty());
                if (qty.signum() > 0)
                {
                    add(pools, snapshotRows, build(planRunId, operator, TYPE_SUGGESTION,
                            sum.getMaterialId(), materials, qty, sum.getAvailableDate(),
                            "已占用建议 " + nvlCount(sum.getSourceCount()) + " 条"));
                }
            }
            for (MrpSupplySumVO sum : sourceMapper.selectOpenProductionSuggestions(batch))
            {
                BigDecimal qty = scale6(sum.getQty());
                if (qty.signum() > 0)
                {
                    add(pools, snapshotRows, build(planRunId, operator, TYPE_PRODUCTION_SUGGESTION,
                            sum.getMaterialId(), materials, qty, sum.getAvailableDate(),
                            "未下推生产建议 " + nvlCount(sum.getSourceCount()) + " 条"));
                }
            }
            for (MrpSupplySumVO sum : sourceMapper.selectMrpWorkOrderSupply(batch))
            {
                BigDecimal qty = scale6(sum.getQty());
                if (qty.signum() > 0)
                {
                    add(pools, snapshotRows, build(planRunId, operator, TYPE_MRP_ORDER,
                            sum.getMaterialId(), materials, qty, sum.getAvailableDate(),
                            "MRP下推工单未完工产出 " + nvlCount(sum.getSourceCount()) + " 张"));
                }
            }
        }
        return pools;
    }

    private void add(Map<Long, List<MrpSupplyState>> pools, List<MrpSupply> snapshotRows, MrpSupply supply)
    {
        snapshotRows.add(supply);
        pools.computeIfAbsent(supply.getMaterialId(), key -> new ArrayList<>())
                .add(new MrpSupplyState(supply));
    }

    private MrpSupply build(Long planRunId, String operator, String type, Long materialId,
            Map<Long, Material> materials, BigDecimal qty, LocalDate availableDate, String sourceNo)
    {
        Material material = materials.get(materialId);
        MrpSupply supply = new MrpSupply();
        supply.setId(IdWorker.getId());
        supply.setPlanRunId(planRunId);
        supply.setSupplyType(type);
        supply.setMaterialId(materialId);
        if (material != null)
        {
            supply.setMaterialCode(material.getMaterialCode());
            supply.setMaterialName(material.getMaterialName());
        }
        supply.setQty(qty);
        supply.setAvailableDate(availableDate);
        supply.setSourceNo(sourceNo);
        supply.setCreateBy(operator);
        supply.setUpdateBy(operator);
        return supply;
    }

    private Map<Long, BigDecimal> toQtyMap(List<MaterialHeldQty> sums)
    {
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        if (sums == null)
        {
            return result;
        }
        for (MaterialHeldQty sum : sums)
        {
            if (sum != null && sum.getMaterialId() != null)
            {
                result.put(sum.getMaterialId(), scale6(sum.getQty()));
            }
        }
        return result;
    }

    private List<List<Long>> partition(List<Long> ids)
    {
        List<List<Long>> batches = new ArrayList<>();
        for (int i = 0; i < ids.size(); i += IN_BATCH)
        {
            batches.add(ids.subList(i, Math.min(i + IN_BATCH, ids.size())));
        }
        return batches;
    }

    private static String nvlCount(Integer count)
    {
        return count == null ? "0" : String.valueOf(count);
    }

    private static BigDecimal scale6(BigDecimal value)
    {
        return value == null ? ZERO : value.setScale(6, java.math.RoundingMode.HALF_UP);
    }
}
