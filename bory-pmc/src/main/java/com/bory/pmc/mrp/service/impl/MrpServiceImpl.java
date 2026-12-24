package com.bory.pmc.mrp.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.pmc.mrp.domain.MrpPurchaseSuggestion;
import com.bory.pmc.mrp.domain.MrpRequirement;
import com.bory.pmc.mrp.domain.MrpShortage;
import com.bory.pmc.mrp.domain.MrpSupply;
import com.bory.pmc.mrp.domain.dto.MrpConvertRequest;
import com.bory.pmc.mrp.domain.vo.MrpConvertResultVO;
import com.bory.pmc.mrp.domain.vo.MrpRequirementVO;
import com.bory.pmc.mrp.domain.vo.MrpRunResultVO;
import com.bory.pmc.mrp.mapper.MrpPurchaseSuggestionMapper;
import com.bory.pmc.mrp.mapper.MrpSourceMapper;
import com.bory.pmc.mrp.service.IMrpService;
import com.bory.pmc.mrp.service.mrp.MrpDemandExpander;
import com.bory.pmc.mrp.service.mrp.MrpExpansionResult;
import com.bory.pmc.mrp.service.mrp.MrpSnapshotWriter;
import com.bory.pmc.mrp.service.mrp.MrpSupplyCollector;
import com.bory.purchase.domain.PurchaseRequisition;
import com.bory.purchase.domain.PurchaseRequisitionItem;
import com.bory.purchase.service.IPurchaseRequisitionService;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * MRP 净需求运算服务实现
 * <p>
 * 运算只消费「未结案工单待领需求 + 即时库存可用量 + 工单有效预占量 + 已占用建议量」四个输入，
 * 不反向依赖销售模块，因此可以独立重跑。聚合走快照读（不加行锁），
 * 重复建单靠「扣减同物料已占用建议量（OPEN + 已转且申请未删）」兜底；一物料一条建议，需求日期取最早工单计划完工日。
 * 转采购时反向调用 bory-purchase：只借 insertRequisition 生成草稿申请（发号/行号/状态归采购侧），
 * 不代它审批也不代它转单；锁定建议按 id 升序，避免并发转单互相死锁。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Service
public class MrpServiceImpl implements IMrpService
{
    /** 编码规则：MRP 采购建议 */
    private static final String RULE_MRP = "MRP_SUGGESTION";

    /** 建议状态（字典 erp_mrp_status） */
    private static final String MRP_OPEN = "OPEN";

    private static final String MRP_CONVERTED = "CONVERTED";

    private static final String MRP_IGNORED = "IGNORED";

    /** 采购申请来源：字典 erp_pr_source_type 的 4=MRP运算 */
    private static final String PR_SOURCE_MRP = "4";

    /** 申请备注里最多罗列的建议号条数，超出只写「等 N 条」 */
    private static final int REMARK_SUGGESTION_LIMIT = 8;

    /** 物料属性（字典 erp_material_type）：2 半成品、3 产成品，更适合转自制生产 */
    private static final String MATERIAL_TYPE_SEMI = "2";

    private static final String MATERIAL_TYPE_FINISHED = "3";

    private static final int QTY_SCALE = 4;

    private static final BigDecimal ZERO_QTY = BigDecimal.ZERO.setScale(QTY_SCALE);

    @Autowired
    private MrpPurchaseSuggestionMapper suggestionMapper;

    @Autowired
    private MrpSourceMapper sourceMapper;

    @Autowired
    private MrpDemandExpander demandExpander;

    @Autowired
    private MrpSnapshotWriter snapshotWriter;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private IPurchaseRequisitionService purchaseRequisitionService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MrpRunResultVO runGlobalMrp(String operator, Long planRunId)
    {
        // 建议必须可追溯到计算批次：引擎路径不允许无批次生成（BORY-12-0086）
        if (planRunId == null)
        {
            throw new ServiceException("MRP 运算批次不能为空，采购建议必须关联计算批次");
        }
        long begin = System.currentTimeMillis();
        List<MrpRequirementVO> requirementLines = sourceMapper.selectOpenRequirementLines();

        MrpExpansionResult expansion = demandExpander.expand(requirementLines, planRunId, operator);
        if (planRunId != null)
        {
            // 同一批次重跑幂等：先清旧快照再整批写入，失败随引擎事务一起回滚
            snapshotWriter.deleteByRun(planRunId);
            snapshotWriter.save(expansion, operator);
        }

        int createdCount = generateSuggestions(expansion, operator, planRunId);

        MrpRunResultVO vo = new MrpRunResultVO();
        vo.setRunTime(LocalDateTime.now());
        vo.setMoCount(sourceMapper.countOpenOrders());
        vo.setMaterialCount((int) expansion.getRequirements().stream()
                .map(MrpRequirement::getMaterialId).filter(Objects::nonNull).distinct().count());
        vo.setShortageMaterialCount((int) expansion.getShortages().stream()
                .map(MrpShortage::getMaterialId).filter(Objects::nonNull).distinct().count());
        vo.setCreatedCount(createdCount);
        vo.setProductionSuggestionCount(expansion.getProductionSuggestions().size());
        vo.setCostMillis(System.currentTimeMillis() - begin);
        return vo;
    }

    /**
     * 缺口聚合生成采购建议：一物料一条，毛需求取该物料全部需求行合计，
     * 可用量只算 STOCK（与 P4a 口径一致），需求日期取最早缺口日。
     * 制造件已展开到子件，不会进入缺口表；客供料在展开器里就被排除。
     */
    private int generateSuggestions(MrpExpansionResult expansion, String operator, Long planRunId)
    {
        if (expansion.getShortages().isEmpty())
        {
            return 0;
        }
        // 取号守卫（N-215）：同一列还有引擎 A 在写（工单齐套下推），本侧流水可能落后于表内存量
        alignSequenceWithExisting();
        Map<Long, List<MrpShortage>> shortageByMaterial = new LinkedHashMap<>();
        for (MrpShortage shortage : expansion.getShortages())
        {
            if (shortage.getMaterialId() != null && scale(shortage.getShortageQty()).signum() > 0)
            {
                shortageByMaterial.computeIfAbsent(shortage.getMaterialId(), key -> new ArrayList<>())
                        .add(shortage);
            }
        }
        Map<Long, BigDecimal> grossByMaterial = new LinkedHashMap<>();
        Map<Long, List<String>> moNosByMaterial = new LinkedHashMap<>();
        for (MrpRequirement requirement : expansion.getRequirements())
        {
            if (requirement.getMaterialId() == null)
            {
                continue;
            }
            grossByMaterial.merge(requirement.getMaterialId(), scale(requirement.getGrossQty()), BigDecimal::add);
            if (requirement.getRootMoNo() != null)
            {
                moNosByMaterial.computeIfAbsent(requirement.getMaterialId(), key -> new ArrayList<>())
                        .add(requirement.getRootMoNo());
            }
        }
        Map<Long, BigDecimal> stockByMaterial = new LinkedHashMap<>();
        for (MrpSupply supply : expansion.getSupplies())
        {
            if (MrpSupplyCollector.TYPE_STOCK.equals(supply.getSupplyType()) && supply.getMaterialId() != null)
            {
                stockByMaterial.merge(supply.getMaterialId(), scale(supply.getQty()), BigDecimal::add);
            }
        }

        int created = 0;
        for (Map.Entry<Long, List<MrpShortage>> entry : shortageByMaterial.entrySet())
        {
            List<MrpShortage> rows = entry.getValue();
            BigDecimal net = ZERO_QTY;
            LocalDate requiredDate = null;
            for (MrpShortage row : rows)
            {
                net = net.add(scale(row.getShortageQty()));
                if (row.getRequiredDate() != null
                        && (requiredDate == null || row.getRequiredDate().isBefore(requiredDate)))
                {
                    requiredDate = row.getRequiredDate();
                }
            }
            if (net.signum() <= 0)
            {
                continue;
            }
            MrpShortage first = rows.get(0);
            MrpRequirementVO requirement = new MrpRequirementVO();
            requirement.setMaterialId(entry.getKey());
            requirement.setMaterialCode(first.getMaterialCode());
            requirement.setMaterialName(first.getMaterialName());
            requirement.setBaseUnitId(first.getBaseUnitId());
            requirement.setBaseUom(first.getBaseUom());
            requirement.setRequiredDate(requiredDate);
            List<String> moNos = moNosByMaterial.getOrDefault(entry.getKey(), List.of());
            requirement.setMoCount((int) moNos.stream().distinct().count());
            suggestionMapper.insert(buildSuggestion(requirement,
                    grossByMaterial.getOrDefault(entry.getKey(), net),
                    stockByMaterial.getOrDefault(entry.getKey(), ZERO_QTY), net, operator, planRunId));
            created++;
        }
        return created;
    }

    @Override
    public IPage<MrpPurchaseSuggestion> selectSuggestionPage(Page<MrpPurchaseSuggestion> page,
            MrpPurchaseSuggestion query)
    {
        MrpPurchaseSuggestion q = query == null ? new MrpPurchaseSuggestion() : query;
        LambdaQueryWrapper<MrpPurchaseSuggestion> wrapper = new LambdaQueryWrapper<MrpPurchaseSuggestion>()
                .like(StringUtils.hasText(q.getSuggestionNo()), MrpPurchaseSuggestion::getSuggestionNo,
                        q.getSuggestionNo())
                .eq(StringUtils.hasText(q.getStatus()), MrpPurchaseSuggestion::getStatus, q.getStatus())
                .like(StringUtils.hasText(q.getMaterialCode()), MrpPurchaseSuggestion::getMaterialCode,
                        q.getMaterialCode())
                .like(StringUtils.hasText(q.getMaterialName()), MrpPurchaseSuggestion::getMaterialName,
                        q.getMaterialName())
                .eq(q.getMaterialId() != null, MrpPurchaseSuggestion::getMaterialId, q.getMaterialId())
                .eq(q.getPlanRunId() != null, MrpPurchaseSuggestion::getPlanRunId, q.getPlanRunId())
                .like(StringUtils.hasText(q.getSourceMoNo()), MrpPurchaseSuggestion::getSourceMoNo,
                        q.getSourceMoNo())
                .orderByAsc(MrpPurchaseSuggestion::getRequiredDate)
                .orderByDesc(MrpPurchaseSuggestion::getId);
        return suggestionMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ignoreSuggestion(Long id, String operator)
    {
        if (id == null)
        {
            throw new ServiceException("采购建议ID不能为空");
        }
        MrpPurchaseSuggestion suggestion = suggestionMapper.selectByIdForUpdate(id);
        if (suggestion == null)
        {
            throw new ServiceException("采购建议不存在或已删除");
        }
        if (!MRP_OPEN.equals(suggestion.getStatus()))
        {
            throw new ServiceException("建议【" + suggestion.getSuggestionNo() + "】当前状态不允许忽略");
        }
        MrpPurchaseSuggestion update = new MrpPurchaseSuggestion();
        update.setId(id);
        update.setStatus(MRP_IGNORED);
        update.setUpdateBy(operator);
        suggestionMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MrpConvertResultVO convertToRequisition(MrpConvertRequest request, String operator)
    {
        if (request == null || request.getLines() == null || request.getLines().isEmpty())
        {
            throw new ServiceException("请至少勾选一条采购建议");
        }
        // 同一建议重复勾选只算一条；按 id 升序锁行，避开两个并发转单交叉加锁
        Map<Long, MrpConvertRequest.Line> lineById = new LinkedHashMap<>();
        for (MrpConvertRequest.Line line : request.getLines())
        {
            if (line == null || line.getSuggestionId() == null)
            {
                throw new ServiceException("采购建议ID不能为空");
            }
            lineById.putIfAbsent(line.getSuggestionId(), line);
        }
        List<MrpPurchaseSuggestion> suggestions = new ArrayList<>(lineById.size());
        for (Long id : lineById.keySet().stream().sorted().toList())
        {
            MrpPurchaseSuggestion suggestion = suggestionMapper.selectByIdForUpdate(id);
            if (suggestion == null)
            {
                throw new ServiceException("采购建议不存在或已删除");
            }
            if (!MRP_OPEN.equals(suggestion.getStatus()))
            {
                throw new ServiceException("建议【" + suggestion.getSuggestionNo() + "】当前状态不允许转采购");
            }
            // 软校验：建议至少具备计算批次或工单来源之一，否则无法回溯（BORY-12-0086）
            if (suggestion.getPlanRunId() == null && suggestion.getSourceMoId() == null)
            {
                throw new ServiceException("建议【" + suggestion.getSuggestionNo()
                        + "】缺少计算批次与工单来源，无法回溯，须先完成数据治理再转采购");
            }
            suggestions.add(suggestion);
        }

        LocalDate applyDate = request.getApplyDate() == null ? LocalDate.now() : request.getApplyDate();
        LocalDate earliest = suggestions.stream().map(MrpPurchaseSuggestion::getRequiredDate)
                .filter(Objects::nonNull).min(LocalDate::compareTo).orElse(applyDate);

        PurchaseRequisition requisition = new PurchaseRequisition();
        requisition.setApplyDate(applyDate);
        requisition.setRequiredDate(request.getRequiredDate() == null ? earliest : request.getRequiredDate());
        requisition.setSourceType(PR_SOURCE_MRP);
        requisition.setSourceRefNo(buildSourceRefNo(suggestions));
        requisition.setReqDeptId(SecurityUtils.getDeptId());
        requisition.setRemark(StringUtils.hasText(request.getRemark()) ? request.getRemark()
                : buildConvertRemark(suggestions));
        requisition.setItems(buildItems(suggestions, lineById, requisition.getRequiredDate()));

        // 单号、行号、草稿/待处理状态与申请人全交给采购侧，避免两处口径漂移
        purchaseRequisitionService.insertRequisition(requisition);

        for (MrpPurchaseSuggestion suggestion : suggestions)
        {
            MrpPurchaseSuggestion update = new MrpPurchaseSuggestion();
            update.setId(suggestion.getId());
            update.setStatus(MRP_CONVERTED);
            update.setRequisitionId(requisition.getId());
            update.setRequisitionNo(requisition.getPrNo());
            update.setUpdateBy(operator);
            suggestionMapper.updateById(update);
        }

        MrpConvertResultVO vo = new MrpConvertResultVO();
        vo.setRequisitionId(requisition.getId());
        vo.setRequisitionNo(requisition.getPrNo());
        vo.setLineCount(suggestions.size());
        return vo;
    }

    /**
     * 建议行转申请明细：物料/需求日期取建议快照，数量允许上调（凑最小包装量）。
     * 建议表的 base_unit_id 可空，为空时回退物料主档，仍取不到就拒单——
     * 申请明细的单位是非空列，放过去只会拿到一个数据库异常。
     */
    private List<PurchaseRequisitionItem> buildItems(List<MrpPurchaseSuggestion> suggestions,
            Map<Long, MrpConvertRequest.Line> lineById, LocalDate fallbackDate)
    {
        List<Long> missingUnit = suggestions.stream().filter(s -> s.getBaseUnitId() == null)
                .map(MrpPurchaseSuggestion::getMaterialId).distinct().toList();
        Map<Long, Material> materials = missingUnit.isEmpty() ? new LinkedHashMap<>()
                : materialInfoFiller.loadMaterials(missingUnit);

        List<PurchaseRequisitionItem> items = new ArrayList<>(suggestions.size());
        for (MrpPurchaseSuggestion suggestion : suggestions)
        {
            Material material = materials.get(suggestion.getMaterialId());
            Long unitId = suggestion.getBaseUnitId() != null ? suggestion.getBaseUnitId()
                    : (material == null ? null : material.getBaseUnitId());
            if (unitId == null)
            {
                throw new ServiceException("物料【" + suggestion.getMaterialCode() + "】未维护基本单位，无法转采购申请");
            }
            MrpConvertRequest.Line line = lineById.get(suggestion.getId());
            BigDecimal qty = line != null && line.getQty() != null ? scale(line.getQty())
                    : scale(suggestion.getShortageQty());
            if (qty.signum() <= 0)
            {
                throw new ServiceException("建议【" + suggestion.getSuggestionNo() + "】申请数量必须大于 0");
            }
            PurchaseRequisitionItem item = new PurchaseRequisitionItem();
            item.setMaterialId(suggestion.getMaterialId());
            item.setUnitId(unitId);
            item.setApplyQty(qty);
            item.setRequiredDate(suggestion.getRequiredDate() == null ? fallbackDate : suggestion.getRequiredDate());
            if (line != null)
            {
                item.setSuggestSupplierId(line.getSuggestSupplierId());
                item.setEstimatedPrice(line.getEstimatedPrice());
            }
            item.setRemark("来源 MRP 建议 " + suggestion.getSuggestionNo() + "，净缺口 " + scale(suggestion.getShortageQty()));
            items.add(item);
        }
        return items;
    }

    /** 来源单据号只留一个可回溯的锚点：单条取建议号，多条取首条 + 条数（列宽 48） */
    private String buildSourceRefNo(List<MrpPurchaseSuggestion> suggestions)
    {
        String first = suggestions.get(0).getSuggestionNo();
        return suggestions.size() == 1 ? first : first + " 等" + suggestions.size() + "条";
    }

    private String buildConvertRemark(List<MrpPurchaseSuggestion> suggestions)
    {
        StringBuilder remark = new StringBuilder("MRP 建议转采购申请：");
        int limit = Math.min(suggestions.size(), REMARK_SUGGESTION_LIMIT);
        for (int i = 0; i < limit; i++)
        {
            remark.append(i == 0 ? "" : "/").append(suggestions.get(i).getSuggestionNo());
        }
        if (suggestions.size() > limit)
        {
            remark.append(" 等 ").append(suggestions.size()).append(" 条");
        }
        return remark.toString();
    }

    /**
     * 通用取号守卫（BORY-12-0119）在本引擎侧的对应实现（N-215）：
     * 建议单号的存量可能高于 sys_code_sequence（迁移、导入，或引擎 A 已按自己的序列发过号），
     * 不对齐就 generate 会发出已占用的单号并撞 uk_mrp_no（Duplicate entry 500）。
     * 按当前周期前缀回查表内最大流水，抬升下界（只升不降）；无存量时不做任何更新。整批只对齐一次。
     */
    private void alignSequenceWithExisting()
    {
        String prefix = businessCodeService.currentPrefix(RULE_MRP);
        Long maxSerial = suggestionMapper.selectMaxSuggestionSerial(prefix);
        if (maxSerial != null && maxSerial > 0)
        {
            businessCodeService.ensureMinimum(RULE_MRP, maxSerial);
        }
    }

    private MrpPurchaseSuggestion buildSuggestion(MrpRequirementVO requirement, BigDecimal gross,
            BigDecimal available, BigDecimal net, String operator, Long planRunId)
    {
        MrpPurchaseSuggestion suggestion = new MrpPurchaseSuggestion();
        suggestion.setSuggestionNo(businessCodeService.generate(RULE_MRP));
        suggestion.setPlanRunId(planRunId);
        suggestion.setMaterialId(requirement.getMaterialId());
        suggestion.setMaterialCode(requirement.getMaterialCode());
        suggestion.setMaterialName(requirement.getMaterialName());
        suggestion.setBaseUnitId(requirement.getBaseUnitId());
        suggestion.setBaseUom(requirement.getBaseUom());
        suggestion.setGrossReqQty(gross);
        suggestion.setAvailableStockQty(available);
        suggestion.setShortageQty(net);
        suggestion.setRequiredDate(requirement.getRequiredDate());
        suggestion.setStatus(MRP_OPEN);
        suggestion.setDelFlag("0");
        suggestion.setRemark(buildRemark(requirement));
        suggestion.setCreateBy(operator);
        suggestion.setUpdateBy(operator);
        return suggestion;
    }

    /**
     * 半成品/产成品的缺口更可能该补生产而不是外购，写进备注提示计划员。
     */
    private String buildRemark(MrpRequirementVO requirement)
    {
        Map<Long, Material> materials = materialInfoFiller
                .loadMaterials(List.of(requirement.getMaterialId()));
        Material material = materials.get(requirement.getMaterialId());
        String type = material == null ? null : material.getMaterialType();
        if (MATERIAL_TYPE_SEMI.equals(type) || MATERIAL_TYPE_FINISHED.equals(type))
        {
            return "MRP 全量运算缺口，物料属性为半成品/产成品，建议改排自制生产工单";
        }
        Integer moCount = requirement.getMoCount();
        return moCount != null && moCount > 1
                ? "MRP 全量运算缺口，涉及 " + moCount + " 张未结案工单"
                : "MRP 全量运算缺口";
    }

    private BigDecimal scale(BigDecimal value)
    {
        return value == null ? ZERO_QTY : value.setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }
}
