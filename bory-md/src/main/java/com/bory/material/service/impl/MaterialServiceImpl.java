package com.bory.material.service.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.UpdateFieldUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomItem;
import com.bory.material.domain.MaterialBomSubstitute;
import com.bory.material.domain.MaterialDrawing;
import com.bory.material.domain.vo.MaterialCategoryOptionVO;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.mapper.MaterialDrawingMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.IMaterialService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.material.service.MaterialReferenceGuard;
import com.bory.system.mapper.SysDictDataMapper;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.ISysDeleteLogService;

/**
 * 物料主档Service业务层处理
 * <p>
 * 物料编码由编码中心按 MATERIAL 规则发号（取号即占号，保存失败也不回退），
 * 前端传入的编码一律忽略；分类取字典 erp_material_category 的 dict_code，未填时落 0 表示未分类，
 * 非 0 分类保存前校验必须是字典中启用中的项；基本单位同理校验字典 erp_material_unit。
 * 被 BOM 引用的物料禁止删除：成品、子件、替代料任一引用即拦截，避免 BOM 悬挂；
 * 业务引用（库存余额、未完结单据）经 {@link MaterialReferenceGuard} 注册表检查，
 * 存在引用时删除与基本单位变更一并拦截。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class MaterialServiceImpl extends ServiceImpl<MaterialMapper, Material> implements IMaterialService
{
    /** 物料编码规则标识（sys_code_rule.rule_code） */
    private static final String RULE_MATERIAL = "MATERIAL";

    /** 物料分类字典（material.category_id 存其 dict_code） */
    private static final String DICT_MATERIAL_CATEGORY = "erp_material_category";

    /** 物料单位字典（material.base_unit_id 存其 dict_code） */
    private static final String DICT_MATERIAL_UNIT = "erp_material_unit";

    /** 字典状态：正常 */
    private static final String DICT_STATUS_NORMAL = "0";

    /** 未分类占位值：category_id 为 NOT NULL 且无库端默认值 */
    private static final Long UNCATEGORIZED = 0L;

    /** 物料属性：原材料 */
    private static final String TYPE_RAW = "1";

    /** 物料状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 物料状态：淘汰 */
    private static final String STATUS_OBSOLETE = "2";

    /** 是否标志：否 */
    private static final String NO = "0";

    /** 是否标志：是 */
    private static final String YES = "1";

    /** 物料选择器上限 */
    private static final int OPTION_LIMIT = 200;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private MaterialBomMapper bomMapper;

    @Autowired
    private MaterialBomItemMapper bomItemMapper;

    @Autowired
    private MaterialBomSubstituteMapper bomSubstituteMapper;

    @Autowired
    private MaterialDrawingMapper drawingMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private SysDictDataMapper dictDataMapper;

    @Autowired
    private ISysDeleteLogService deleteLogService;

    /** 业务引用守卫（库存/采购/销售/生产模块实现，注册表化） */
    @Autowired(required = false)
    private List<MaterialReferenceGuard> materialReferenceGuards = Collections.emptyList();

    @Override
    public Material selectMaterialById(Long id)
    {
        Material material = materialMapper.selectById(id);
        fillBaseUnitNames(List.of(material));
        return material;
    }

    @Override
    public List<Material> selectMaterialList(Material material)
    {
        List<Material> list = materialMapper.selectList(materialWrapper(material));
        fillBaseUnitNames(list);
        return list;
    }

    @Override
    public IPage<Material> selectMaterialPage(Page<Material> page, Material material)
    {
        IPage<Material> result = materialMapper.selectPage(page, materialWrapper(material));
        fillBaseUnitNames(result.getRecords());
        return result;
    }

    /** 批量填充基本计量单位名称，避免列表直接显示单位ID */
    private void fillBaseUnitNames(List<Material> materials)
    {
        if (materials == null || materials.isEmpty())
        {
            return;
        }
        Map<Long, String> unitMap = materialInfoFiller.loadUnitNames(
                materials.stream().map(Material::getBaseUnitId).collect(Collectors.toList()));
        if (unitMap.isEmpty())
        {
            return;
        }
        for (Material item : materials)
        {
            if (item != null)
            {
                item.setBaseUnitName(unitMap.get(item.getBaseUnitId()));
            }
        }
    }

    @Override
    public List<Material> selectMaterialOptions(Material material)
    {
        Material query = material == null ? new Material() : material;
        return materialMapper.selectList(new LambdaQueryWrapper<Material>()
                .select(Material::getId, Material::getMaterialCode, Material::getMaterialName,
                        Material::getSpecModel, Material::getBaseUnitId)
                .like(StringUtils.isNotEmpty(query.getMaterialCode()), Material::getMaterialCode, query.getMaterialCode())
                .like(StringUtils.isNotEmpty(query.getMaterialName()), Material::getMaterialName, query.getMaterialName())
                .like(StringUtils.isNotEmpty(query.getSpecModel()), Material::getSpecModel, query.getSpecModel())
                .eq(Material::getStatus, STATUS_NORMAL)
                .orderByAsc(Material::getMaterialCode)
                .last("LIMIT " + OPTION_LIMIT));
    }

    @Override
    public List<MaterialCategoryOptionVO> selectCategoryOptions()
    {
        // 字典查询已限定 status='0' 并按 dict_sort 升序
        List<SysDictData> dictData = dictDataMapper.selectDictDataByType(DICT_MATERIAL_CATEGORY);
        List<MaterialCategoryOptionVO> options = new ArrayList<>();
        if (dictData == null)
        {
            return options;
        }
        for (SysDictData data : dictData)
        {
            MaterialCategoryOptionVO option = new MaterialCategoryOptionVO();
            option.setValue(data.getDictCode());
            option.setLabel(data.getDictLabel());
            options.add(option);
        }
        return options;
    }

    /** 条件构造只此一份：分页与不分页必须用同一套条件 */
    private LambdaQueryWrapper<Material> materialWrapper(Material material)
    {
        Material query = material == null ? new Material() : material;
        return new LambdaQueryWrapper<Material>()
                .like(StringUtils.isNotEmpty(query.getMaterialCode()), Material::getMaterialCode, query.getMaterialCode())
                .like(StringUtils.isNotEmpty(query.getMaterialName()), Material::getMaterialName, query.getMaterialName())
                .like(StringUtils.isNotEmpty(query.getSpecModel()), Material::getSpecModel, query.getSpecModel())
                .eq(StringUtils.isNotEmpty(query.getMaterialType()), Material::getMaterialType, query.getMaterialType())
                .eq(StringUtils.isNotEmpty(query.getStatus()), Material::getStatus, query.getStatus())
                .eq(query.getCategoryId() != null, Material::getCategoryId, query.getCategoryId())
                .eq(query.getBaseUnitId() != null, Material::getBaseUnitId, query.getBaseUnitId())
                .orderByAsc(Material::getMaterialCode);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertMaterial(Material material)
    {
        material.setId(null);
        material.setDelFlag(null);
        // 编码只能由编码中心发号，前端传入的值不作数
        material.setMaterialCode(null);
        normalizeBaseFields(material);
        applyCreateDefaults(material);
        material.setMaterialCode(businessCodeService.generate(RULE_MATERIAL));
        fillAudit(material, true);
        try
        {
            return materialMapper.insert(material);
        }
        catch (DuplicateKeyException e)
        {
            // 唯一索引兜底并发：uk_material_code
            throw new ServiceException("物料编码已存在，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateMaterial(Material material)
    {
        if (material.getId() == null)
        {
            throw new ServiceException("物料ID不能为空");
        }
        Material existing = materialMapper.selectById(material.getId());
        if (existing == null)
        {
            throw new ServiceException("物料不存在或已删除");
        }
        // 部分字段更新：显式提交空名称视为非法，未提交（null）则保持原值
        if (material.getMaterialName() != null && StringUtils.isBlank(material.getMaterialName()))
        {
            throw new ServiceException("物料名称不能为空");
        }
        // 空串 = 显式清空：必须在 normalizeBaseFields 把空串吞成 null 之前记下来（DEF-019）
        boolean clearRemark = UpdateFieldUtils.isClearIntent(material.getRemark());
        normalizeBaseFields(material);
        if (StringUtils.isNotEmpty(material.getMaterialType()) && !isValidMaterialType(material.getMaterialType()))
        {
            throw new ServiceException("物料属性只能是1（原材料）、2（半成品）、3（产成品）或4（辅料）");
        }
        if (StringUtils.isNotEmpty(material.getStatus()) && !isValidStatus(material.getStatus()))
        {
            throw new ServiceException("物料状态只能是0（正常）、1（停用）或2（淘汰）");
        }
        if (material.getBaseUnitId() != null)
        {
            assertBaseUnitValid(material.getBaseUnitId());
            if (!Objects.equals(material.getBaseUnitId(), existing.getBaseUnitId()))
            {
                // 单位变更会扭曲库存/单据的计量口径，存在业务引用即拒绝
                assertNoBusinessReference(List.of(material.getId()), "变更基本单位");
            }
        }
        // 分类为部分更新：未提交（null）保持原值，提交 0 视为清空为未分类
        assertCategoryValid(material.getCategoryId());
        // 编码永久唯一且不可变更；删除标志不允许被回写
        material.setMaterialCode(null);
        material.setDelFlag(null);
        fillAudit(material, false);
        int rows = materialMapper.updateById(material);
        if (clearRemark)
        {
            // updateById 跳过 null 字段，清空意图得单独落一条 SET remark = NULL（DEF-019）
            materialMapper.update(null, Wrappers.<Material>lambdaUpdate()
                    .set(Material::getRemark, null)
                    .eq(Material::getId, material.getId()));
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteMaterialByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        List<Long> idList = List.of(ids);
        // BOM 引用校验：成品、子件、替代料任一引用都不允许删除，避免 BOM 悬挂
        Long parentRefCount = bomMapper.selectCount(new LambdaQueryWrapper<MaterialBom>()
                .in(MaterialBom::getParentMaterialId, idList));
        if (parentRefCount != null && parentRefCount > 0)
        {
            throw new ServiceException("物料已被BOM作为成品料号引用，禁止删除，请先处理相关BOM");
        }
        Long childRefCount = bomItemMapper.selectCount(new LambdaQueryWrapper<MaterialBomItem>()
                .in(MaterialBomItem::getChildMaterialId, idList));
        if (childRefCount != null && childRefCount > 0)
        {
            throw new ServiceException("物料已被BOM作为子件引用，禁止删除，请先调整BOM明细");
        }
        Long substituteRefCount = bomSubstituteMapper.selectCount(new LambdaQueryWrapper<MaterialBomSubstitute>()
                .in(MaterialBomSubstitute::getSubMaterialId, idList));
        if (substituteRefCount != null && substituteRefCount > 0)
        {
            throw new ServiceException("物料已被BOM作为替代料引用，禁止删除，请先调整替代料设置");
        }
        assertNoBusinessReference(idList, "删除");
        for (Material material : materialMapper.selectBatchIds(idList))
        {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", material.getId());
            snapshot.put("materialCode", material.getMaterialCode());
            snapshot.put("materialName", material.getMaterialName());
            snapshot.put("specModel", material.getSpecModel());
            snapshot.put("status", material.getStatus());
            deleteLogService.record("MD", "MATERIAL", material.getId(), material.getMaterialCode(),
                    snapshot, null, null);
        }
        // 图纸是附属资料，随物料一起逻辑删除，不阻塞物料删除
        drawingMapper.delete(new LambdaQueryWrapper<MaterialDrawing>()
                .in(MaterialDrawing::getMaterialId, idList));
        return materialMapper.deleteByIds(idList);
    }

    @Override
    public int changeStatus(Material material)
    {
        if (material.getId() == null)
        {
            throw new ServiceException("物料ID不能为空");
        }
        if (!isValidStatus(material.getStatus()))
        {
            throw new ServiceException("物料状态只能是0（正常）、1（停用）或2（淘汰）");
        }
        Material update = new Material();
        update.setId(material.getId());
        update.setStatus(material.getStatus());
        fillAudit(update, false);
        return materialMapper.updateById(update);
    }

    /** 去噪与空串归一：单值列留空统一落 null */
    private void normalizeBaseFields(Material material)
    {
        material.setMaterialName(StringUtils.trimToNull(material.getMaterialName()));
        material.setSpecModel(StringUtils.trimToNull(material.getSpecModel()));
        material.setMaterialType(StringUtils.trimToNull(material.getMaterialType()));
        material.setIsBatch(StringUtils.trimToNull(material.getIsBatch()));
        material.setIsSerial(StringUtils.trimToNull(material.getIsSerial()));
        material.setStatus(StringUtils.trimToNull(material.getStatus()));
        material.setRemark(StringUtils.trimToNull(material.getRemark()));
    }

    /** 新增时的列默认值：与库端 default 保持一致，前端清空字段时不至于写入空串 */
    private void applyCreateDefaults(Material material)
    {
        // category_id 是 NOT NULL 且无库端默认值，未填时落 0 表示未分类
        material.setCategoryId(material.getCategoryId() == null ? UNCATEGORIZED : material.getCategoryId());
        material.setMaterialType(StringUtils.isEmpty(material.getMaterialType())
                ? TYPE_RAW : material.getMaterialType());
        material.setIsBatch(StringUtils.isEmpty(material.getIsBatch()) ? NO : material.getIsBatch());
        material.setIsSerial(StringUtils.isEmpty(material.getIsSerial()) ? NO : material.getIsSerial());
        material.setStatus(StringUtils.isEmpty(material.getStatus()) ? STATUS_NORMAL : material.getStatus());
        if (material.getBaseUnitId() == null)
        {
            throw new ServiceException("基本计量单位不能为空");
        }
        assertBaseUnitValid(material.getBaseUnitId());
        if (!isValidMaterialType(material.getMaterialType()))
        {
            throw new ServiceException("物料属性只能是1（原材料）、2（半成品）、3（产成品）或4（辅料）");
        }
        if (!isValidStatus(material.getStatus()))
        {
            throw new ServiceException("物料状态只能是0（正常）、1（停用）或2（淘汰）");
        }
        if (!NO.equals(material.getIsBatch()) && !YES.equals(material.getIsBatch()))
        {
            throw new ServiceException("批次管理标志只能是0（否）或1（是）");
        }
        if (!NO.equals(material.getIsSerial()) && !YES.equals(material.getIsSerial()))
        {
            throw new ServiceException("序列号管理标志只能是0（否）或1（是）");
        }
        assertCategoryValid(material.getCategoryId());
    }

    /**
     * 分类校验：0 表示未分类；其余必须是字典 erp_material_category 下启用中的 dict_code，
     * 避免前端或直连接口写入字典外的分类ID
     */
    /**
     * 业务引用守卫：逐模块询问（库存余额、未完结采购/销售/生产单据），任一命中即阻断
     */
    private void assertNoBusinessReference(Collection<Long> materialIds, String action)
    {
        for (MaterialReferenceGuard guard : materialReferenceGuards)
        {
            String reason = guard.blockingReason(materialIds);
            if (StringUtils.isNotEmpty(reason))
            {
                throw new ServiceException(String.format("物料存在业务引用（%s），禁止%s，请先处理相关单据或库存",
                        reason, action));
            }
        }
    }

    /**
     * 基本单位校验：必须是字典 erp_material_unit 下启用中的 dict_code，
     * 避免前端或直连接口写入字典外的单位ID
     */
    private void assertBaseUnitValid(Long unitId)
    {
        if (unitId == null || unitId <= 0)
        {
            throw new ServiceException("基本计量单位不合法");
        }
        SysDictData dictData = dictDataMapper.selectDictDataById(unitId);
        if (dictData == null || !DICT_MATERIAL_UNIT.equals(dictData.getDictType())
                || !DICT_STATUS_NORMAL.equals(dictData.getStatus()))
        {
            throw new ServiceException("基本计量单位不合法，请从单位下拉中选择");
        }
    }

    private void assertCategoryValid(Long categoryId)
    {
        if (categoryId == null || UNCATEGORIZED.equals(categoryId))
        {
            return;
        }
        SysDictData dictData = dictDataMapper.selectDictDataById(categoryId);
        if (dictData == null || !DICT_MATERIAL_CATEGORY.equals(dictData.getDictType())
                || !DICT_STATUS_NORMAL.equals(dictData.getStatus()))
        {
            throw new ServiceException("物料分类不合法，请从材料类别下拉中选择");
        }
    }

    private boolean isValidMaterialType(String materialType)
    {
        return "1".equals(materialType) || "2".equals(materialType)
                || "3".equals(materialType) || "4".equals(materialType);
    }

    private boolean isValidStatus(String status)
    {
        return STATUS_NORMAL.equals(status) || "1".equals(status) || STATUS_OBSOLETE.equals(status);
    }

    private void fillAudit(Material material, boolean insert)
    {
        String operator = SecurityUtils.getUsername();
        material.setUpdateBy(operator);
        if (insert)
        {
            material.setCreateBy(operator);
        }
    }
}
