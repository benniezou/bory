package com.bory.pmc.service.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.bory.inventory.service.IInventoryAllocationService;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.pmc.domain.vo.PmcSupplySumVO;
import com.bory.pmc.mapper.PmcSupplySourceMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.service.mrp.MrpSupplyCollector;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * PMC 供应池装载器：按物料集合一次性把五类来源读成 {@link PmcSupplyPool}。
 * <p>
 * 与 MRP 供应池（{@code MrpSupplyCollector}）的口径差异都在
 * {@link PmcSupplySourceMapper} 的类注释里逐条说明，本类只负责装载与排序，
 * 时间窗常量直接复用 MRP 的 {@code PO_WINDOW_DAYS}，避免两处各写一个 90 天。
 * </p>
 * <p>
 * 库存与工单预占按「现货层」装载（到货日为 null，随时可用）：available_qty 已扣过预占，
 * 把预占补回成独立供应层，才能既体现「已下达工单把料锁住了」，又让齐套模拟在多工单之间
 * 按优先级正确竞争——这与 MRP 补回预占的理由相同。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Component
public class PmcSupplyPoolBuilder
{
    /** 供应来源：库存可用量 */
    public static final String TYPE_STOCK = "STOCK";

    /** 供应来源：未结案工单已锁定未领量 */
    public static final String TYPE_RESERVATION = "RESERVATION";

    /** 供应来源：在途采购 */
    public static final String TYPE_PO = "PO";

    /** 供应来源：委外在途 */
    public static final String TYPE_OS = "OS";

    /** 供应来源：未结案工单剩余产出 */
    public static final String TYPE_WORK_ORDER = "WORK_ORDER";

    /** 供应来源：其它已审核 MPS 计划的承诺产量 */
    public static final String TYPE_MPS = "MPS";

    /** IN 查询每批物料数（与 MRP 同值） */
    private static final int IN_BATCH = 500;

    /** 预占来源单据类型：生产工单（与 MRP 供应池口径一致） */
    private static final String SOURCE_DOC_PRODUCTION_ORDER = "PRODUCTION_ORDER";

    @Autowired
    private IInventoryPostingService postingService;

    @Autowired
    private IInventoryAllocationService allocationService;

    @Autowired
    private ProductionOrderMapper moMapper;

    @Autowired
    private PmcSupplySourceMapper supplySourceMapper;

    /**
     * 装载供应池。
     *
     * @param materialIds   本次运算涉及的物料集合（内部去空去重、分批 IN）
     * @param excludePlanId 本轮 MPS 计划ID，用于排除自身已占量；齐套模拟等非 MPS 场景传 null
     */
    public PmcSupplyPool load(Collection<Long> materialIds, Long excludePlanId)
    {
        Map<Long, List<PmcSupplyPool.Layer>> layers = new LinkedHashMap<>();
        List<Long> ids = materialIds == null ? List.of()
                : materialIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty())
        {
            return new PmcSupplyPool(layers);
        }
        Map<Long, BigDecimal> lockedQty = loadLockedQty(ids);
        for (Long materialId : ids)
        {
            BigDecimal stock = scale6(postingService.sumAvailable(materialId, null));
            if (stock.signum() > 0)
            {
                add(layers, materialId, TYPE_STOCK, "库存可用量", null, stock);
            }
            BigDecimal locked = lockedQty.getOrDefault(materialId, BigDecimal.ZERO);
            if (locked.signum() > 0)
            {
                add(layers, materialId, TYPE_RESERVATION, "工单已锁定预占", null, locked);
            }
        }
        for (List<Long> batch : partition(ids))
        {
            collect(layers, supplySourceMapper.selectPoInTransit(batch, MrpSupplyCollector.PO_WINDOW_DAYS),
                    TYPE_PO, "在途采购");
            collect(layers, supplySourceMapper.selectOsInTransit(batch, MrpSupplyCollector.PO_WINDOW_DAYS),
                    TYPE_OS, "委外在途");
            collect(layers, supplySourceMapper.selectWorkOrderOutput(batch), TYPE_WORK_ORDER, "在制工单产出");
            collect(layers, supplySourceMapper.selectMpsCommittedQty(batch, excludePlanId), TYPE_MPS, "已占 MPS 量");
        }
        // 现货（到货日为 null）排最前，其后按到货日升序：扣减顺序即供应可信顺序
        layers.values().forEach(list -> list.sort(Comparator.comparing(
                PmcSupplyPool.Layer::getAvailableDate,
                Comparator.nullsFirst(Comparator.naturalOrder()))));
        return new PmcSupplyPool(layers);
    }

    /** 已锁定预占只在需要的物料上取值：全表汇总一次再按物料筛，避免逐物料查询 */
    private Map<Long, BigDecimal> loadLockedQty(List<Long> ids)
    {
        Map<Long, BigDecimal> all = new LinkedHashMap<>();
        allocationService.sumHeldBySourceDocIds(SOURCE_DOC_PRODUCTION_ORDER, moMapper.selectOpenOrderIds())
                .forEach(row -> all.put(row.getMaterialId(), scale6(row.getQty())));
        Map<Long, BigDecimal> picked = new LinkedHashMap<>();
        for (Long id : ids)
        {
            BigDecimal qty = all.get(id);
            if (qty != null && qty.signum() > 0)
            {
                picked.put(id, qty);
            }
        }
        return picked;
    }

    private void collect(Map<Long, List<PmcSupplyPool.Layer>> layers, List<PmcSupplySumVO> rows,
            String sourceType, String label)
    {
        if (rows == null)
        {
            return;
        }
        for (PmcSupplySumVO row : rows)
        {
            BigDecimal qty = scale6(row.getQty());
            if (row.getMaterialId() == null || qty.signum() <= 0)
            {
                continue;
            }
            int sourceCount = row.getSourceCount() == null ? 0 : row.getSourceCount();
            add(layers, row.getMaterialId(), sourceType, label + " " + sourceCount + " 行",
                    row.getAvailableDate(), qty);
        }
    }

    private void add(Map<Long, List<PmcSupplyPool.Layer>> layers, Long materialId, String sourceType,
            String sourceDesc, LocalDate availableDate, BigDecimal qty)
    {
        layers.computeIfAbsent(materialId, k -> new ArrayList<>())
                .add(new PmcSupplyPool.Layer(sourceType, sourceDesc, availableDate, qty));
    }

    private static List<List<Long>> partition(List<Long> ids)
    {
        List<List<Long>> batches = new ArrayList<>();
        for (int i = 0; i < ids.size(); i += IN_BATCH)
        {
            batches.add(ids.subList(i, Math.min(i + IN_BATCH, ids.size())));
        }
        return batches;
    }

    private static BigDecimal scale6(BigDecimal qty)
    {
        return qty == null ? BigDecimal.ZERO : qty.setScale(6, RoundingMode.HALF_UP);
    }
}
