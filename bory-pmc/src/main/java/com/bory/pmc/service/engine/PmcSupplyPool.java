package com.bory.pmc.service.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PMC 共享供应池：把「某物料在某日实际能动用多少」收敛成一个可按优先级反复扣减的状态机。
 * <p>
 * MPS 净需求运算与齐套模拟共用本类，两处口径必须一致，否则计划算得出、齐套检查却说缺料。
 * 池子是一次运算的临时对象，不落库、不是 Spring Bean，用完即弃。
 * </p>
 * <p>
 * 扣减是有状态的：按调用顺序（MPS 按期间先后、齐套按工单优先级）从前往后吃量，
 * 因此同一批供应不会被两期计划或两个工单重复占用。需要「只看不动」时用 {@link #availableAt}。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcSupplyPool
{
    /** 供应层：来源 + 到货日 + 剩余可用量 */
    public static final class Layer
    {
        private final String sourceType;
        private final String sourceDesc;
        private final LocalDate availableDate;
        private final BigDecimal totalQty;
        private BigDecimal remainQty;

        Layer(String sourceType, String sourceDesc, LocalDate availableDate, BigDecimal totalQty)
        {
            this.sourceType = sourceType;
            this.sourceDesc = sourceDesc;
            this.availableDate = availableDate;
            this.totalQty = totalQty;
            this.remainQty = totalQty;
        }

        public String getSourceType() { return sourceType; }
        public String getSourceDesc() { return sourceDesc; }
        public LocalDate getAvailableDate() { return availableDate; }
        public BigDecimal getTotalQty() { return totalQty; }
        public BigDecimal getRemainQty() { return remainQty; }
    }

    /** 一次扣减中用到的供应层片段 */
    public record Item(String sourceType, String sourceDesc, LocalDate availableDate, BigDecimal qty)
    {
    }

    /**
     * 分配结果。
     *
     * @param coveredDate 需求全部被覆盖时的最晚到货日（即「齐套日」）；未全覆盖为 null
     */
    public record Allocation(Long materialId, LocalDate requiredDate, BigDecimal requiredQty,
            BigDecimal allocatedQty, LocalDate coveredDate, List<Item> items)
    {
        public BigDecimal shortageQty()
        {
            return requiredQty.subtract(allocatedQty);
        }

        public boolean satisfied()
        {
            return shortageQty().signum() <= 0;
        }
    }

    private final Map<Long, List<Layer>> byMaterial;

    public PmcSupplyPool(Map<Long, List<Layer>> byMaterial)
    {
        this.byMaterial = new LinkedHashMap<>();
        if (byMaterial != null)
        {
            byMaterial.forEach((k, v) -> this.byMaterial.put(k, new ArrayList<>(v)));
        }
    }

    /**
     * 供应层的到货日是否满足需求日期。到货日为空表示现货（库存、已锁定预占），任何时候可用。
     */
    private static boolean availableBy(Layer layer, LocalDate requiredDate)
    {
        return layer.availableDate == null || requiredDate == null || !layer.availableDate.isAfter(requiredDate);
    }

    /** 某物料的供应层（按到货日升序，现货在前）；无供应返回空表 */
    public List<Layer> layers(Long materialId)
    {
        List<Layer> layers = materialId == null ? null : byMaterial.get(materialId);
        return layers == null ? Collections.emptyList() : Collections.unmodifiableList(layers);
    }

    /** 只读：到 requiredDate 为止还能动用多少 */
    public BigDecimal availableAt(Long materialId, LocalDate requiredDate)
    {
        BigDecimal sum = BigDecimal.ZERO;
        for (Layer layer : layers(materialId))
        {
            if (layer.remainQty.signum() > 0 && availableBy(layer, requiredDate))
            {
                sum = sum.add(layer.remainQty);
            }
        }
        return sum;
    }

    /** 只读：现货 + 全部在途（不看交期）合计，用于「总共能动用多少」的展示 */
    public BigDecimal totalRemain(Long materialId)
    {
        BigDecimal sum = BigDecimal.ZERO;
        for (Layer layer : layers(materialId))
        {
            if (layer.remainQty.signum() > 0)
            {
                sum = sum.add(layer.remainQty);
            }
        }
        return sum;
    }

    /**
     * 按需求日期扣减供应。只有到货日早于等于需求日期的量会被吃掉，
     * 吃不满即为缺口——晚到的供应不算满足，这是齐套判定和净需求的共同口径。
     */
    public Allocation allocate(Long materialId, BigDecimal requiredQty, LocalDate requiredDate)
    {
        BigDecimal need = requiredQty == null ? BigDecimal.ZERO : requiredQty;
        List<Item> items = new ArrayList<>();
        LocalDate coveredDate = null;
        if (need.signum() > 0)
        {
            BigDecimal left = need;
            for (Layer layer : layers(materialId))
            {
                if (left.signum() <= 0)
                {
                    break;
                }
                if (layer.remainQty.signum() <= 0 || !availableBy(layer, requiredDate))
                {
                    continue;
                }
                BigDecimal take = layer.remainQty.min(left);
                layer.remainQty = layer.remainQty.subtract(take);
                items.add(new Item(layer.sourceType, layer.sourceDesc, layer.availableDate, take));
                coveredDate = maxDate(coveredDate, layer.availableDate);
                left = left.subtract(take).setScale(6, RoundingMode.HALF_UP);
            }
        }
        BigDecimal allocated = sum(items).setScale(6, RoundingMode.HALF_UP);
        if (allocated.compareTo(need.setScale(6, RoundingMode.HALF_UP)) < 0)
        {
            coveredDate = null;
        }
        return new Allocation(materialId, requiredDate, need.setScale(6, RoundingMode.HALF_UP),
                allocated, coveredDate, items);
    }

    /**
     * 预计齐套日：忽略需求日期，按到货顺序累加到够量为止，返回最后一个被用到的到货日。
     * 供应总量不足时返回 null（缺口无法靠等待解决）。
     */
    public LocalDate earliestCoverDate(Long materialId, BigDecimal requiredQty)
    {
        BigDecimal need = requiredQty == null ? BigDecimal.ZERO : requiredQty;
        if (need.signum() <= 0)
        {
            return LocalDate.now();
        }
        BigDecimal left = need;
        LocalDate date = null;
        List<Layer> sorted = new ArrayList<>(layers(materialId));
        sorted.sort(Comparator.comparing(Layer::getAvailableDate, Comparator.nullsFirst(Comparator.naturalOrder())));
        for (Layer layer : sorted)
        {
            if (left.signum() <= 0)
            {
                break;
            }
            if (layer.remainQty.signum() <= 0)
            {
                continue;
            }
            left = left.subtract(layer.remainQty);
            date = maxDate(date, layer.availableDate);
        }
        return left.signum() > 0 ? null : (date == null ? LocalDate.now() : date);
    }

    private static LocalDate maxDate(LocalDate a, LocalDate b)
    {
        if (a == null)
        {
            return b;
        }
        if (b == null)
        {
            return a;
        }
        return a.isAfter(b) ? a : b;
    }

    private static BigDecimal sum(List<Item> items)
    {
        BigDecimal sum = BigDecimal.ZERO;
        for (Item item : items)
        {
            sum = sum.add(item.qty());
        }
        return sum;
    }
}
