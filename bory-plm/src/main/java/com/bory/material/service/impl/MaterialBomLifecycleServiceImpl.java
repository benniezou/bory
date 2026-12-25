package com.bory.material.service.impl;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomEcnLog;
import com.bory.material.domain.MaterialBomItem;
import com.bory.material.domain.MaterialBomSubstitute;
import com.bory.material.mapper.MaterialBomEcnLogMapper;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.service.IMaterialBomEngineService;
import com.bory.material.service.IMaterialBomLifecycleService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.system.number.service.BusinessNumberService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * BOM 生命周期Service业务层处理
 * <p>
 * 三条硬约束：① 只有草稿允许改明细，已发布/已归档冻结；② 升版复制子件与替代料生成新草稿，
 * 并自动开一张待审 ECN；③ 发布在成品物料行锁内串行「归档旧默认版本 + 激活当前版本」，
 * 并把差异明细写回 ECN（无待审记录时补一条已通过的发布记录）。
 * 明细整表替换：先物理清掉旧替代料与旧子件，再插入新行，避免孤儿数据。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class MaterialBomLifecycleServiceImpl implements IMaterialBomLifecycleService
{
    private static final Logger log = LoggerFactory.getLogger(MaterialBomLifecycleServiceImpl.class);

    /** BOM状态：草稿 */
    private static final String BOM_STATUS_DRAFT = "0";

    /** BOM状态：审核中 */
    private static final String BOM_STATUS_AUDITING = "1";

    /** BOM状态：已发布 */
    private static final String BOM_STATUS_PUBLISHED = "2";

    /** BOM状态：已归档 */
    private static final String BOM_STATUS_ARCHIVED = "3";

    /** ECN审批状态：待审 */
    private static final String ECN_STATUS_PENDING = "0";

    /** ECN审批状态：通过 */
    private static final String ECN_STATUS_APPROVED = "1";

    /** 是否标志：是 */
    private static final String YES = "1";

    /** 是否标志：否 */
    private static final String NO = "0";

    /** 物料状态：正常 */
    private static final String MATERIAL_STATUS_NORMAL = "0";

    /** 供应方式：正常领料 */
    private static final String SUPPLY_TYPE_NORMAL = "1";

    /** 替代组默认编码 */
    private static final String DEFAULT_REPLACE_GROUP = "A";

    /** BOM 单号业务类型（sys_number_rule.business_type，V1 规则格式与旧编码中心一致） */
    private static final String RULE_BOM = "BOM";

    /** 版本号末位数字识别：前缀 + 数字，如 V1.0 -> V1.1 */
    private static final Pattern VERSION_MINOR_PATTERN = Pattern.compile("^(.*?)(\\d+)$");

    /** 行号自动编排起始值与步长 */
    private static final int LINE_NO_START = 10;

    /** 行号自动编排步长 */
    private static final int LINE_NO_STEP = 10;

    @Autowired
    private MaterialBomMapper bomMapper;

    @Autowired
    private MaterialBomItemMapper bomItemMapper;

    @Autowired
    private MaterialBomSubstituteMapper bomSubstituteMapper;

    @Autowired
    private MaterialBomEcnLogMapper bomEcnLogMapper;

    @Autowired
    private IMaterialBomEngineService bomEngineService;

    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private ObjectMapper objectMapper;

    /** 物料/单位字典读取（子件与替代料保存前校验存在性、状态与单位） */
    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveBomItemsControlled(Long bomId, List<MaterialBomItem> itemList, String operator)
    {
        MaterialBom bom = bomMapper.selectById(bomId);
        if (bom == null)
        {
            throw new ServiceException("BOM不存在，ID: " + bomId);
        }
        if (!BOM_STATUS_DRAFT.equals(bom.getBomStatus()))
        {
            throw new ServiceException("当前BOM非草稿状态，禁止修改明细，请先执行复制升版操作");
        }
        bomEngineService.validateNoCircularReference(bomId, itemList);
        // 子件/替代料物料校验必须在清旧行之前，失败时不发生任何破坏性操作
        assertItemMaterialsValid(itemList);

        // 整表替换：先把旧子件的替代料物理清掉，再清子件，避免孤儿行
        List<MaterialBomItem> oldItems = listItemsByBomId(bomId);
        if (!oldItems.isEmpty())
        {
            bomSubstituteMapper.delete(new LambdaQueryWrapper<MaterialBomSubstitute>()
                    .in(MaterialBomSubstitute::getBomItemId,
                            oldItems.stream().map(MaterialBomItem::getId).collect(Collectors.toList())));
        }
        bomItemMapper.delete(new LambdaQueryWrapper<MaterialBomItem>()
                .eq(MaterialBomItem::getBomId, bomId));

        if (itemList == null || itemList.isEmpty())
        {
            return;
        }
        Set<Integer> usedLineNos = itemList.stream()
                .map(MaterialBomItem::getLineNo)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        int autoLineNo = LINE_NO_START;
        Date now = new Date();
        try
        {
            for (MaterialBomItem item : itemList)
            {
                item.setId(null);
                item.setBomId(bomId);
                if (item.getLineNo() == null)
                {
                    while (usedLineNos.contains(autoLineNo))
                    {
                        autoLineNo += LINE_NO_STEP;
                    }
                    item.setLineNo(autoLineNo);
                    usedLineNos.add(autoLineNo);
                    autoLineNo += LINE_NO_STEP;
                }
                applyItemDefaults(item);
                item.setCreateBy(operator);
                item.setUpdateBy(operator);
                bomItemMapper.insert(item);
                saveSubstitutes(item, operator, now);
            }
        }
        catch (DuplicateKeyException e)
        {
            // 唯一索引兜底：uk_bom_line_no / uk_item_sub_mat
            throw new ServiceException("BOM子件行号重复，请检查行号设置后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upgradeBomVersion(Long sourceBomId, String newBomNo, String newVersion,
                                  String changeReason, String operator)
    {
        MaterialBom sourceBom = bomMapper.selectById(sourceBomId);
        if (sourceBom == null)
        {
            throw new ServiceException("源BOM不存在或已删除，ID: " + sourceBomId);
        }
        String targetVersion = StringUtils.isNotEmpty(newVersion)
                ? newVersion.trim()
                : generateNextVersion(sourceBom.getBomVersion());
        checkVersionNotDuplicate(sourceBom.getParentMaterialId(), sourceBom.getBomType(), targetVersion);

        Date now = new Date();
        MaterialBom newBom = new MaterialBom();
        // 主键由服务端预生成：编码日志可用 business_id 反查 BOM（Q062 切换统一编码中心）
        newBom.setId(IdWorker.getId());
        // 单号留空时由统一编码中心按 BOM 规则发号，不再用时间戳派生
        if (StringUtils.isNotEmpty(newBomNo))
        {
            newBom.setBomNo(newBomNo.trim());
        }
        else
        {
            Map<String, Object> numberContext = new HashMap<>(2);
            MdNumberAlignSupport.alignBeforeGenerate(businessNumberService, RULE_BOM, numberContext,
                    bomMapper::selectMaxBomSerial);
            newBom.setBomNo(businessNumberService.generate(RULE_BOM, numberContext, newBom.getId()));
        }
        newBom.setParentMaterialId(sourceBom.getParentMaterialId());
        newBom.setBomType(sourceBom.getBomType());
        newBom.setBomVersion(targetVersion);
        newBom.setBaseQty(sourceBom.getBaseQty());
        newBom.setIsDefault(NO);
        newBom.setBomStatus(BOM_STATUS_DRAFT);
        newBom.setEffectiveTime(null);
        newBom.setDelFlag(null);
        newBom.setRemark(StringUtils.isNotEmpty(changeReason)
                ? changeReason : "由版本[" + sourceBom.getBomVersion() + "]升版生成");
        newBom.setCreateBy(operator);
        newBom.setUpdateBy(operator);
        try
        {
            bomMapper.insert(newBom);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("新BOM单号或版本号已存在，请刷新后重试");
        }

        List<MaterialBomItem> sourceItems = listItemsByBomId(sourceBomId);
        if (!sourceItems.isEmpty())
        {
            List<Long> sourceItemIds = sourceItems.stream().map(MaterialBomItem::getId).collect(Collectors.toList());
            Map<Long, List<MaterialBomSubstitute>> subMapByItemId = bomSubstituteMapper.selectList(
                            new LambdaQueryWrapper<MaterialBomSubstitute>()
                                    .in(MaterialBomSubstitute::getBomItemId, sourceItemIds))
                    .stream().collect(Collectors.groupingBy(MaterialBomSubstitute::getBomItemId));

            for (MaterialBomItem srcItem : sourceItems)
            {
                MaterialBomItem copiedItem = new MaterialBomItem();
                copiedItem.setBomId(newBom.getId());
                copiedItem.setLineNo(srcItem.getLineNo());
                copiedItem.setChildMaterialId(srcItem.getChildMaterialId());
                copiedItem.setUnitId(srcItem.getUnitId());
                copiedItem.setNumeratorQty(srcItem.getNumeratorQty());
                copiedItem.setDenominatorQty(srcItem.getDenominatorQty());
                copiedItem.setScrapRate(srcItem.getScrapRate());
                copiedItem.setOperationSeq(srcItem.getOperationSeq());
                copiedItem.setPositionNo(srcItem.getPositionNo());
                copiedItem.setSupplyType(srcItem.getSupplyType());
                copiedItem.setCreateBy(operator);
                copiedItem.setUpdateBy(operator);
                bomItemMapper.insert(copiedItem);

                List<MaterialBomSubstitute> itemSubs = subMapByItemId.getOrDefault(srcItem.getId(), Collections.emptyList());
                for (MaterialBomSubstitute srcSub : itemSubs)
                {
                    MaterialBomSubstitute copiedSub = new MaterialBomSubstitute();
                    copiedSub.setBomItemId(copiedItem.getId());
                    copiedSub.setSubMaterialId(srcSub.getSubMaterialId());
                    copiedSub.setReplaceGroup(srcSub.getReplaceGroup());
                    copiedSub.setPriority(srcSub.getPriority());
                    copiedSub.setReplaceRatio(srcSub.getReplaceRatio());
                    copiedSub.setEffectiveDate(srcSub.getEffectiveDate());
                    copiedSub.setExpireDate(srcSub.getExpireDate());
                    copiedSub.setCreateBy(operator);
                    copiedSub.setUpdateBy(operator);
                    bomSubstituteMapper.insert(copiedSub);
                }
            }
        }

        String reason = StringUtils.isNotEmpty(changeReason)
                ? changeReason
                : String.format("版本升版：%s -> %s", sourceBom.getBomVersion(), targetVersion);

        MaterialBomEcnLog ecnLog = new MaterialBomEcnLog();
        ecnLog.setEcnNo(generateEcnNo(now));
        ecnLog.setParentMaterialId(sourceBom.getParentMaterialId());
        ecnLog.setSourceBomId(sourceBom.getId());
        ecnLog.setTargetBomId(newBom.getId());
        ecnLog.setChangeReason(reason);
        ecnLog.setChangeDetail(buildInitialUpgradeJson(sourceBom, newBom, sourceItems.size()));
        ecnLog.setApproveStatus(ECN_STATUS_PENDING);
        ecnLog.setCreateBy(operator);
        ecnLog.setUpdateBy(operator);
        bomEcnLogMapper.insert(ecnLog);

        return newBom.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publishBom(Long bomId, String operator)
    {
        MaterialBom targetBom = bomMapper.selectById(bomId);
        if (targetBom == null)
        {
            throw new ServiceException("BOM不存在或已删除，ID: " + bomId);
        }

        // 加成品物料行级锁，保证同一物料的 BOM 发布切换严格串行
        Long lockedMaterialId = bomMapper.lockParentMaterialForUpdate(targetBom.getParentMaterialId());
        if (lockedMaterialId == null)
        {
            throw new ServiceException("成品物料不存在或已删除，无法发布BOM");
        }

        // 锁定后重新读取最新状态校验
        targetBom = bomMapper.selectById(bomId);
        if (!BOM_STATUS_DRAFT.equals(targetBom.getBomStatus())
                && !BOM_STATUS_AUDITING.equals(targetBom.getBomStatus()))
        {
            throw new ServiceException(String.format(
                    "当前BOM状态[%s]不允许执行发布操作，仅支持草稿或审核中状态", targetBom.getBomStatus()));
        }

        List<MaterialBomItem> targetItems = listItemsByBomId(bomId);
        if (targetItems.isEmpty())
        {
            throw new ServiceException("BOM子件明细为空，无法发布生效");
        }
        bomEngineService.validateNoCircularReference(bomId, targetItems);

        MaterialBom previousPublishedBom = bomMapper.selectOne(new LambdaQueryWrapper<MaterialBom>()
                .eq(MaterialBom::getParentMaterialId, targetBom.getParentMaterialId())
                .eq(MaterialBom::getBomType, targetBom.getBomType())
                .eq(MaterialBom::getBomStatus, BOM_STATUS_PUBLISHED)
                .eq(MaterialBom::getIsDefault, YES)
                .ne(MaterialBom::getId, bomId)
                .last("LIMIT 1"));

        Date now = new Date();
        // 归档同一成品同类型下的旧默认版本
        bomMapper.update(null, new LambdaUpdateWrapper<MaterialBom>()
                .eq(MaterialBom::getParentMaterialId, targetBom.getParentMaterialId())
                .eq(MaterialBom::getBomType, targetBom.getBomType())
                .eq(MaterialBom::getBomStatus, BOM_STATUS_PUBLISHED)
                .ne(MaterialBom::getId, bomId)
                .set(MaterialBom::getBomStatus, BOM_STATUS_ARCHIVED)
                .set(MaterialBom::getIsDefault, NO)
                .set(MaterialBom::getUpdateBy, operator)
                .set(MaterialBom::getGmtModified, now));

        // 激活当前版本为唯一默认生效版本
        bomMapper.update(null, new LambdaUpdateWrapper<MaterialBom>()
                .eq(MaterialBom::getId, bomId)
                .set(MaterialBom::getBomStatus, BOM_STATUS_PUBLISHED)
                .set(MaterialBom::getIsDefault, YES)
                .set(MaterialBom::getEffectiveTime, now)
                .set(MaterialBom::getUpdateBy, operator)
                .set(MaterialBom::getGmtModified, now));

        List<MaterialBomItem> oldItems = previousPublishedBom != null
                ? listItemsByBomId(previousPublishedBom.getId())
                : Collections.emptyList();
        String diffJson = buildBomItemsDiffJson(previousPublishedBom, targetBom, oldItems, targetItems);

        MaterialBomEcnLog existingEcn = bomEcnLogMapper.selectOne(new LambdaQueryWrapper<MaterialBomEcnLog>()
                .eq(MaterialBomEcnLog::getTargetBomId, bomId)
                .eq(MaterialBomEcnLog::getApproveStatus, ECN_STATUS_PENDING)
                .orderByDesc(MaterialBomEcnLog::getGmtCreate)
                .last("LIMIT 1"));

        if (existingEcn != null)
        {
            existingEcn.setSourceBomId(previousPublishedBom != null
                    ? previousPublishedBom.getId() : existingEcn.getSourceBomId());
            existingEcn.setChangeDetail(diffJson);
            existingEcn.setApproveStatus(ECN_STATUS_APPROVED);
            existingEcn.setUpdateBy(operator);
            existingEcn.setGmtModified(now);
            bomEcnLogMapper.updateById(existingEcn);
        }
        else
        {
            MaterialBomEcnLog publishLog = new MaterialBomEcnLog();
            publishLog.setEcnNo(generateEcnNo(now));
            publishLog.setParentMaterialId(targetBom.getParentMaterialId());
            publishLog.setSourceBomId(previousPublishedBom != null ? previousPublishedBom.getId() : 0L);
            publishLog.setTargetBomId(targetBom.getId());
            publishLog.setChangeReason(previousPublishedBom != null
                    ? String.format("BOM版本发布替换：%s -> %s",
                            previousPublishedBom.getBomVersion(), targetBom.getBomVersion())
                    : String.format("首次发布BOM版本：%s", targetBom.getBomVersion()));
            publishLog.setChangeDetail(diffJson);
            publishLog.setApproveStatus(ECN_STATUS_APPROVED);
            publishLog.setCreateBy(operator);
            publishLog.setUpdateBy(operator);
            bomEcnLogMapper.insert(publishLog);
        }
    }

    @Override
    public List<MaterialBomEcnLog> listEcnLogsByParentMaterial(Long parentMaterialId)
    {
        return bomEcnLogMapper.selectList(new LambdaQueryWrapper<MaterialBomEcnLog>()
                .eq(MaterialBomEcnLog::getParentMaterialId, parentMaterialId)
                .orderByDesc(MaterialBomEcnLog::getGmtCreate));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void archiveBom(Long bomId, String operator)
    {
        MaterialBom targetBom = bomMapper.selectById(bomId);
        if (targetBom == null)
        {
            throw new ServiceException("BOM不存在或已删除，ID: " + bomId);
        }
        // 与发布共用成品物料行锁：归档与「归档旧默认+激活新版」不可交叉执行
        Long lockedMaterialId = bomMapper.lockParentMaterialForUpdate(targetBom.getParentMaterialId());
        if (lockedMaterialId == null)
        {
            throw new ServiceException("成品物料不存在或已删除，无法归档BOM");
        }
        targetBom = bomMapper.selectById(bomId);
        if (targetBom == null)
        {
            throw new ServiceException("BOM不存在或已删除，ID: " + bomId);
        }
        if (!BOM_STATUS_PUBLISHED.equals(targetBom.getBomStatus()))
        {
            throw new ServiceException(String.format(
                    "当前BOM状态[%s]不允许执行归档操作，仅已发布状态可归档（重复归档将被拒绝）",
                    targetBom.getBomStatus()));
        }
        // TODO(BORY-12-0132) 归档前「在用工单引用」校验需跨模块查询 bory-mes ProductionOrder.bom_id，
        // bory-plm 对业务模块无反向依赖先例（MaterialReferenceGuard SPI 按物料ID而非BOM ID匹配），
        // 新增该耦合需主会话裁定，本批先不拦截。

        Date now = new Date();
        // 条件更新兜并发：状态仍为已发布才落归档，同时摘掉默认版本标志
        int updated = bomMapper.update(null, new LambdaUpdateWrapper<MaterialBom>()
                .eq(MaterialBom::getId, bomId)
                .eq(MaterialBom::getBomStatus, BOM_STATUS_PUBLISHED)
                .set(MaterialBom::getBomStatus, BOM_STATUS_ARCHIVED)
                .set(MaterialBom::getIsDefault, NO)
                .set(MaterialBom::getUpdateBy, operator)
                .set(MaterialBom::getGmtModified, now));
        if (updated == 0)
        {
            throw new ServiceException("归档过程中BOM状态已发生变化，请刷新后重试");
        }
        writeStatusChangeEcnLog(targetBom, "ARCHIVE", BOM_STATUS_PUBLISHED, BOM_STATUS_ARCHIVED,
                String.format("手动归档已发布BOM版本：%s", targetBom.getBomVersion()), operator, now);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unarchiveBom(Long bomId, String operator)
    {
        MaterialBom targetBom = bomMapper.selectById(bomId);
        if (targetBom == null)
        {
            throw new ServiceException("BOM不存在或已删除，ID: " + bomId);
        }
        Long lockedMaterialId = bomMapper.lockParentMaterialForUpdate(targetBom.getParentMaterialId());
        if (lockedMaterialId == null)
        {
            throw new ServiceException("成品物料不存在或已删除，无法取消归档");
        }
        targetBom = bomMapper.selectById(bomId);
        if (targetBom == null)
        {
            throw new ServiceException("BOM不存在或已删除，ID: " + bomId);
        }
        if (!BOM_STATUS_ARCHIVED.equals(targetBom.getBomStatus()))
        {
            throw new ServiceException(String.format(
                    "当前BOM状态[%s]不允许执行取消归档操作，仅已归档状态可恢复", targetBom.getBomStatus()));
        }
        // 恢复目标态是「已发布+默认」，同成品同类型已有生效版本时直接拒绝，避免双生效
        Long publishedCount = bomMapper.selectCount(new LambdaQueryWrapper<MaterialBom>()
                .eq(MaterialBom::getParentMaterialId, targetBom.getParentMaterialId())
                .eq(MaterialBom::getBomType, targetBom.getBomType())
                .eq(MaterialBom::getBomStatus, BOM_STATUS_PUBLISHED)
                .ne(MaterialBom::getId, bomId));
        if (publishedCount != null && publishedCount > 0)
        {
            throw new ServiceException("该成品物料同类型下已有其它已发布BOM版本，请通过复制升版发布切换，不能直接取消归档");
        }

        Date now = new Date();
        int updated = bomMapper.update(null, new LambdaUpdateWrapper<MaterialBom>()
                .eq(MaterialBom::getId, bomId)
                .eq(MaterialBom::getBomStatus, BOM_STATUS_ARCHIVED)
                .set(MaterialBom::getBomStatus, BOM_STATUS_PUBLISHED)
                .set(MaterialBom::getIsDefault, YES)
                .set(MaterialBom::getUpdateBy, operator)
                .set(MaterialBom::getGmtModified, now));
        if (updated == 0)
        {
            throw new ServiceException("取消归档过程中BOM状态已发生变化，请刷新后重试");
        }
        writeStatusChangeEcnLog(targetBom, "UNARCHIVE", BOM_STATUS_ARCHIVED, BOM_STATUS_PUBLISHED,
                String.format("取消归档恢复已发布BOM版本：%s", targetBom.getBomVersion()), operator, now);
    }

    /** 归档/取消归档留痕：沿用发布链路的 ECN 记录范式（update_by + update_time + JSON 差异） */
    private void writeStatusChangeEcnLog(MaterialBom bom, String action, String fromStatus, String toStatus,
                                         String reason, String operator, Date now)
    {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("action", action);
        snapshot.put("bomVersion", bom.getBomVersion());
        snapshot.put("fromStatus", fromStatus);
        snapshot.put("toStatus", toStatus);

        MaterialBomEcnLog ecnLog = new MaterialBomEcnLog();
        ecnLog.setEcnNo(generateEcnNo(now));
        ecnLog.setParentMaterialId(bom.getParentMaterialId());
        ecnLog.setSourceBomId(bom.getId());
        ecnLog.setTargetBomId(bom.getId());
        ecnLog.setChangeReason(reason);
        ecnLog.setChangeDetail(toJsonSafe(snapshot));
        ecnLog.setApproveStatus(ECN_STATUS_APPROVED);
        ecnLog.setCreateBy(operator);
        ecnLog.setUpdateBy(operator);
        bomEcnLogMapper.insert(ecnLog);
    }

    /** 子件缺省值：配比 1/1、损耗 0、正常领料，与库端 default 保持一致 */
    /**
     * 子件与替代料的物料校验：存在性、正常态、子件基本单位与发料计量单位均在
     * 字典 erp_material_unit 中启用。避免保存出挂空的 BOM 明细。
     */
    private void assertItemMaterialsValid(List<MaterialBomItem> itemList)
    {
        if (itemList == null || itemList.isEmpty())
        {
            return;
        }
        List<Long> materialIds = new ArrayList<>();
        List<Long> unitIds = new ArrayList<>();
        for (MaterialBomItem item : itemList)
        {
            if (item == null)
            {
                continue;
            }
            materialIds.add(item.getChildMaterialId());
            unitIds.add(item.getUnitId());
            if (item.getSubstitutes() != null)
            {
                for (MaterialBomSubstitute substitute : item.getSubstitutes())
                {
                    if (substitute != null)
                    {
                        materialIds.add(substitute.getSubMaterialId());
                    }
                }
            }
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(
                materialIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList()));
        unitIds.addAll(materials.values().stream()
                .map(Material::getBaseUnitId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList()));
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(
                unitIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList()));

        int rowNo = 0;
        for (MaterialBomItem item : itemList)
        {
            rowNo++;
            if (item == null)
            {
                continue;
            }
            if (item.getChildMaterialId() == null)
            {
                throw new ServiceException("第 " + rowNo + " 行子件物料ID不能为空");
            }
            assertSubMaterialUsable("第 " + rowNo + " 行子件", materials.get(item.getChildMaterialId()), unitNames);
            if (item.getUnitId() == null)
            {
                throw new ServiceException("第 " + rowNo + " 行发料计量单位ID不能为空");
            }
            if (unitNames.get(item.getUnitId()) == null)
            {
                throw new ServiceException("第 " + rowNo + " 行发料计量单位无效，请从单位下拉中选择");
            }
            if (item.getSubstitutes() != null)
            {
                for (MaterialBomSubstitute substitute : item.getSubstitutes())
                {
                    if (substitute == null)
                    {
                        continue;
                    }
                    Material subMaterial = substitute.getSubMaterialId() == null
                            ? null : materials.get(substitute.getSubMaterialId());
                    assertSubMaterialUsable("第 " + rowNo + " 行替代料", subMaterial, unitNames);
                }
            }
        }
    }

    private void assertSubMaterialUsable(String label, Material material, Map<Long, String> unitNames)
    {
        if (material == null)
        {
            throw new ServiceException(label + "物料不存在或已删除");
        }
        if (!MATERIAL_STATUS_NORMAL.equals(material.getStatus()))
        {
            throw new ServiceException(String.format("%s物料【%s】已停用或淘汰，不允许加入BOM", label,
                    material.getMaterialCode()));
        }
        if (material.getBaseUnitId() == null || unitNames.get(material.getBaseUnitId()) == null)
        {
            throw new ServiceException(String.format("%s物料【%s】计量单位缺失或已停用，请先维护物料单位", label,
                    material.getMaterialCode()));
        }
    }

    private void applyItemDefaults(MaterialBomItem item)
    {
        if (item.getChildMaterialId() == null)
        {
            throw new ServiceException("子件物料ID不能为空");
        }
        if (item.getUnitId() == null)
        {
            throw new ServiceException("发料计量单位ID不能为空");
        }
        item.setNumeratorQty(item.getNumeratorQty() == null ? BigDecimal.ONE : item.getNumeratorQty());
        item.setDenominatorQty(item.getDenominatorQty() == null ? BigDecimal.ONE : item.getDenominatorQty());
        item.setScrapRate(item.getScrapRate() == null ? BigDecimal.ZERO : item.getScrapRate());
        if (item.getNumeratorQty().compareTo(BigDecimal.ZERO) <= 0
                || item.getDenominatorQty().compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("用量分子与分母必须大于0");
        }
        if (item.getScrapRate().compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("损耗率不能为负数");
        }
        item.setSupplyType(StringUtils.isEmpty(item.getSupplyType())
                ? SUPPLY_TYPE_NORMAL : item.getSupplyType());
        if (!"1".equals(item.getSupplyType()) && !"2".equals(item.getSupplyType())
                && !"3".equals(item.getSupplyType()) && !"4".equals(item.getSupplyType()))
        {
            throw new ServiceException("供应方式只能是1（正常领料）、2（倒冲扣料）、3（虚拟件展开）或4（客供料）");
        }
        item.setOperationSeq(StringUtils.trimToNull(item.getOperationSeq()));
        item.setPositionNo(StringUtils.trimToNull(item.getPositionNo()));
        item.setRemark(StringUtils.trimToNull(item.getRemark()));
    }

    /** 替代料整表保存：生效日期必填（库端 NOT NULL），组、优先级、系数缺省 A/递增/1 */
    private void saveSubstitutes(MaterialBomItem item, String operator, Date effectiveDate)
    {
        List<MaterialBomSubstitute> substitutes = item.getSubstitutes();
        if (substitutes == null || substitutes.isEmpty())
        {
            return;
        }
        Set<Long> seenMaterialIds = new HashSet<>();
        int autoPriority = 1;
        for (MaterialBomSubstitute substitute : substitutes)
        {
            if (substitute.getSubMaterialId() == null)
            {
                throw new ServiceException("替代物料ID不能为空");
            }
            if (!seenMaterialIds.add(substitute.getSubMaterialId()))
            {
                throw new ServiceException("同一子件行下替代物料不能重复: " + substitute.getSubMaterialId());
            }
            substitute.setId(null);
            substitute.setBomItemId(item.getId());
            substitute.setReplaceGroup(StringUtils.isEmpty(substitute.getReplaceGroup())
                    ? DEFAULT_REPLACE_GROUP : substitute.getReplaceGroup().trim());
            substitute.setPriority(substitute.getPriority() == null ? autoPriority : substitute.getPriority());
            autoPriority++;
            substitute.setReplaceRatio(substitute.getReplaceRatio() == null
                    ? BigDecimal.ONE : substitute.getReplaceRatio());
            if (substitute.getReplaceRatio().compareTo(BigDecimal.ZERO) <= 0)
            {
                throw new ServiceException("替代用量系数必须大于0");
            }
            substitute.setEffectiveDate(substitute.getEffectiveDate() == null
                    ? effectiveDate : substitute.getEffectiveDate());
            if (substitute.getExpireDate() != null
                    && substitute.getEffectiveDate().after(substitute.getExpireDate()))
            {
                throw new ServiceException("替代料失效日期不能早于生效日期");
            }
            substitute.setRemark(StringUtils.trimToNull(substitute.getRemark()));
            substitute.setCreateBy(operator);
            substitute.setUpdateBy(operator);
            bomSubstituteMapper.insert(substitute);
        }
    }

    /** 升版初始快照：此时新草稿与源版本明细一致，差异等发布时再算 */
    private String buildInitialUpgradeJson(MaterialBom src, MaterialBom target, int itemCount)
    {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("action", "UPGRADE_DRAFT_CREATED");
        snapshot.put("fromVersion", src.getBomVersion());
        snapshot.put("toVersion", target.getBomVersion());
        snapshot.put("copiedItemCount", itemCount);
        return toJsonSafe(snapshot);
    }

    /** 发布差异：按行号对比新增/删除/修改，前端解析成时间线展示 */
    private String buildBomItemsDiffJson(MaterialBom oldBom, MaterialBom newBom,
                                         List<MaterialBomItem> oldItems, List<MaterialBomItem> newItems)
    {
        Map<Integer, MaterialBomItem> oldMap = oldItems.stream()
                .collect(Collectors.toMap(MaterialBomItem::getLineNo, Function.identity(), (a, b) -> a));
        Map<Integer, MaterialBomItem> newMap = newItems.stream()
                .collect(Collectors.toMap(MaterialBomItem::getLineNo, Function.identity(), (a, b) -> a));

        List<Map<String, Object>> addedList = new ArrayList<>();
        List<Map<String, Object>> removedList = new ArrayList<>();
        List<Map<String, Object>> modifiedList = new ArrayList<>();

        for (MaterialBomItem newItem : newItems)
        {
            Integer lineNo = newItem.getLineNo();
            MaterialBomItem oldItem = oldMap.get(lineNo);
            if (oldItem == null)
            {
                Map<String, Object> added = new LinkedHashMap<>();
                added.put("lineNo", lineNo);
                added.put("childMaterialId", newItem.getChildMaterialId());
                added.put("numeratorQty", newItem.getNumeratorQty());
                added.put("denominatorQty", newItem.getDenominatorQty());
                added.put("scrapRate", newItem.getScrapRate());
                added.put("positionNo", newItem.getPositionNo());
                addedList.add(added);
            }
            else
            {
                List<String> changes = compareItemFields(oldItem, newItem);
                if (!changes.isEmpty())
                {
                    Map<String, Object> modified = new LinkedHashMap<>();
                    modified.put("lineNo", lineNo);
                    modified.put("oldChildMaterialId", oldItem.getChildMaterialId());
                    modified.put("newChildMaterialId", newItem.getChildMaterialId());
                    modified.put("changes", changes);
                    modifiedList.add(modified);
                }
            }
        }

        for (MaterialBomItem oldItem : oldItems)
        {
            if (!newMap.containsKey(oldItem.getLineNo()))
            {
                Map<String, Object> removed = new LinkedHashMap<>();
                removed.put("lineNo", oldItem.getLineNo());
                removed.put("childMaterialId", oldItem.getChildMaterialId());
                removed.put("numeratorQty", oldItem.getNumeratorQty());
                removed.put("denominatorQty", oldItem.getDenominatorQty());
                removedList.add(removed);
            }
        }

        Map<String, Object> diffRoot = new LinkedHashMap<>();
        diffRoot.put("fromVersion", oldBom != null ? oldBom.getBomVersion() : "NONE");
        diffRoot.put("toVersion", newBom.getBomVersion());
        diffRoot.put("summary", String.format("新增 %d 行，删除 %d 行，修改 %d 行",
                addedList.size(), removedList.size(), modifiedList.size()));
        diffRoot.put("added", addedList);
        diffRoot.put("removed", removedList);
        diffRoot.put("modified", modifiedList);
        return toJsonSafe(diffRoot);
    }

    private List<String> compareItemFields(MaterialBomItem oldItem, MaterialBomItem newItem)
    {
        List<String> diffs = new ArrayList<>();
        if (!Objects.equals(oldItem.getChildMaterialId(), newItem.getChildMaterialId()))
        {
            diffs.add(String.format("子件物料: %d -> %d", oldItem.getChildMaterialId(), newItem.getChildMaterialId()));
        }
        if (compareDecimal(oldItem.getNumeratorQty(), newItem.getNumeratorQty()) != 0
                || compareDecimal(oldItem.getDenominatorQty(), newItem.getDenominatorQty()) != 0)
        {
            diffs.add(String.format("用量配比: %s/%s -> %s/%s",
                    oldItem.getNumeratorQty(), oldItem.getDenominatorQty(),
                    newItem.getNumeratorQty(), newItem.getDenominatorQty()));
        }
        if (compareDecimal(oldItem.getScrapRate(), newItem.getScrapRate()) != 0)
        {
            diffs.add(String.format("损耗率: %s%% -> %s%%", oldItem.getScrapRate(), newItem.getScrapRate()));
        }
        if (!Objects.equals(oldItem.getSupplyType(), newItem.getSupplyType()))
        {
            diffs.add(String.format("供应方式: %s -> %s", oldItem.getSupplyType(), newItem.getSupplyType()));
        }
        if (!Objects.equals(oldItem.getOperationSeq(), newItem.getOperationSeq()))
        {
            diffs.add(String.format("工序: %s -> %s", oldItem.getOperationSeq(), newItem.getOperationSeq()));
        }
        if (!Objects.equals(oldItem.getPositionNo(), newItem.getPositionNo()))
        {
            diffs.add(String.format("位号: %s -> %s", oldItem.getPositionNo(), newItem.getPositionNo()));
        }
        return diffs;
    }

    private int compareDecimal(BigDecimal a, BigDecimal b)
    {
        BigDecimal valA = a != null ? a : BigDecimal.ZERO;
        BigDecimal valB = b != null ? b : BigDecimal.ZERO;
        return valA.compareTo(valB);
    }

    private List<MaterialBomItem> listItemsByBomId(Long bomId)
    {
        return bomItemMapper.selectList(new LambdaQueryWrapper<MaterialBomItem>()
                .eq(MaterialBomItem::getBomId, bomId)
                .orderByAsc(MaterialBomItem::getLineNo));
    }

    /** 同一成品物料 + BOM 类型下版本号唯一（库端 uk_mat_type_ver 兜底） */
    private void checkVersionNotDuplicate(Long parentMaterialId, String bomType, String version)
    {
        Long count = bomMapper.selectCount(new LambdaQueryWrapper<MaterialBom>()
                .eq(MaterialBom::getParentMaterialId, parentMaterialId)
                .eq(MaterialBom::getBomType, bomType)
                .eq(MaterialBom::getBomVersion, version));
        if (count != null && count > 0)
        {
            throw new ServiceException("该物料及BOM类型下已存在版本号: " + version);
        }
    }

    /** 版本号末位数字自增：V1.0 -> V1.1；无数字后缀时追加 _V2 */
    private String generateNextVersion(String currentVersion)
    {
        if (StringUtils.isEmpty(currentVersion))
        {
            return "V1.0";
        }
        Matcher matcher = VERSION_MINOR_PATTERN.matcher(currentVersion.trim());
        if (matcher.matches())
        {
            String prefix = matcher.group(1);
            int nextNum = Integer.parseInt(matcher.group(2)) + 1;
            return prefix + nextNum;
        }
        return currentVersion + "_V2";
    }

    /** ECN 单号：ECN + 时间戳 + 3 位随机数 */
    private String generateEcnNo(Date now)
    {
        String timePart = new SimpleDateFormat("yyyyMMddHHmmss").format(now);
        int random = new Random().nextInt(900) + 100;
        return "ECN" + timePart + random;
    }

    /** JSON 序列化失败不阻断主流程，差异字段降级为错误占位 */
    private String toJsonSafe(Object obj)
    {
        try
        {
            return objectMapper.writeValueAsString(obj);
        }
        catch (JacksonException e)
        {
            log.warn("BOM 生命周期快照 JSON 序列化失败，降级为错误占位：type={}",
                    obj == null ? "null" : obj.getClass().getName(), e);
            return "{\"error\":\"JSON序列化失败\"}";
        }
    }
}
