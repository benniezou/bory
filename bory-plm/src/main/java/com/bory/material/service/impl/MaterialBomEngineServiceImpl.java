package com.bory.material.service.impl;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomItem;
import com.bory.material.domain.MaterialBomSubstitute;
import com.bory.material.domain.vo.MaterialBomRequirementSummaryVO;
import com.bory.material.domain.vo.MaterialBomSubstituteGroupVO;
import com.bory.material.domain.vo.MaterialBomTreeNodeVO;
import com.bory.material.domain.vo.MaterialBomWhereUsedVO;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.service.IMaterialBomEngineService;
import com.bory.material.service.MaterialInfoFiller;

/**
 * BOM 引擎Service业务层处理（循环校验、多级展开、毛需求汇总）
 * <p>
 * 内存预加载 + 递归实现，彻底避免逐层查库的 N+1：一次性加载同类型全部生效 BOM
 * 及其子件明细，展开与汇总都在内存完成。展开只认「已发布 + 默认版本」的 BOM，
 * 草稿与历史归档版本不参与展开，保证工单/MRP 引用的永远是唯一生效版本。
 * 逻辑删除由 @TableLogic 自动过滤 del_flag，查询条件无需显式重复。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class MaterialBomEngineServiceImpl implements IMaterialBomEngineService
{
    private static final Logger log = LoggerFactory.getLogger(MaterialBomEngineServiceImpl.class);

    /** BOM状态：已发布 */
    private static final String BOM_STATUS_PUBLISHED = "2";

    /** 默认版本标志：是 */
    private static final String BOM_DEFAULT_YES = "1";

    /** 供应方式：虚拟件展开 */
    private static final String SUPPLY_TYPE_VIRTUAL = "3";

    /** 替代组缺省编码，与生命周期保存口径一致 */
    private static final String DEFAULT_REPLACE_GROUP = "A";

    /** 百分比基数 */
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /** 中间计算精度：12 位有效数字，末位四舍五入 */
    private static final MathContext MC = new MathContext(12, RoundingMode.HALF_UP);

    /** 对外输出精度 */
    private static final int SCALE = 6;

    @Autowired
    private MaterialBomMapper bomMapper;

    @Autowired
    private MaterialBomItemMapper bomItemMapper;

    @Autowired
    private MaterialBomSubstituteMapper bomSubstituteMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Override
    @Transactional(readOnly = true)
    public void validateNoCircularReference(Long bomId, List<MaterialBomItem> newItemList)
    {
        MaterialBom currentBom = bomMapper.selectById(bomId);
        if (currentBom == null)
        {
            throw new ServiceException("BOM不存在，ID: " + bomId);
        }
        if (newItemList == null || newItemList.isEmpty())
        {
            return;
        }
        Long rootParentMaterialId = currentBom.getParentMaterialId();
        String bomType = currentBom.getBomType();

        Map<Long, MaterialBom> activeBomMap = loadActiveBomMap(bomType);
        Map<Long, List<MaterialBomItem>> itemsByBomId = loadItemsByBomIds(
                activeBomMap.values().stream().map(MaterialBom::getId).collect(Collectors.toList()));

        Set<Long> visitedPath = new HashSet<>();
        visitedPath.add(rootParentMaterialId);

        for (MaterialBomItem item : newItemList)
        {
            Long childMaterialId = item.getChildMaterialId();
            if (childMaterialId == null)
            {
                continue;
            }
            if (Objects.equals(rootParentMaterialId, childMaterialId))
            {
                throw new ServiceException(String.format(
                        "检测到BOM循环引用：成品物料[%d]不能直接或间接引用自身作为子件", rootParentMaterialId));
            }
            Set<Long> nextPath = new HashSet<>(visitedPath);
            nextPath.add(childMaterialId);
            checkDescendantCycleInMemory(childMaterialId, rootParentMaterialId,
                    nextPath, activeBomMap, itemsByBomId);
        }
    }

    /** 沿生效 BOM 向下 DFS：命中祖先物料即闭环，路径重复即重复引用 */
    private void checkDescendantCycleInMemory(Long currentMaterialId,
                                              Long targetAncestorMaterialId,
                                              Set<Long> currentPath,
                                              Map<Long, MaterialBom> activeBomMap,
                                              Map<Long, List<MaterialBomItem>> itemsByBomId)
    {
        MaterialBom childBom = activeBomMap.get(currentMaterialId);
        if (childBom == null)
        {
            return;
        }
        List<MaterialBomItem> subItems = itemsByBomId.getOrDefault(childBom.getId(), Collections.emptyList());
        for (MaterialBomItem subItem : subItems)
        {
            Long subMatId = subItem.getChildMaterialId();
            if (subMatId == null)
            {
                continue;
            }
            if (Objects.equals(subMatId, targetAncestorMaterialId))
            {
                throw new ServiceException(String.format(
                        "检测到多级BOM循环引用：物料[%d] -> ... -> [%d] 形成闭环",
                        targetAncestorMaterialId, subMatId));
            }
            if (currentPath.contains(subMatId))
            {
                throw new ServiceException(String.format("检测到BOM子件链路重复引用，物料ID: %d", subMatId));
            }
            Set<Long> nextPath = new HashSet<>(currentPath);
            nextPath.add(subMatId);
            checkDescendantCycleInMemory(subMatId, targetAncestorMaterialId,
                    nextPath, activeBomMap, itemsByBomId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public MaterialBomTreeNodeVO expandBomTree(Long rootMaterialId, String bomType, BigDecimal targetQty)
    {
        // 业务日期缺省当天：替代料有效期口径与展开发生日一致
        return expandBomTree(rootMaterialId, bomType, targetQty, new Date());
    }

    @Override
    @Transactional(readOnly = true)
    public MaterialBomTreeNodeVO expandBomTree(Long rootMaterialId, String bomType,
                                               BigDecimal targetQty, Date bizDate)
    {
        BigDecimal effectiveTargetQty = (targetQty == null || targetQty.compareTo(BigDecimal.ZERO) <= 0)
                ? BigDecimal.ONE : targetQty;

        Map<Long, MaterialBom> activeBomMap = loadActiveBomMap(bomType);
        MaterialBom rootBom = activeBomMap.get(rootMaterialId);

        MaterialBomTreeNodeVO rootNode = new MaterialBomTreeNodeVO();
        rootNode.setLevel(0);
        rootNode.setMaterialId(rootMaterialId);
        rootNode.setTotalGrossQty(effectiveTargetQty);
        rootNode.setUnitUsagePerParent(BigDecimal.ONE);

        if (rootBom == null)
        {
            rootNode.setHasSubBom(false);
            fillTreeMaterials(rootNode);
            return rootNode;
        }

        Map<Long, List<MaterialBomItem>> itemsByBomId = loadItemsByBomIds(
                activeBomMap.values().stream().map(MaterialBom::getId).collect(Collectors.toList()));

        rootNode.setBomId(rootBom.getId());
        rootNode.setHasSubBom(true);

        Set<Long> ancestorSet = new HashSet<>();
        ancestorSet.add(rootMaterialId);

        List<MaterialBomItem> rootItems = itemsByBomId.getOrDefault(rootBom.getId(), Collections.emptyList());
        for (MaterialBomItem item : rootItems)
        {
            rootNode.getChildren().add(buildChildNodeInMemory(
                    item, rootBom.getBaseQty(), 1, effectiveTargetQty,
                    ancestorSet, activeBomMap, itemsByBomId));
        }
        fillTreeMaterials(rootNode);
        attachSubstituteGroups(rootNode, bizDate);
        return rootNode;
    }

    /** 一次性填充树中所有节点的料号/品名/规格/单位名，避免逐节点回查 */
    private void fillTreeMaterials(MaterialBomTreeNodeVO root)
    {
        List<MaterialBomTreeNodeVO> nodes = new ArrayList<>();
        collectNodes(root, nodes);
        Map<Long, Material> materialMap = materialInfoFiller.loadMaterials(
                nodes.stream().map(MaterialBomTreeNodeVO::getMaterialId).collect(Collectors.toList()));
        Map<Long, String> unitMap = materialInfoFiller.loadUnitNames(
                nodes.stream().map(MaterialBomTreeNodeVO::getUnitId).collect(Collectors.toList()));
        for (MaterialBomTreeNodeVO node : nodes)
        {
            Material material = materialMap.get(node.getMaterialId());
            if (material != null)
            {
                node.setMaterialCode(material.getMaterialCode());
                node.setMaterialName(material.getMaterialName());
                node.setSpecModel(material.getSpecModel());
            }
            node.setUnitName(unitMap.get(node.getUnitId()));
        }
    }

    private void collectNodes(MaterialBomTreeNodeVO node, List<MaterialBomTreeNodeVO> nodes)
    {
        nodes.add(node);
        for (MaterialBomTreeNodeVO child : node.getChildren())
        {
            collectNodes(child, nodes);
        }
    }

    /**
     * 为树中各子件节点附加替代组（BORY-12-0131，纯增量输出，不改用量/层级/汇总）。
     * <p>
     * 全树替代料一次性按 bomItemId 集合批量取回（与 selectBomById 明细装载同范式），
     * 替代物料档案信息也一次批量填充，展开链路不因替代料新增逐节点查询。
     * </p>
     * 过滤口径（均有单测锁定）：
     * <ul>
     *   <li>有效期：业务日期按「日」粒度落在 [effectiveDate, expireDate] 闭区间内保留；
     *       两端为 NULL 视为无界（与实体「空区间视为长期有效」口径一致）；未生效/已过期静默过滤，
     *       属正常业务数据不告警；</li>
     *   <li>replaceRatio 列语义为「1 单位原物料 = N 单位替代料」，N &gt; 1 是合法的单位换算；
     *       仅 NULL 或 &lt;= 0 视为脏数据：过滤该行并 log.warn（库端校验下限为 0.000001，出现即异常）；</li>
     *   <li>组内按 priority 升序（NULL 排最后），组间按组编码字典序；整组被过滤则不输出该组。</li>
     * </ul>
     */
    private void attachSubstituteGroups(MaterialBomTreeNodeVO root, Date bizDate)
    {
        List<MaterialBomTreeNodeVO> nodes = new ArrayList<>();
        collectNodes(root, nodes);
        List<Long> bomItemIds = nodes.stream()
                .map(MaterialBomTreeNodeVO::getBomItemId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (bomItemIds.isEmpty())
        {
            return;
        }
        List<MaterialBomSubstitute> substitutes = bomSubstituteMapper.selectList(
                new LambdaQueryWrapper<MaterialBomSubstitute>()
                        .in(MaterialBomSubstitute::getBomItemId, bomItemIds));
        if (substitutes == null || substitutes.isEmpty())
        {
            return;
        }
        Map<Long, List<MaterialBomSubstitute>> subsByItemId = substitutes.stream()
                .filter(sub -> sub.getBomItemId() != null)
                .collect(Collectors.groupingBy(MaterialBomSubstitute::getBomItemId));
        List<Long> subMaterialIds = substitutes.stream()
                .map(MaterialBomSubstitute::getSubMaterialId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Material> subMaterialMap = subMaterialIds.isEmpty()
                ? Collections.emptyMap() : materialInfoFiller.loadMaterials(subMaterialIds);
        LocalDate bizLocalDate = toLocalDate(bizDate != null ? bizDate : new Date());

        for (MaterialBomTreeNodeVO node : nodes)
        {
            List<MaterialBomSubstitute> itemSubs = node.getBomItemId() == null
                    ? null : subsByItemId.get(node.getBomItemId());
            if (itemSubs == null || itemSubs.isEmpty())
            {
                continue;
            }
            List<MaterialBomSubstituteGroupVO> groups =
                    buildSubstituteGroups(itemSubs, bizLocalDate, subMaterialMap, node);
            if (!groups.isEmpty())
            {
                node.setSubstituteGroups(groups);
            }
        }
    }

    private List<MaterialBomSubstituteGroupVO> buildSubstituteGroups(List<MaterialBomSubstitute> itemSubs,
                                                                     LocalDate bizLocalDate,
                                                                     Map<Long, Material> subMaterialMap,
                                                                     MaterialBomTreeNodeVO node)
    {
        // TreeMap 保证组编码字典序输出，便于前端稳定展示
        Map<String, List<MaterialBomSubstitute>> byGroup = new TreeMap<>();
        for (MaterialBomSubstitute sub : itemSubs)
        {
            if (sub.getSubMaterialId() == null)
            {
                log.warn("BOM展开替代料缺少物料ID，已跳过：bomItemId={}", node.getBomItemId());
                continue;
            }
            if (sub.getReplaceRatio() == null || sub.getReplaceRatio().compareTo(BigDecimal.ZERO) <= 0)
            {
                log.warn("BOM展开替代料用量系数非法（须>0，1单位原物料=N单位替代料），已跳过：bomItemId={}, subMaterialId={}, ratio={}",
                        node.getBomItemId(), sub.getSubMaterialId(), sub.getReplaceRatio());
                continue;
            }
            if (!withinEffectiveWindow(sub, bizLocalDate))
            {
                continue;
            }
            String group = StringUtils.isEmpty(sub.getReplaceGroup())
                    ? DEFAULT_REPLACE_GROUP : sub.getReplaceGroup().trim();
            byGroup.computeIfAbsent(group, g -> new ArrayList<>()).add(sub);
        }
        List<MaterialBomSubstituteGroupVO> result = new ArrayList<>(byGroup.size());
        for (Map.Entry<String, List<MaterialBomSubstitute>> entry : byGroup.entrySet())
        {
            List<MaterialBomSubstitute> members = entry.getValue();
            members.sort(Comparator.comparing(MaterialBomSubstitute::getPriority,
                    Comparator.nullsLast(Comparator.naturalOrder())));
            for (MaterialBomSubstitute member : members)
            {
                Material subMaterial = subMaterialMap.get(member.getSubMaterialId());
                if (subMaterial != null)
                {
                    member.setSubMaterialCode(subMaterial.getMaterialCode());
                    member.setSubMaterialName(subMaterial.getMaterialName());
                    member.setSubSpecModel(subMaterial.getSpecModel());
                }
            }
            MaterialBomSubstituteGroupVO groupVO = new MaterialBomSubstituteGroupVO();
            groupVO.setReplaceGroup(entry.getKey());
            groupVO.setMembers(members);
            result.add(groupVO);
        }
        return result;
    }

    /** 日粒度闭区间；effectiveDate/expireDate 为 NULL 视为该侧无界（长期有效口径） */
    private boolean withinEffectiveWindow(MaterialBomSubstitute sub, LocalDate bizLocalDate)
    {
        if (sub.getEffectiveDate() != null && bizLocalDate.isBefore(toLocalDate(sub.getEffectiveDate())))
        {
            return false;
        }
        return sub.getExpireDate() == null || !bizLocalDate.isAfter(toLocalDate(sub.getExpireDate()));
    }

    /** 用毫秒数换算，兼容 MyBatis 回填的 java.sql.Date（其 toInstant 会抛 UnsupportedOperationException） */
    private LocalDate toLocalDate(Date date)
    {
        return Instant.ofEpochMilli(date.getTime()).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    /** 单层用量 = 分子/分母/成品基准数量 × (1 + 损耗率/100)，毛需求 = 父级毛需求 × 单层用量 */
    private MaterialBomTreeNodeVO buildChildNodeInMemory(MaterialBomItem item,
                                                         BigDecimal parentBomBaseQty,
                                                         int currentLevel,
                                                         BigDecimal parentGrossQty,
                                                         Set<Long> ancestorSet,
                                                         Map<Long, MaterialBom> activeBomMap,
                                                         Map<Long, List<MaterialBomItem>> itemsByBomId)
    {
        Long childMatId = item.getChildMaterialId();
        if (ancestorSet.contains(childMatId))
        {
            throw new ServiceException("展开BOM时发现循环引用，物料ID: " + childMatId);
        }

        BigDecimal baseQty = (parentBomBaseQty == null || parentBomBaseQty.compareTo(BigDecimal.ZERO) <= 0)
                ? BigDecimal.ONE : parentBomBaseQty;
        BigDecimal num = item.getNumeratorQty() != null ? item.getNumeratorQty() : BigDecimal.ZERO;
        BigDecimal den = (item.getDenominatorQty() == null || item.getDenominatorQty().compareTo(BigDecimal.ZERO) <= 0)
                ? BigDecimal.ONE : item.getDenominatorQty();
        BigDecimal scrap = item.getScrapRate() != null ? item.getScrapRate() : BigDecimal.ZERO;

        BigDecimal ratioPerBase = num.divide(den, MC).divide(baseQty, MC);
        BigDecimal scrapFactor = BigDecimal.ONE.add(scrap.divide(HUNDRED, MC));
        BigDecimal unitUsage = ratioPerBase.multiply(scrapFactor, MC).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal nodeGrossQty = parentGrossQty.multiply(unitUsage, MC).setScale(SCALE, RoundingMode.HALF_UP);

        MaterialBomTreeNodeVO node = new MaterialBomTreeNodeVO();
        node.setLevel(currentLevel);
        node.setBomId(item.getBomId());
        node.setBomItemId(item.getId());
        node.setLineNo(item.getLineNo());
        node.setMaterialId(childMatId);
        node.setUnitId(item.getUnitId());
        node.setSupplyType(item.getSupplyType());
        node.setOperationSeq(item.getOperationSeq());
        node.setPositionNo(item.getPositionNo());
        node.setUnitUsagePerParent(unitUsage);
        node.setTotalGrossQty(nodeGrossQty);

        MaterialBom subBom = activeBomMap.get(childMatId);
        if (subBom != null)
        {
            node.setHasSubBom(true);
            Set<Long> nextAncestors = new HashSet<>(ancestorSet);
            nextAncestors.add(childMatId);
            List<MaterialBomItem> subItems = itemsByBomId.getOrDefault(subBom.getId(), Collections.emptyList());
            for (MaterialBomItem subItem : subItems)
            {
                node.getChildren().add(buildChildNodeInMemory(
                        subItem, subBom.getBaseQty(), currentLevel + 1, nodeGrossQty,
                        nextAncestors, activeBomMap, itemsByBomId));
            }
        }
        else
        {
            node.setHasSubBom(false);
        }
        return node;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaterialBomRequirementSummaryVO> calculateGrossRequirements(Long rootMaterialId,
                                                                             String bomType,
                                                                             BigDecimal targetQty)
    {
        MaterialBomTreeNodeVO rootTree = expandBomTree(rootMaterialId, bomType, targetQty);
        Map<Long, MaterialBomRequirementSummaryVO> summaryMap = new LinkedHashMap<>();
        for (MaterialBomTreeNodeVO child : rootTree.getChildren())
        {
            collectRequirements(child, summaryMap);
        }
        return new ArrayList<>(summaryMap.values());
    }

    /** 虚拟件（供应方式=3 且有下级 BOM）不落需求，穿透到下级子件 */
    private void collectRequirements(MaterialBomTreeNodeVO node,
                                     Map<Long, MaterialBomRequirementSummaryVO> summaryMap)
    {
        boolean isVirtualExpand = SUPPLY_TYPE_VIRTUAL.equals(node.getSupplyType()) && node.isHasSubBom();
        if (!isVirtualExpand)
        {
            MaterialBomRequirementSummaryVO summary = summaryMap.computeIfAbsent(node.getMaterialId(), matId -> {
                MaterialBomRequirementSummaryVO vo = new MaterialBomRequirementSummaryVO();
                vo.setMaterialId(matId);
                vo.setMaterialCode(node.getMaterialCode());
                vo.setMaterialName(node.getMaterialName());
                vo.setSpecModel(node.getSpecModel());
                vo.setUnitId(node.getUnitId());
                vo.setUnitName(node.getUnitName());
                vo.setSupplyType(node.getSupplyType());
                vo.setGrossQty(BigDecimal.ZERO);
                return vo;
            });
            summary.setGrossQty(summary.getGrossQty().add(node.getTotalGrossQty()).setScale(SCALE, RoundingMode.HALF_UP));
        }
        for (MaterialBomTreeNodeVO grandChild : node.getChildren())
        {
            collectRequirements(grandChild, summaryMap);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaterialBomWhereUsedVO> findWhereUsed(Long materialId, String bomType)
    {
        if (materialId == null)
        {
            return Collections.emptyList();
        }
        List<MaterialBomItem> items = bomItemMapper.selectList(new LambdaQueryWrapper<MaterialBomItem>()
                .eq(MaterialBomItem::getChildMaterialId, materialId)
                .orderByAsc(MaterialBomItem::getLineNo));
        if (items == null || items.isEmpty())
        {
            return Collections.emptyList();
        }
        List<Long> bomIds = items.stream().map(MaterialBomItem::getBomId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        List<MaterialBom> boms = bomMapper.selectByIds(bomIds);
        Map<Long, MaterialBom> bomMap = (boms == null || boms.isEmpty())
                ? Collections.emptyMap()
                : boms.stream().collect(Collectors.toMap(MaterialBom::getId, Function.identity(), (a, b) -> a));
        Map<Long, Material> materialMap = materialInfoFiller.loadMaterials(
                boms == null ? Collections.emptyList()
                        : boms.stream().map(MaterialBom::getParentMaterialId).collect(Collectors.toList()));
        Map<Long, String> unitMap = materialInfoFiller.loadUnitNames(
                items.stream().map(MaterialBomItem::getUnitId).collect(Collectors.toList()));

        List<MaterialBomWhereUsedVO> result = new ArrayList<>();
        for (MaterialBomItem item : items)
        {
            MaterialBom bom = bomMap.get(item.getBomId());
            // 逻辑删除的 BOM 查不到，直接跳过
            if (bom == null)
            {
                continue;
            }
            if (StringUtils.isNotEmpty(bomType) && !bomType.equals(bom.getBomType()))
            {
                continue;
            }
            MaterialBomWhereUsedVO vo = new MaterialBomWhereUsedVO();
            vo.setBomId(bom.getId());
            vo.setBomNo(bom.getBomNo());
            vo.setBomType(bom.getBomType());
            vo.setBomVersion(bom.getBomVersion());
            vo.setBomStatus(bom.getBomStatus());
            vo.setIsDefault(bom.getIsDefault());
            vo.setEffectiveTime(bom.getEffectiveTime());
            vo.setParentMaterialId(bom.getParentMaterialId());
            Material parent = materialMap.get(bom.getParentMaterialId());
            if (parent != null)
            {
                vo.setParentMaterialCode(parent.getMaterialCode());
                vo.setParentMaterialName(parent.getMaterialName());
                vo.setParentSpecModel(parent.getSpecModel());
            }
            vo.setBomItemId(item.getId());
            vo.setLineNo(item.getLineNo());
            vo.setNumeratorQty(item.getNumeratorQty());
            vo.setDenominatorQty(item.getDenominatorQty());
            vo.setScrapRate(item.getScrapRate());
            vo.setUnitId(item.getUnitId());
            vo.setUnitName(unitMap.get(item.getUnitId()));
            result.add(vo);
        }
        // 成品料号 -> BOM单号 -> 行号，前端直接按此顺序展示
        result.sort(Comparator
                .comparing((MaterialBomWhereUsedVO vo) -> StringUtils.isEmpty(vo.getParentMaterialCode())
                        ? "" : vo.getParentMaterialCode())
                .thenComparing(vo -> StringUtils.isEmpty(vo.getBomNo()) ? "" : vo.getBomNo())
                .thenComparing(vo -> vo.getLineNo() == null ? 0 : vo.getLineNo()));
        return result;
    }

    /** 同类型下所有「已发布 + 默认版本」的 BOM，按成品物料去重（effectiveTime 倒序取第一条） */
    private Map<Long, MaterialBom> loadActiveBomMap(String bomType)
    {
        List<MaterialBom> list = bomMapper.selectList(new LambdaQueryWrapper<MaterialBom>()
                .eq(StringUtils.isNotEmpty(bomType), MaterialBom::getBomType, bomType)
                .eq(MaterialBom::getBomStatus, BOM_STATUS_PUBLISHED)
                .eq(MaterialBom::getIsDefault, BOM_DEFAULT_YES)
                .orderByDesc(MaterialBom::getEffectiveTime));
        if (list == null || list.isEmpty())
        {
            return Collections.emptyMap();
        }
        Map<Long, MaterialBom> result = new HashMap<>(list.size());
        for (MaterialBom bom : list)
        {
            result.putIfAbsent(bom.getParentMaterialId(), bom);
        }
        return result;
    }

    private Map<Long, List<MaterialBomItem>> loadItemsByBomIds(List<Long> bomIds)
    {
        if (bomIds == null || bomIds.isEmpty())
        {
            return Collections.emptyMap();
        }
        List<MaterialBomItem> items = bomItemMapper.selectList(new LambdaQueryWrapper<MaterialBomItem>()
                .in(MaterialBomItem::getBomId, bomIds)
                .orderByAsc(MaterialBomItem::getLineNo));
        if (items == null || items.isEmpty())
        {
            return Collections.emptyMap();
        }
        return items.stream().collect(Collectors.groupingBy(MaterialBomItem::getBomId));
    }
}
