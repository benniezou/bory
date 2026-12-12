package com.bory.material.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.UpdateFieldUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomEcnLog;
import com.bory.material.domain.MaterialBomItem;
import com.bory.material.domain.MaterialBomSubstitute;
import com.bory.material.mapper.MaterialBomEcnLogMapper;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.IMaterialBomService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;

/**
 * BOM 主表Service业务层处理
 * <p>
 * 新增只建草稿，单号由编码中心按 BOM 规则发号；只有草稿允许改主表字段与删除，
 * 已发布/已归档版本一律冻结（升版走生命周期服务）。删除时主表逻辑删除，
 * 子件与替代料物理清理，避免留下孤儿行。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class MaterialBomServiceImpl extends ServiceImpl<MaterialBomMapper, MaterialBom> implements IMaterialBomService
{
    /** BOM 单号业务类型（sys_number_rule.business_type，V1 规则格式与旧编码中心一致） */
    private static final String RULE_BOM = "BOM";

    /** BOM类型：制造BOM */
    private static final String BOM_TYPE_MANUFACTURE = "1";

    /** 初始版本号 */
    private static final String VERSION_INITIAL = "V1.0";

    /** BOM状态：草稿 */
    private static final String BOM_STATUS_DRAFT = "0";

    /** BOM状态：已发布 */
    private static final String BOM_STATUS_PUBLISHED = "2";

    /** 是否标志：是 */
    private static final String YES = "1";

    /** 是否标志：否 */
    private static final String NO = "0";

    /** 物料状态：淘汰 */
    private static final String MATERIAL_STATUS_OBSOLETE = "2";

    @Autowired
    private MaterialBomMapper bomMapper;

    @Autowired
    private MaterialBomItemMapper bomItemMapper;

    @Autowired
    private MaterialBomSubstituteMapper bomSubstituteMapper;

    @Autowired
    private MaterialBomEcnLogMapper bomEcnLogMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private ISysDeleteLogService deleteLogService;

    @Override
    public MaterialBom selectBomById(Long id)
    {
        MaterialBom bom = bomMapper.selectById(id);
        if (bom == null)
        {
            return null;
        }
        List<MaterialBomItem> items = listItemsByBomId(id);
        if (!items.isEmpty())
        {
            List<Long> itemIds = items.stream().map(MaterialBomItem::getId).collect(Collectors.toList());
            Map<Long, List<MaterialBomSubstitute>> subMapByItemId = bomSubstituteMapper.selectList(
                    new LambdaQueryWrapper<MaterialBomSubstitute>()
                            .in(MaterialBomSubstitute::getBomItemId, itemIds)
                            .orderByAsc(MaterialBomSubstitute::getPriority))
                    .stream().collect(Collectors.groupingBy(MaterialBomSubstitute::getBomItemId));
            for (MaterialBomItem item : items)
            {
                item.setSubstitutes(subMapByItemId.getOrDefault(item.getId(), Collections.emptyList()));
            }
        }
        bom.setItems(items);
        fillParentMaterials(List.of(bom));
        fillItemMaterials(items);
        return bom;
    }

    @Override
    public MaterialBom selectDefaultPublishedBom(Long parentMaterialId)
    {
        if (parentMaterialId == null)
        {
            return null;
        }
        List<MaterialBom> candidates = bomMapper.selectList(new LambdaQueryWrapper<MaterialBom>()
                .eq(MaterialBom::getParentMaterialId, parentMaterialId)
                .eq(MaterialBom::getBomType, BOM_TYPE_MANUFACTURE)
                .eq(MaterialBom::getBomStatus, BOM_STATUS_PUBLISHED)
                .eq(MaterialBom::getIsDefault, YES)
                .orderByDesc(MaterialBom::getEffectiveTime)
                .orderByDesc(MaterialBom::getId)
                .last("LIMIT 1"));
        if (candidates == null || candidates.isEmpty())
        {
            return null;
        }
        return selectBomById(candidates.get(0).getId());
    }

    @Override
    public IPage<MaterialBom> selectBomPage(Page<MaterialBom> page, MaterialBom bom)
    {
        IPage<MaterialBom> result = bomMapper.selectPage(page, bomWrapper(bom));
        fillParentMaterials(result.getRecords());
        return result;
    }

    /** 条件构造只此一份：单号模糊，成品物料/类型/状态精确，按创建时间倒序 */
    private LambdaQueryWrapper<MaterialBom> bomWrapper(MaterialBom bom)
    {
        MaterialBom query = bom == null ? new MaterialBom() : bom;
        return new LambdaQueryWrapper<MaterialBom>()
                .like(StringUtils.isNotEmpty(query.getBomNo()), MaterialBom::getBomNo, query.getBomNo())
                .eq(query.getParentMaterialId() != null, MaterialBom::getParentMaterialId, query.getParentMaterialId())
                .eq(StringUtils.isNotEmpty(query.getBomType()), MaterialBom::getBomType, query.getBomType())
                .eq(StringUtils.isNotEmpty(query.getBomStatus()), MaterialBom::getBomStatus, query.getBomStatus())
                .orderByDesc(MaterialBom::getGmtCreate);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertBom(MaterialBom bom)
    {
        // 主键由服务端预生成（忽略前端入参）：编码日志可用 business_id 反查 BOM（Q062 切换统一编码中心）
        bom.setId(IdWorker.getId());
        bom.setDelFlag(null);
        // 单号只能由编码中心发号，前端传入的值不作数
        bom.setBomNo(null);
        bom.setItems(null);
        // 新增只建草稿：状态、默认版本、生效时间一律由服务端决定
        bom.setBomStatus(BOM_STATUS_DRAFT);
        bom.setIsDefault(NO);
        bom.setEffectiveTime(null);
        applyCreateDefaults(bom);
        validateParentMaterial(bom.getParentMaterialId());
        checkVersionNotDuplicate(null, bom.getParentMaterialId(), bom.getBomType(), bom.getBomVersion());
        Map<String, Object> numberContext = new HashMap<>(2);
        MdNumberAlignSupport.alignBeforeGenerate(businessNumberService, RULE_BOM, numberContext,
                bomMapper::selectMaxBomSerial);
        bom.setBomNo(businessNumberService.generate(RULE_BOM, numberContext, bom.getId()));
        fillAudit(bom, true);
        try
        {
            return bomMapper.insert(bom);
        }
        catch (DuplicateKeyException e)
        {
            // 唯一索引兜底并发：uk_bom_no / uk_mat_type_ver
            throw new ServiceException("BOM单号或版本号已存在，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateBom(MaterialBom bom)
    {
        if (bom.getId() == null)
        {
            throw new ServiceException("BOM主键ID不能为空");
        }
        MaterialBom existing = bomMapper.selectById(bom.getId());
        if (existing == null)
        {
            throw new ServiceException("BOM不存在或已删除");
        }
        if (!BOM_STATUS_DRAFT.equals(existing.getBomStatus()))
        {
            throw new ServiceException("仅草稿状态允许修改BOM，已发布/已归档版本请执行复制升版");
        }
        // 空串 = 显式清空：必须在 normalizeBaseFields 把空串吞成 null 之前记下来（DEF-019）
        boolean clearRemark = UpdateFieldUtils.isClearIntent(bom.getRemark());
        normalizeBaseFields(bom);
        if (StringUtils.isNotEmpty(bom.getBomType()) && !isValidBomType(bom.getBomType()))
        {
            throw new ServiceException("BOM类型只能是1（制造BOM）、2（工程BOM）或3（成本BOM）");
        }
        if (bom.getBaseQty() != null && bom.getBaseQty().compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("基准产出数量必须大于0");
        }
        if (bom.getBomVersion() != null && StringUtils.isBlank(bom.getBomVersion()))
        {
            throw new ServiceException("版本号不能为空");
        }
        // 编码、成品物料、状态、默认标志、生效时间不允许通过修改接口变更
        bom.setBomNo(null);
        bom.setParentMaterialId(null);
        bom.setBomStatus(null);
        bom.setIsDefault(null);
        bom.setEffectiveTime(null);
        bom.setDelFlag(null);
        bom.setItems(null);
        if (bom.getBomVersion() != null)
        {
            // 类型或版本任一变更都要重新做唯一性校验，排除自身
            String targetType = StringUtils.isNotEmpty(bom.getBomType()) ? bom.getBomType() : existing.getBomType();
            String targetVersion = StringUtils.isNotEmpty(bom.getBomVersion()) ? bom.getBomVersion() : existing.getBomVersion();
            checkVersionNotDuplicate(bom.getId(), existing.getParentMaterialId(), targetType, targetVersion);
        }
        fillAudit(bom, false);
        try
        {
            int rows = bomMapper.updateById(bom);
            if (clearRemark)
            {
                // updateById 跳过 null 字段，清空意图得单独落一条 SET remark = NULL（DEF-019）
                bomMapper.update(null, Wrappers.<MaterialBom>lambdaUpdate()
                        .set(MaterialBom::getRemark, null)
                        .eq(MaterialBom::getId, bom.getId()));
            }
            return rows;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("版本号已存在，请检查后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteBomByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        List<Long> idList = List.of(ids);
        List<MaterialBom> boms = bomMapper.selectByIds(idList);
        if (boms.size() != idList.size())
        {
            throw new ServiceException("部分BOM不存在或已删除，请刷新后重试");
        }
        for (MaterialBom bom : boms)
        {
            if (!BOM_STATUS_DRAFT.equals(bom.getBomStatus()))
            {
                throw new ServiceException(String.format("BOM[%s]非草稿状态，禁止删除", bom.getBomNo()));
            }
        }
        for (MaterialBom bom : boms)
        {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", bom.getId());
            snapshot.put("bomNo", bom.getBomNo());
            snapshot.put("parentMaterialId", bom.getParentMaterialId());
            snapshot.put("bomVersion", bom.getBomVersion());
            snapshot.put("bomStatus", bom.getBomStatus());
            deleteLogService.record("MD", "BOM", bom.getId(), bom.getBomNo(), snapshot, null, null);
        }
        // 子表没有 del_flag：替代料、子件按 BOM 物理清理；主表走逻辑删除
        List<MaterialBomItem> items = bomItemMapper.selectList(new LambdaQueryWrapper<MaterialBomItem>()
                .in(MaterialBomItem::getBomId, idList));
        if (!items.isEmpty())
        {
            bomSubstituteMapper.delete(new LambdaQueryWrapper<MaterialBomSubstitute>()
                    .in(MaterialBomSubstitute::getBomItemId,
                            items.stream().map(MaterialBomItem::getId).collect(Collectors.toList())));
        }
        bomItemMapper.delete(new LambdaQueryWrapper<MaterialBomItem>()
                .in(MaterialBomItem::getBomId, idList));
        return bomMapper.deleteByIds(idList);
    }

    @Override
    public List<MaterialBomEcnLog> selectEcnLogsByParentMaterial(Long parentMaterialId)
    {
        return bomEcnLogMapper.selectList(new LambdaQueryWrapper<MaterialBomEcnLog>()
                .eq(MaterialBomEcnLog::getParentMaterialId, parentMaterialId)
                .orderByDesc(MaterialBomEcnLog::getGmtCreate));
    }

    /** 批量填充成品的料号/品名/规格，避免页面只看到成品ID */
    private void fillParentMaterials(List<MaterialBom> boms)
    {
        if (boms == null || boms.isEmpty())
        {
            return;
        }
        Map<Long, Material> materialMap = materialInfoFiller.loadMaterials(
                boms.stream().map(MaterialBom::getParentMaterialId).collect(Collectors.toList()));
        if (materialMap.isEmpty())
        {
            return;
        }
        for (MaterialBom item : boms)
        {
            Material material = materialMap.get(item.getParentMaterialId());
            if (material == null)
            {
                continue;
            }
            item.setParentMaterialCode(material.getMaterialCode());
            item.setParentMaterialName(material.getMaterialName());
            item.setParentSpecModel(material.getSpecModel());
        }
    }

    /** 批量填充子件与替代料的料号/品名/规格、发料单位名 */
    private void fillItemMaterials(List<MaterialBomItem> items)
    {
        if (items == null || items.isEmpty())
        {
            return;
        }
        List<Long> materialIds = new ArrayList<>();
        for (MaterialBomItem item : items)
        {
            materialIds.add(item.getChildMaterialId());
            if (item.getSubstitutes() != null)
            {
                for (MaterialBomSubstitute sub : item.getSubstitutes())
                {
                    materialIds.add(sub.getSubMaterialId());
                }
            }
        }
        Map<Long, Material> materialMap = materialInfoFiller.loadMaterials(materialIds);
        Map<Long, String> unitMap = materialInfoFiller.loadUnitNames(
                items.stream().map(MaterialBomItem::getUnitId).collect(Collectors.toList()));
        for (MaterialBomItem item : items)
        {
            Material child = materialMap.get(item.getChildMaterialId());
            if (child != null)
            {
                item.setChildMaterialCode(child.getMaterialCode());
                item.setChildMaterialName(child.getMaterialName());
                item.setChildSpecModel(child.getSpecModel());
            }
            item.setChildUnitName(unitMap.get(item.getUnitId()));
            if (item.getSubstitutes() == null)
            {
                continue;
            }
            for (MaterialBomSubstitute sub : item.getSubstitutes())
            {
                Material subMaterial = materialMap.get(sub.getSubMaterialId());
                if (subMaterial == null)
                {
                    continue;
                }
                sub.setSubMaterialCode(subMaterial.getMaterialCode());
                sub.setSubMaterialName(subMaterial.getMaterialName());
                sub.setSubSpecModel(subMaterial.getSpecModel());
            }
        }
    }

    /** 子件明细按行号升序，替代料按优先级升序 */
    private List<MaterialBomItem> listItemsByBomId(Long bomId)
    {
        return bomItemMapper.selectList(new LambdaQueryWrapper<MaterialBomItem>()
                .eq(MaterialBomItem::getBomId, bomId)
                .orderByAsc(MaterialBomItem::getLineNo));
    }

    /** 成品物料必须存在且未淘汰 */
    private void validateParentMaterial(Long parentMaterialId)
    {
        if (parentMaterialId == null)
        {
            throw new ServiceException("成品料号不能为空");
        }
        Material parent = materialMapper.selectById(parentMaterialId);
        if (parent == null)
        {
            throw new ServiceException("成品物料不存在或已删除");
        }
        if (MATERIAL_STATUS_OBSOLETE.equals(parent.getStatus()))
        {
            throw new ServiceException("成品物料已淘汰，不允许创建BOM");
        }
    }

    /** 版本号在同一成品物料 + BOM 类型下唯一；excludeId 用于修改/升版时排除自身 */
    private void checkVersionNotDuplicate(Long excludeId, Long parentMaterialId, String bomType, String version)
    {
        Long count = bomMapper.selectCount(new LambdaQueryWrapper<MaterialBom>()
                .eq(MaterialBom::getParentMaterialId, parentMaterialId)
                .eq(MaterialBom::getBomType, bomType)
                .eq(MaterialBom::getBomVersion, version)
                .ne(excludeId != null, MaterialBom::getId, excludeId));
        if (count != null && count > 0)
        {
            throw new ServiceException("该物料及BOM类型下已存在版本号: " + version);
        }
    }

    /** 去噪与空串归一：单值列留空统一落 null */
    private void normalizeBaseFields(MaterialBom bom)
    {
        bom.setBomType(StringUtils.trimToNull(bom.getBomType()));
        bom.setBomVersion(StringUtils.trimToNull(bom.getBomVersion()));
        bom.setRemark(StringUtils.trimToNull(bom.getRemark()));
    }

    /** 新增时的列默认值：与库端 default 保持一致 */
    private void applyCreateDefaults(MaterialBom bom)
    {
        bom.setBomType(StringUtils.isEmpty(bom.getBomType()) ? BOM_TYPE_MANUFACTURE : bom.getBomType());
        bom.setBomVersion(StringUtils.isEmpty(bom.getBomVersion()) ? VERSION_INITIAL : bom.getBomVersion());
        bom.setBaseQty(bom.getBaseQty() == null || bom.getBaseQty().compareTo(BigDecimal.ZERO) <= 0
                ? BigDecimal.ONE : bom.getBaseQty());
        if (!isValidBomType(bom.getBomType()))
        {
            throw new ServiceException("BOM类型只能是1（制造BOM）、2（工程BOM）或3（成本BOM）");
        }
    }

    private boolean isValidBomType(String bomType)
    {
        return "1".equals(bomType) || "2".equals(bomType) || "3".equals(bomType);
    }

    private void fillAudit(MaterialBom bom, boolean insert)
    {
        String operator = SecurityUtils.getUsername();
        bom.setUpdateBy(operator);
        if (insert)
        {
            bom.setCreateBy(operator);
        }
    }
}
