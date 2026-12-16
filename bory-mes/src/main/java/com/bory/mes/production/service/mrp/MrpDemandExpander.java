package com.bory.mes.production.service.mrp;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.mes.production.domain.MrpProductionSuggestion;
import com.bory.mes.production.domain.MrpRequirement;
import com.bory.mes.production.domain.MrpShortage;
import com.bory.mes.production.domain.vo.MrpBomItemRowVO;
import com.bory.mes.production.domain.vo.MrpRequirementVO;
import com.bory.mes.production.mapper.MrpSourceMapper;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * MRP 需求展开器：工单用料明细 → 逐层净需求树 + 分配 + 缺口
 * <p>
 * 每一层的处理顺序：判定 BUY/MAKE → 加载供应池 → 按物料分配 → 净需求 &gt; 0 的行
 * 按默认已发布制造 BOM 展开为下一层子需求。制造件先扣自己的库存/在途/建议，
 * 剩余净需求才下推给子件，因此父件不会凭空产生采购建议。
 * </p>
 * <p>
 * 边界规则：
 * <ul>
 * <li>虚拟件（BOM 行 supply_type=3）：不参与供应分配，净需求全额穿透给子件；</li>
 * <li>客供料（supply_type=4）：不分配、不展开、不生成缺口；</li>
 * <li>无 BOM 的制造件：回退为采购叶子（BUY_FALLBACK）；</li>
 * <li>BOM 环：子件已在父行 path 中，子行标记 CYCLE_CUT，按采购叶子参与分配并留缺口；</li>
 * <li>超过 8 层：该行标记 DEPTH_CUT，按采购叶子留缺口，不再展开；</li>
 * <li>需求行总数超过 5000：抛业务异常，由批次 FAILED 留痕，避免 BOM 爆炸拖垮运算。</li>
 * </ul>
 * 比例口径与 BOM 引擎一致：子件用量 = 父净需求 × (分子 / 分母) / BOM 基数 × (1 + 损耗率/100)。
 * </p>
 * <p>
 * 制造件净需求 &gt; 0 时同步产出一条 MRP 生产建议（一需求行一条，父子链路用
 * parentProductionSuggestionId 串接），下推建单时再按 BOM 层级与交期窗口合单。
 * 建议号在展开时由编码中心发号，事务回滚只浪费号段，不影响正确性。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Component
public class MrpDemandExpander
{
    /** 最大展开层数（顶层=0，最多再展开 8 层） */
    public static final int MAX_LEVEL = 8;

    /** 需求行总数上限（超限视为 BOM 数据异常，整批失败） */
    public static final int MAX_REQUIREMENT_LINES = 5000;

    /** IN 查询每批物料数 */
    private static final int IN_BATCH = 500;

    /** BOM 行供应方式：虚拟件展开 */
    private static final String BOM_SUPPLY_VIRTUAL = "3";

    /** BOM 行供应方式：客供料 */
    private static final String BOM_SUPPLY_CUSTOMER = "4";

    public static final String SUPPLY_BUY = "BUY";

    public static final String SUPPLY_MAKE = "MAKE";

    public static final String SUPPLY_PHANTOM = "PHANTOM";

    public static final String SUPPLY_CUSTOMER = "CUSTOMER_SUPPLIED";

    public static final String STATE_LEAF = "LEAF";

    public static final String STATE_EXPANDED = "EXPANDED";

    public static final String STATE_BUY_FALLBACK = "BUY_FALLBACK";

    public static final String STATE_CYCLE_CUT = "CYCLE_CUT";

    public static final String STATE_DEPTH_CUT = "DEPTH_CUT";

    public static final String STATE_CUSTOMER = "CUSTOMER_SUPPLIED";

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private static final MathContext MC = new MathContext(12, RoundingMode.HALF_UP);

    private static final int QTY_SCALE = 6;

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(QTY_SCALE);

    /** 编码规则：MRP 生产建议 */
    private static final String RULE_MPS = "MRP_PRODUCTION_SUGGESTION";

    /** 生产建议状态（字典 erp_mrp_status） */
    private static final String SUGGESTION_OPEN = "OPEN";

    /** 提前期默认值：物料主档未维护提前期，统一按 1 天估算计划开工日 */
    private static final int DEFAULT_LEAD_TIME_DAYS = 1;

    @Autowired
    private MrpSourceMapper sourceMapper;

    @Autowired
    private MrpSupplyCollector supplyCollector;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private IBusinessCodeService businessCodeService;

    /**
     * 执行逐层展开（纯内存，落库由 MrpSnapshotWriter 完成）。
     */
    public MrpExpansionResult expand(List<MrpRequirementVO> topDemands, Long planRunId, String operator)
    {
        MrpExpansionResult result = new MrpExpansionResult();
        List<MrpRequirement> current = buildTopLevel(topDemands, planRunId, operator);
        result.getRequirements().addAll(current);
        if (current.isEmpty())
        {
            return result;
        }
        // 供应池跨层全局共享：同一物料在多层出现时不会重复消耗同一条供应
        Map<Long, List<MrpSupplyState>> pools = new LinkedHashMap<>();
        int level = 0;
        while (!current.isEmpty())
        {
            Map<Long, List<MrpBomItemRowVO>> bomByParent = loadDefaultBom(current);
            for (MrpRequirement row : current)
            {
                // 环截断行已回退为采购叶子，不能被「有 BOM 即制造件」的判定改写
                if (!SUPPLY_PHANTOM.equals(row.getSupplyType()) && !SUPPLY_CUSTOMER.equals(row.getSupplyType())
                        && !STATE_CYCLE_CUT.equals(row.getBomState()))
                {
                    row.setSupplyType(bomByParent.containsKey(row.getMaterialId()) ? SUPPLY_MAKE : SUPPLY_BUY);
                }
            }

            List<Long> newMaterialIds = current.stream().map(MrpRequirement::getMaterialId)
                    .filter(Objects::nonNull).filter(id -> !pools.containsKey(id)).distinct().toList();
            if (!newMaterialIds.isEmpty())
            {
                pools.putAll(supplyCollector.load(newMaterialIds, planRunId, operator, result.getSupplies()));
            }

            // 虚拟件与客供料不参与供应分配：虚拟件需求全额穿透，客供料由客户供应
            Map<Long, List<MrpRequirement>> allocatable = new LinkedHashMap<>();
            for (MrpRequirement row : current)
            {
                if (SUPPLY_PHANTOM.equals(row.getSupplyType()) || SUPPLY_CUSTOMER.equals(row.getSupplyType()))
                {
                    row.setAllocatedQty(ZERO);
                    row.setNetQty(nvl(row.getGrossQty()));
                    continue;
                }
                allocatable.computeIfAbsent(row.getMaterialId(), key -> new ArrayList<>()).add(row);
            }
            for (Map.Entry<Long, List<MrpRequirement>> entry : allocatable.entrySet())
            {
                result.getAllocations().addAll(MrpAllocator.allocate(planRunId, entry.getValue(),
                        pools.getOrDefault(entry.getKey(), List.of())));
            }

            List<MrpRequirement> next = new ArrayList<>();
            for (MrpRequirement row : current)
            {
                if (nvl(row.getNetQty()).signum() <= 0)
                {
                    continue;
                }
                if (SUPPLY_CUSTOMER.equals(row.getSupplyType()))
                {
                    row.setBomState(STATE_CUSTOMER);
                    continue;
                }
                if (STATE_CYCLE_CUT.equals(row.getBomState()))
                {
                    addShortage(result, row);
                    continue;
                }
                List<MrpBomItemRowVO> bomItems = bomByParent.get(row.getMaterialId());
                boolean hasBom = bomItems != null && !bomItems.isEmpty();
                if (!hasBom)
                {
                    row.setBomState(SUPPLY_PHANTOM.equals(row.getSupplyType()) ? STATE_BUY_FALLBACK : STATE_LEAF);
                    addShortage(result, row);
                    continue;
                }
                if (level >= MAX_LEVEL)
                {
                    row.setBomState(STATE_DEPTH_CUT);
                    addShortage(result, row);
                    continue;
                }
                row.setBomState(STATE_EXPANDED);
                row.setBomId(bomItems.get(0).getBomId());
                attachProductionSuggestion(result, row, operator);
                List<Long> childIds = bomItems.stream().map(MrpBomItemRowVO::getChildMaterialId)
                        .filter(Objects::nonNull).distinct().toList();
                Map<Long, Material> childMaterials = materialInfoFiller.loadMaterials(childIds);
                for (MrpBomItemRowVO item : bomItems)
                {
                    if (item.getChildMaterialId() == null)
                    {
                        continue;
                    }
                    MrpRequirement child = buildChild(row, item, nvl(row.getNetQty()), level + 1,
                            childMaterials, operator);
                    if (inPath(row.getPath(), item.getChildMaterialId()))
                    {
                        child.setBomState(STATE_CYCLE_CUT);
                        child.setSupplyType(SUPPLY_BUY);
                    }
                    next.add(child);
                    if (result.getRequirements().size() + next.size() > MAX_REQUIREMENT_LINES)
                    {
                        throw new ServiceException("MRP 需求展开行数超过 " + MAX_REQUIREMENT_LINES
                                + " 行上限，请检查 BOM 环或工单数量后重试");
                    }
                }
            }
            result.getRequirements().addAll(next);
            current = next;
            level++;
        }
        return result;
    }

    private List<MrpRequirement> buildTopLevel(List<MrpRequirementVO> topDemands, Long planRunId,
            String operator)
    {
        List<MrpRequirement> rows = new ArrayList<>();
        if (topDemands == null)
        {
            return rows;
        }
        for (MrpRequirementVO vo : topDemands)
        {
            if (vo == null || vo.getMaterialId() == null)
            {
                continue;
            }
            BigDecimal gross = scale6(vo.getGrossReqQty());
            if (gross.signum() <= 0)
            {
                continue;
            }
            MrpRequirement row = new MrpRequirement();
            row.setId(IdWorker.getId());
            row.setPlanRunId(planRunId);
            row.setRootMoId(vo.getMoId());
            row.setRootMoNo(vo.getMoNo());
            row.setMaterialLevel(0);
            row.setMaterialId(vo.getMaterialId());
            row.setMaterialCode(vo.getMaterialCode());
            row.setMaterialName(vo.getMaterialName());
            row.setBaseUnitId(vo.getBaseUnitId());
            row.setBaseUom(vo.getBaseUom());
            row.setGrossQty(gross);
            row.setAllocatedQty(ZERO);
            row.setNetQty(gross);
            row.setRequiredDate(vo.getRequiredDate());
            row.setPath(String.valueOf(vo.getMaterialId()));
            row.setSupplyType(SUPPLY_BUY);
            row.setBomState(STATE_LEAF);
            row.setCreateBy(operator);
            row.setUpdateBy(operator);
            rows.add(row);
        }
        return rows;
    }

    private MrpRequirement buildChild(MrpRequirement parent, MrpBomItemRowVO item, BigDecimal parentNet,
            int childLevel, Map<Long, Material> materials, String operator)
    {
        Material material = materials.get(item.getChildMaterialId());
        MrpRequirement child = new MrpRequirement();
        child.setId(IdWorker.getId());
        child.setPlanRunId(parent.getPlanRunId());
        child.setParentId(parent.getId());
        child.setRootMoId(parent.getRootMoId());
        child.setRootMoNo(parent.getRootMoNo());
        child.setMaterialLevel(childLevel);
        child.setMaterialId(item.getChildMaterialId());
        if (material != null)
        {
            child.setMaterialCode(material.getMaterialCode());
            child.setMaterialName(material.getMaterialName());
            child.setBaseUnitId(material.getBaseUnitId());
        }
        BigDecimal gross = parentNet.multiply(usage(item), MC).setScale(QTY_SCALE, RoundingMode.HALF_UP);
        child.setGrossQty(gross);
        child.setAllocatedQty(ZERO);
        child.setNetQty(gross);
        child.setRequiredDate(parent.getRequiredDate());
        child.setPath(parent.getPath() + "," + item.getChildMaterialId());
        child.setSupplyType(supplyTypeOf(item.getSupplyType()));
        child.setBomState(STATE_LEAF);
        child.setParentProductionSuggestionId(parent.getProductionSuggestionId());
        child.setCreateBy(operator);
        child.setUpdateBy(operator);
        return child;
    }

    /**
     * 子件单位用量：分子/分母/BOM基数/损耗率，与 MaterialBomEngineServiceImpl 口径一致。
     */
    private BigDecimal usage(MrpBomItemRowVO item)
    {
        BigDecimal numerator = item.getNumeratorQty() == null ? BigDecimal.ZERO : item.getNumeratorQty();
        BigDecimal denominator = item.getDenominatorQty() == null || item.getDenominatorQty().signum() <= 0
                ? BigDecimal.ONE : item.getDenominatorQty();
        BigDecimal baseQty = item.getBaseQty() == null || item.getBaseQty().signum() <= 0
                ? BigDecimal.ONE : item.getBaseQty();
        BigDecimal scrap = item.getScrapRate() == null ? BigDecimal.ZERO : item.getScrapRate();
        BigDecimal scrapFactor = BigDecimal.ONE.add(scrap.divide(HUNDRED, MC), MC);
        return numerator.divide(denominator, MC).divide(baseQty, MC).multiply(scrapFactor, MC);
    }

    private Map<Long, List<MrpBomItemRowVO>> loadDefaultBom(List<MrpRequirement> rows)
    {
        List<Long> ids = rows.stream().map(MrpRequirement::getMaterialId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Long, List<MrpBomItemRowVO>> result = new LinkedHashMap<>();
        for (int i = 0; i < ids.size(); i += IN_BATCH)
        {
            List<Long> batch = ids.subList(i, Math.min(i + IN_BATCH, ids.size()));
            for (MrpBomItemRowVO item : sourceMapper.selectDefaultBomItemsByParents(batch))
            {
                if (item.getParentMaterialId() == null)
                {
                    continue;
                }
                result.computeIfAbsent(item.getParentMaterialId(), key -> new ArrayList<>()).add(item);
            }
        }
        return result;
    }

    /**
     * 制造件净需求落一条生产建议：一个需求行一条，子件行通过 parentProductionSuggestionId
     * 反向串到父建议，下推时按 BOM 层级与交期窗口合单建工单。
     */
    private void attachProductionSuggestion(MrpExpansionResult result, MrpRequirement row, String operator)
    {
        BigDecimal net = nvl(row.getNetQty());
        if (net.signum() <= 0)
        {
            return;
        }
        MrpProductionSuggestion suggestion = new MrpProductionSuggestion();
        suggestion.setId(IdWorker.getId());
        suggestion.setSuggestionNo(businessCodeService.generate(RULE_MPS));
        suggestion.setPlanRunId(row.getPlanRunId());
        suggestion.setRequirementId(row.getId());
        suggestion.setParentSuggestionId(row.getParentProductionSuggestionId());
        suggestion.setBomLevel(row.getMaterialLevel());
        suggestion.setRootMoId(row.getRootMoId());
        suggestion.setRootMoNo(row.getRootMoNo());
        suggestion.setMaterialId(row.getMaterialId());
        suggestion.setMaterialCode(row.getMaterialCode());
        suggestion.setMaterialName(row.getMaterialName());
        suggestion.setBaseUnitId(row.getBaseUnitId());
        suggestion.setBaseUom(row.getBaseUom());
        suggestion.setGrossReqQty(nvl(row.getGrossQty()));
        suggestion.setNetQty(net);
        suggestion.setSuggestedQty(net);
        suggestion.setRequiredDate(row.getRequiredDate());
        suggestion.setLeadTimeDays(DEFAULT_LEAD_TIME_DAYS);
        suggestion.setStatus(SUGGESTION_OPEN);
        suggestion.setRemark("MRP 运算制造件净需求，建议下推自制工单");
        suggestion.setDelFlag("0");
        suggestion.setCreateBy(operator);
        suggestion.setUpdateBy(operator);
        result.getProductionSuggestions().add(suggestion);
        row.setProductionSuggestionId(suggestion.getId());
    }

    private void addShortage(MrpExpansionResult result, MrpRequirement row)
    {
        MrpShortage shortage = new MrpShortage();
        shortage.setId(IdWorker.getId());
        shortage.setPlanRunId(row.getPlanRunId());
        shortage.setRequirementId(row.getId());
        shortage.setMaterialId(row.getMaterialId());
        shortage.setMaterialCode(row.getMaterialCode());
        shortage.setMaterialName(row.getMaterialName());
        shortage.setBaseUnitId(row.getBaseUnitId());
        shortage.setBaseUom(row.getBaseUom());
        shortage.setShortageQty(nvl(row.getNetQty()));
        shortage.setRequiredDate(row.getRequiredDate());
        shortage.setBomState(row.getBomState());
        shortage.setCreateBy(row.getCreateBy());
        shortage.setUpdateBy(row.getUpdateBy());
        result.getShortages().add(shortage);
    }

    private String supplyTypeOf(String bomSupplyType)
    {
        if (BOM_SUPPLY_VIRTUAL.equals(bomSupplyType))
        {
            return SUPPLY_PHANTOM;
        }
        if (BOM_SUPPLY_CUSTOMER.equals(bomSupplyType))
        {
            return SUPPLY_CUSTOMER;
        }
        return SUPPLY_BUY;
    }

    /** 父行 path 中已出现该子件即判定为环（path 存从顶层到本行的物料ID链） */
    private boolean inPath(String path, Long childId)
    {
        return path != null && ("," + path + ",").contains("," + childId + ",");
    }

    private static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? ZERO : value;
    }

    private static BigDecimal scale6(BigDecimal value)
    {
        return value == null ? ZERO : value.setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }
}
