package com.bory.material.service.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.core.domain.entity.DictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.UpdateFieldUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialAttrValue;
import com.bory.material.domain.MaterialAuditFlow;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomItem;
import com.bory.material.domain.MaterialBomSubstitute;
import com.bory.material.domain.MaterialDrawing;
import com.bory.material.domain.vo.MaterialCategoryOptionVO;
import com.bory.material.domain.vo.MaterialDuplicateGroupVO;
import com.bory.material.domain.vo.MaterialExcelVO;
import com.bory.material.mapper.MaterialAttrValueMapper;
import com.bory.material.mapper.MaterialAuditFlowMapper;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.mapper.MaterialDrawingMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.IMaterialService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.material.service.MaterialReferenceGuard;
import com.bory.system.mapper.DictDataMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IDeleteLogService;

/**
 * 物料主档Service业务层处理
 * <p>
 * 物料编码由编码中心按 MATERIAL 规则发号（取号即占号，保存失败也不回退），
 * 前端传入的编码一律忽略；分类取字典 erp_material_category 的 dict_code，未填时落 0 表示未分类，
 * 非 0 分类保存前校验必须是字典中启用中的项；基本单位同理校验字典 erp_material_unit。
 * 被 BOM 引用的物料禁止删除：成品、子件、替代料任一引用即拦截，避免 BOM 悬挂；
 * 业务引用（库存余额、未完结单据）经 {@link MaterialReferenceGuard} 注册表检查，
 * 存在引用时删除与基本单位变更一并拦截。
 * Excel 导入复用地点档案的组件惯例：物料编码为业务键，留空新增（编码仍由编码中心发号）、
 * 已存在编码在 updateSupport 下逐行事务覆盖更新，分类/单位按字典名称或 dict_code 解析。
 * 重复纠重（Q053/BORY-12-0126）：名称+规格+基本单位三要素相同的有效物料视为疑似重复，
 * 新增与三要素变更在写侧拦截（口径对齐供应商名称查重 BORY-12-0153），导入逐行同规则失败；
 * 存量重复组由 {@link #selectDuplicateGroups} 出检测报告，治理逐组裁定后经
 * changeStatus（淘汰）/deleteMaterialByIds（引用守卫兜底）收敛，系统不做自动合并。
 * 受控状态机（Q056/BORY-12-0129）：物料新增/变更此前直接生效、无草稿/审核环节。现引入
 * audit_status（0草稿 1已生效）两态流转：审核开关（bory.material.audit.enabled，默认关）
 * 开启时新增落草稿、审核通过（{@link #approveMaterial}）后置为生效，生效物料的关键要素
 * （名称/规格/单位/属性/分类）变更自动回落草稿申请复审；每次流转写 material_audit_flow 留痕。
 * 开关关闭与全部存量行（库端默认 1）行为不变；业务选择器恒过滤草稿，审核动作不受开关限制。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class MaterialServiceImpl extends ServiceImpl<MaterialMapper, Material> implements IMaterialService
{
    /** 物料编码业务类型（sys_number_rule.business_type，V1 规则格式与旧编码中心一致） */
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

    /** 审核状态：草稿（未生效，业务选择器不可见） */
    private static final String AUDIT_DRAFT = "0";

    /** 审核状态：已生效 */
    private static final String AUDIT_EFFECTIVE = "1";

    /** 审核流水动作：新增落草稿（仅开关启用时记录） */
    private static final String AUDIT_ACTION_CREATE = "1";

    /** 审核流水动作：审核通过（草稿→生效） */
    private static final String AUDIT_ACTION_APPROVE = "2";

    /** 审核流水动作：关键要素变更回落（生效→草稿） */
    private static final String AUDIT_ACTION_REAUDIT = "3";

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

    /** 扩展属性取值（Q054）：物料删除时随图纸口径一并逻辑删除 */
    @Autowired
    private MaterialAttrValueMapper attrValueMapper;

    /** 审核流水（Q056）：新增落草稿/审核通过/关键要素变更回落逐次留痕，只增不改 */
    @Autowired
    private MaterialAuditFlowMapper auditFlowMapper;

    /** 物料审核开关（Q056）：默认关闭 = 新增直接生效（存量行为不变）；开启 = 新增落草稿、审核后置位 */
    @Value("${bory.material.audit.enabled:false}")
    private boolean auditEnabled;

    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private DictDataMapper dictDataMapper;

    @Autowired
    private IDeleteLogService deleteLogService;

    /** 导入逐行事务用（与地点档案导入同一套 TransactionTemplate 惯例） */
    @Autowired
    private PlatformTransactionManager transactionManager;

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
                // Q056：草稿物料未生效，不进入业务选择器（存量行库端默认已生效，不受影响）
                .ne(Material::getAuditStatus, AUDIT_DRAFT)
                .orderByAsc(Material::getMaterialCode)
                .last("LIMIT " + OPTION_LIMIT));
    }

    @Override
    public List<MaterialCategoryOptionVO> selectCategoryOptions()
    {
        // 字典查询已限定 status='0' 并按 dict_sort 升序
        List<DictData> dictData = dictDataMapper.selectDictDataByType(DICT_MATERIAL_CATEGORY);
        List<MaterialCategoryOptionVO> options = new ArrayList<>();
        if (dictData == null)
        {
            return options;
        }
        for (DictData data : dictData)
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
        return doInsertMaterial(material);
    }

    /** 新增实现：导入时在 TransactionTemplate 内直调本方法，避免 @Transactional 自调用告警 */
    private int doInsertMaterial(Material material)
    {
        // 主键由服务端预生成（忽略前端入参）：编码日志可用 business_id 反查物料（Q062 切换统一编码中心）
        material.setId(IdWorker.getId());
        material.setDelFlag(null);
        // 编码只能由编码中心发号，前端传入的值不作数
        material.setMaterialCode(null);
        normalizeBaseFields(material);
        applyCreateDefaults(material);
        // Q053 纠重守卫在发号之前：拦截即不消耗号（Q062 统一编码中心口径）
        assertNoDuplicateMaterial(material.getMaterialName(), material.getSpecModel(),
                material.getBaseUnitId(), null);
        Map<String, Object> numberContext = new HashMap<>(2);
        MdNumberAlignSupport.alignBeforeGenerate(businessNumberService, RULE_MATERIAL, numberContext,
                materialMapper::selectMaxMaterialSerial);
        material.setMaterialCode(businessNumberService.generate(RULE_MATERIAL, numberContext, material.getId()));
        fillAudit(material, true);
        int rows;
        try
        {
            rows = materialMapper.insert(material);
        }
        catch (DuplicateKeyException e)
        {
            // 唯一索引兜底并发：uk_material_code
            throw new ServiceException("物料编码已存在，请刷新后重试");
        }
        // Q056：开关启用时新增落草稿，留一条「新增落草稿」审核流水（from 为空表示首次建档）
        if (auditEnabled && rows > 0)
        {
            writeAuditFlow(material.getId(), AUDIT_ACTION_CREATE, null, AUDIT_DRAFT,
                    "物料审核开关启用，新增默认落草稿，待审核生效");
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateMaterial(Material material)
    {
        return doUpdateMaterial(material);
    }

    /** 变更实现：导入时在 TransactionTemplate 内直调本方法，避免 @Transactional 自调用告警 */
    private int doUpdateMaterial(Material material)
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
        if (StringUtils.isNotEmpty(material.getMaterialType()) && isInvalidMaterialType(material.getMaterialType()))
        {
            throw new ServiceException("物料属性只能是1（原材料）、2（半成品）、3（产成品）或4（辅料）");
        }
        if (StringUtils.isNotEmpty(material.getStatus()) && isInvalidStatus(material.getStatus()))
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
        // 三要素（名称+规格+单位）实际变更才查重：存量重复组改其他字段不被同组误拦（Q053）
        String effectiveName = material.getMaterialName() != null
                ? material.getMaterialName() : existing.getMaterialName();
        String effectiveSpec = material.getSpecModel() != null
                ? material.getSpecModel() : existing.getSpecModel();
        Long effectiveUnit = material.getBaseUnitId() != null
                ? material.getBaseUnitId() : existing.getBaseUnitId();
        boolean tripleChanged = !StringUtils.equals(effectiveName, existing.getMaterialName())
                || !StringUtils.equals(StringUtils.trimToEmpty(effectiveSpec),
                        StringUtils.trimToEmpty(existing.getSpecModel()))
                || !Objects.equals(effectiveUnit, existing.getBaseUnitId());
        if (tripleChanged)
        {
            assertNoDuplicateMaterial(effectiveName, effectiveSpec, effectiveUnit, material.getId());
        }
        // 编码永久唯一且不可变更；删除标志不允许被回写；审核状态只由服务端流转（Q056）
        material.setMaterialCode(null);
        material.setDelFlag(null);
        material.setAuditStatus(null);
        // Q056 受控状态机：开关启用时，生效物料的关键要素（三要素/属性/分类）实际变更
        // 自动回落草稿申请复审；非关键变更（备注等）保持已生效不回落；草稿物料维持草稿不重复落值
        boolean backToDraft = false;
        if (auditEnabled && AUDIT_EFFECTIVE.equals(existing.getAuditStatus())
                && (tripleChanged || profileChanged(material, existing)))
        {
            material.setAuditStatus(AUDIT_DRAFT);
            backToDraft = true;
        }
        fillAudit(material, false);
        int rows = materialMapper.updateById(material);
        if (clearRemark)
        {
            // updateById 跳过 null 字段，清空意图得单独落一条 SET remark = NULL（DEF-019）
            materialMapper.update(null, Wrappers.<Material>lambdaUpdate()
                    .set(Material::getRemark, null)
                    .eq(Material::getId, material.getId()));
        }
        if (backToDraft)
        {
            writeAuditFlow(material.getId(), AUDIT_ACTION_REAUDIT, AUDIT_EFFECTIVE, AUDIT_DRAFT,
                    "关键要素（名称/规格/单位/属性/分类）变更，回落草稿申请复审");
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
        for (Material material : materialMapper.selectByIds(idList))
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
        // 扩展属性取值同为附属资料，随物料逻辑删除，避免 material_attr_value 悬挂（Q054）
        attrValueMapper.delete(new LambdaQueryWrapper<MaterialAttrValue>()
                .in(MaterialAttrValue::getMaterialId, idList));
        return materialMapper.deleteByIds(idList);
    }

    @Override
    public int changeStatus(Material material)
    {
        if (material.getId() == null)
        {
            throw new ServiceException("物料ID不能为空");
        }
        if (isInvalidStatus(material.getStatus()))
        {
            throw new ServiceException("物料状态只能是0（正常）、1（停用）或2（淘汰）");
        }
        // Q056：草稿物料尚未生效，业务状态流转以审核生效为前置（存量行默认已生效，不受影响）
        Material existing = materialMapper.selectById(material.getId());
        if (existing == null)
        {
            throw new ServiceException("物料不存在或已删除");
        }
        if (AUDIT_DRAFT.equals(existing.getAuditStatus()))
        {
            throw new ServiceException("草稿物料未生效，不能变更业务状态，请先完成物料审核");
        }
        Material update = new Material();
        update.setId(material.getId());
        update.setStatus(material.getStatus());
        fillAudit(update, false);
        return materialMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int approveMaterial(Long id, String opinion)
    {
        if (id == null)
        {
            throw new ServiceException("物料ID不能为空");
        }
        Material existing = materialMapper.selectById(id);
        if (existing == null)
        {
            throw new ServiceException("物料不存在或已删除");
        }
        if (!AUDIT_DRAFT.equals(existing.getAuditStatus()))
        {
            throw new ServiceException("仅草稿状态的物料可审核生效，当前审核状态["
                    + existing.getAuditStatus() + "]");
        }
        // 条件更新防并发：仅仍为草稿的行可被本次置位，撞车方 rows=0 重试即可
        int rows = materialMapper.update(null, Wrappers.<Material>lambdaUpdate()
                .set(Material::getAuditStatus, AUDIT_EFFECTIVE)
                .set(Material::getUpdateBy, SecurityUtils.getUsername())
                .eq(Material::getId, id)
                .eq(Material::getAuditStatus, AUDIT_DRAFT));
        if (rows == 0)
        {
            throw new ServiceException("物料审核状态已变更，请刷新后重试");
        }
        writeAuditFlow(id, AUDIT_ACTION_APPROVE, AUDIT_DRAFT, AUDIT_EFFECTIVE,
                StringUtils.trimToNull(opinion));
        return rows;
    }

    /** 关键要素变更判定（Q056 复审回落）：物料属性或分类实际变更（部分更新语义：null = 未提交保持原值） */
    private boolean profileChanged(Material material, Material existing)
    {
        boolean typeChanged = StringUtils.isNotEmpty(material.getMaterialType())
                && !StringUtils.equals(material.getMaterialType(), existing.getMaterialType());
        boolean categoryChanged = material.getCategoryId() != null
                && !Objects.equals(material.getCategoryId(), existing.getCategoryId());
        return typeChanged || categoryChanged;
    }

    /** 审核流水落库（Q056）：只增不改，操作人取当前登录用户，与主档写入同事务 */
    private void writeAuditFlow(Long materialId, String actionType, String fromStatus,
                                String toStatus, String opinion)
    {
        MaterialAuditFlow flow = new MaterialAuditFlow();
        flow.setMaterialId(materialId);
        flow.setActionType(actionType);
        flow.setFromStatus(fromStatus);
        flow.setToStatus(toStatus);
        flow.setOpinion(opinion);
        flow.setCreateBy(SecurityUtils.getUsername());
        auditFlowMapper.insert(flow);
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
        // Q056 受控状态机：审核状态只由服务端流转，前端传入一律不采信；开关启用新增落草稿，关闭直接生效
        material.setAuditStatus(auditEnabled ? AUDIT_DRAFT : AUDIT_EFFECTIVE);
        if (material.getBaseUnitId() == null)
        {
            throw new ServiceException("基本计量单位不能为空");
        }
        assertBaseUnitValid(material.getBaseUnitId());
        if (isInvalidMaterialType(material.getMaterialType()))
        {
            throw new ServiceException("物料属性只能是1（原材料）、2（半成品）、3（产成品）或4（辅料）");
        }
        if (isInvalidStatus(material.getStatus()))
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
     * 重复纠重守卫（Q053 / BORY-12-0126）：名称 trim 精确匹配 + 规格（空/NULL 归一）+ 基本单位
     * 三要素完全相同的有效物料即判疑似重复；大小写归一由库列排序规则（*_ci）承担，修改时排除自身 id。
     * 口径对齐供应商名称查重（BORY-12-0153）：无库端唯一键、仅服务层校验，并发窗口内仍可能落重组，
     * 严格唯一需待存量重复清完后另加函数唯一索引。调用方保证仅新增或三要素实际变更时进入本方法，
     * 存量重复组改其他字段不被同组误拦。
     */
    private void assertNoDuplicateMaterial(String materialName, String specModel, Long baseUnitId, Long excludeId)
    {
        if (StringUtils.isEmpty(materialName) || baseUnitId == null)
        {
            return;
        }
        LambdaQueryWrapper<Material> wrapper = new LambdaQueryWrapper<Material>()
                .select(Material::getId, Material::getMaterialCode, Material::getMaterialName)
                .eq(Material::getMaterialName, materialName)
                .eq(Material::getBaseUnitId, baseUnitId)
                .ne(excludeId != null, Material::getId, excludeId);
        String spec = StringUtils.trimToNull(specModel);
        if (spec == null)
        {
            wrapper.and(w -> w.isNull(Material::getSpecModel).or().eq(Material::getSpecModel, ""));
        }
        else
        {
            wrapper.eq(Material::getSpecModel, spec);
        }
        // 存量已存在重复组，selectOne 必须 LIMIT 1，避免 TooManyResultsException
        Material duplicate = materialMapper.selectOne(wrapper.last("LIMIT 1"));
        if (duplicate != null)
        {
            throw new ServiceException(String.format(
                    "已存在名称、规格型号、基本单位完全相同的物料（编码 %s），疑似重复建档："
                            + "请改用现有物料；如确为不同物料，请补充或修正规格型号加以区分；"
                            + "存量重复的合并请通过物料重复检测报告由主数据治理逐组裁定",
                    duplicate.getMaterialCode()));
        }
    }

    @Override
    public IPage<MaterialDuplicateGroupVO> selectDuplicateGroups(Page<MaterialDuplicateGroupVO> page, String keyword)
    {
        List<MaterialDuplicateGroupVO> groups = materialMapper.selectDuplicateGroupPage(page,
                StringUtils.trimToNull(keyword));
        page.setRecords(groups);
        if (groups.isEmpty())
        {
            return page;
        }
        List<String> names = groups.stream().map(MaterialDuplicateGroupVO::getMaterialName)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        // 名称 IN 粗筛后由服务层按组键二次过滤，单位名沿用列表填充口径
        List<Material> members = materialMapper.selectDuplicateMembers(names);
        fillBaseUnitNames(members);
        Map<Long, String> groupUnitNames = materialInfoFiller.loadUnitNames(groups.stream()
                .map(MaterialDuplicateGroupVO::getBaseUnitId).collect(Collectors.toList()));
        Map<String, List<Material>> membersByKey = members.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(m -> duplicateGroupKey(
                        m.getMaterialName(), m.getSpecModel(), m.getBaseUnitId())));
        for (MaterialDuplicateGroupVO group : groups)
        {
            group.setBaseUnitName(groupUnitNames.get(group.getBaseUnitId()));
            group.setMaterials(membersByKey.getOrDefault(duplicateGroupKey(
                    group.getMaterialName(), group.getSpecModel(), group.getBaseUnitId()),
                    new ArrayList<>()));
        }
        return page;
    }

    /** 重复分组组键：名称原文 + 规格（trim、空归一空串，与报告 SQL 的 IFNULL 口径一致）+ 单位ID */
    private String duplicateGroupKey(String name, String specModel, Long baseUnitId)
    {
        return name + '#' + StringUtils.trimToEmpty(specModel) + '#' + baseUnitId;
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
        DictData dictData = dictDataMapper.selectDictDataById(unitId);
        if (dictData == null || !DICT_MATERIAL_UNIT.equals(dictData.getDictType())
                || !DICT_STATUS_NORMAL.equals(dictData.getStatus()))
        {
            throw new ServiceException("基本计量单位不合法，请从单位下拉中选择");
        }
    }

    /**
     * 分类校验：0 表示未分类；其余必须是字典 erp_material_category 下启用中的 dict_code，
     * 避免前端或直连接口写入字典外的分类ID
     */
    private void assertCategoryValid(Long categoryId)
    {
        if (categoryId == null || UNCATEGORIZED.equals(categoryId))
        {
            return;
        }
        DictData dictData = dictDataMapper.selectDictDataById(categoryId);
        if (dictData == null || !DICT_MATERIAL_CATEGORY.equals(dictData.getDictType())
                || !DICT_STATUS_NORMAL.equals(dictData.getStatus()))
        {
            throw new ServiceException("物料分类不合法，请从材料类别下拉中选择");
        }
    }

    private boolean isInvalidMaterialType(String materialType)
    {
        return !("1".equals(materialType) || "2".equals(materialType)
                || "3".equals(materialType) || "4".equals(materialType));
    }

    private boolean isInvalidStatus(String status)
    {
        return !(STATUS_NORMAL.equals(status) || "1".equals(status) || STATUS_OBSOLETE.equals(status));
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

    @Override
    public String importMaterial(List<MaterialExcelVO> list, boolean updateSupport)
    {
        if (list == null || list.isEmpty())
        {
            throw new ServiceException("导入数据为空，请填写 Excel 后重试");
        }
        for (MaterialExcelVO row : list)
        {
            if (row == null)
            {
                throw new ServiceException("Excel 表头与导入模板不一致，请下载最新模板后重新填写");
            }
        }

        // 预载存量物料按编码建索引（大小写不敏感，与 uk_material_code 的库端排序规则一致）
        Map<String, Material> materialByCode = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Material material : materialMapper.selectList(new LambdaQueryWrapper<>()))
        {
            materialByCode.put(material.getMaterialCode(), material);
        }
        Map<String, Long> categoryByName = loadDictNameToCodeMap(DICT_MATERIAL_CATEGORY);
        Map<String, Long> unitByName = loadDictNameToCodeMap(DICT_MATERIAL_UNIT);

        // counters[0] 新增，counters[1] 更新
        int[] counters = new int[2];
        List<String> failures = new ArrayList<>();
        Map<String, Integer> firstRowByCode = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        for (int i = 0; i < list.size(); i++)
        {
            MaterialExcelVO data = list.get(i);
            int rowNo = i + 2;
            String code = StringUtils.trimToNull(data.getMaterialCode());
            if (code != null)
            {
                Integer firstRow = firstRowByCode.putIfAbsent(code, rowNo);
                if (firstRow != null)
                {
                    failures.add("第" + rowNo + "行[" + code + "]：与第" + firstRow + "行物料编码重复");
                    continue;
                }
            }
            try
            {
                transactionTemplate.executeWithoutResult(_ ->
                        importRow(data, code, updateSupport, materialByCode, categoryByName, unitByName, counters));
            }
            catch (Exception e)
            {
                failures.add("第" + rowNo + "行" + (code == null ? "" : "[" + code + "]")
                        + "：" + importErrorMessage(e));
            }
        }
        return buildImportMessage(counters, failures);
    }

    /**
     * 处理单行导入：编码留空走新增（编码仍由编码中心发号）；编码已存在且允许覆盖时走
     * updateMaterial 的部分更新语义（空列保持原值）；编码存在但库内无此码判为失败行。
     * 由 TransactionTemplate 包裹，单行内多次写操作要么全生效要么全回滚。
     */
    private void importRow(MaterialExcelVO data, String code, boolean updateSupport,
                           Map<String, Material> materialByCode, Map<String, Long> categoryByName,
                           Map<String, Long> unitByName, int[] counters)
    {
        String name = StringUtils.trimToNull(data.getMaterialName());
        String specModel = StringUtils.trimToNull(data.getSpecModel());
        if (specModel != null && specModel.length() > 255)
        {
            throw new ServiceException("规格型号长度不能超过255个字符");
        }
        String remark = StringUtils.trimToNull(data.getRemark());
        if (remark != null && remark.length() > 500)
        {
            throw new ServiceException("备注长度不能超过500个字符");
        }
        Long categoryId = resolveDictId(categoryByName, data.getCategory(), "物料分类");
        Long baseUnitId = resolveDictId(unitByName, data.getUnit(), "基本计量单位");
        String materialType = normalizeType(data.getMaterialType());
        String status = normalizeImportStatus(data.getStatus());
        String isBatch = normalizeFlag(data.getIsBatch(), "批次管理");
        String isSerial = normalizeFlag(data.getIsSerial(), "序列号管理");

        Material existing = code == null ? null : materialByCode.get(code);
        Material form = new Material();
        form.setMaterialName(name);
        form.setSpecModel(specModel);
        form.setCategoryId(categoryId);
        form.setMaterialType(materialType);
        form.setBaseUnitId(baseUnitId);
        form.setIsBatch(isBatch);
        form.setIsSerial(isSerial);
        form.setStatus(status);
        form.setRemark(remark);
        if (existing == null)
        {
            if (code != null)
            {
                throw new ServiceException("物料编码不存在；物料编码由系统发号，新增请留空该列");
            }
            if (name == null)
            {
                throw new ServiceException("物料名称不能为空");
            }
            doInsertMaterial(form);
            counters[0]++;
            return;
        }
        if (!updateSupport)
        {
            throw new ServiceException("物料编码已存在（如需覆盖更新请勾选对应选项）");
        }
        // 编码不可变更、空列保持原值：均由变更实现的部分更新语义兜住
        form.setId(existing.getId());
        doUpdateMaterial(form);
        counters[1]++;
    }

    /** 字典名称/dict_code → dict_code：导入兼容中文名称与编码，字典外或停用值直接报错 */
    private Long resolveDictId(Map<String, Long> dictMap, String raw, String label)
    {
        String value = StringUtils.trimToNull(raw);
        if (value == null)
        {
            return null;
        }
        Long dictCode = dictMap.get(value);
        if (dictCode == null)
        {
            throw new ServiceException(label + "不存在或已停用：" + value + "，请填写模板下拉中的有效值");
        }
        return dictCode;
    }

    /** 装载字典「名称/dict_code → dict_code」映射（仅启用中的项） */
    private Map<String, Long> loadDictNameToCodeMap(String dictType)
    {
        Map<String, Long> map = new HashMap<>();
        List<DictData> dictData = dictDataMapper.selectDictDataByType(dictType);
        if (dictData == null)
        {
            return map;
        }
        for (DictData data : dictData)
        {
            if (data.getDictCode() == null || !DICT_STATUS_NORMAL.equals(data.getStatus()))
            {
                continue;
            }
            map.put(String.valueOf(data.getDictCode()), data.getDictCode());
            String label = StringUtils.trimToNull(data.getDictLabel());
            if (label != null)
            {
                map.put(label, data.getDictCode());
            }
        }
        return map;
    }

    /** 导入时物料属性兼容业务码与中文名称；留空返回 null 表示不指定 */
    private String normalizeType(String raw)
    {
        String value = StringUtils.trimToNull(raw);
        if (value == null)
        {
            return null;
        }
        return switch (value)
        {
            case "1", "原材料" -> TYPE_RAW;
            case "2", "半成品" -> "2";
            case "3", "产成品" -> "3";
            case "4", "辅料" -> "4";
            default -> throw new ServiceException("物料属性只能是 原材料/半成品/产成品/辅料（或编码1/2/3/4）：" + value);
        };
    }

    /** 导入时物料状态兼容业务码与中文名称；留空返回 null 表示不指定 */
    private String normalizeImportStatus(String raw)
    {
        String value = StringUtils.trimToNull(raw);
        if (value == null)
        {
            return null;
        }
        return switch (value)
        {
            case "0", "正常" -> STATUS_NORMAL;
            case "1", "停用" -> "1";
            case "2", "淘汰" -> STATUS_OBSOLETE;
            default -> throw new ServiceException("物料状态只能是 正常/停用/淘汰（或编码0/1/2）：" + value);
        };
    }

    /** 导入时是否标志兼容 0/1 与 否/是；留空返回 null 表示不指定 */
    private String normalizeFlag(String raw, String label)
    {
        String value = StringUtils.trimToNull(raw);
        if (value == null)
        {
            return null;
        }
        if (NO.equals(value) || "否".equals(value))
        {
            return NO;
        }
        if (YES.equals(value) || "是".equals(value))
        {
            return YES;
        }
        throw new ServiceException(label + "只能是 是/否（或编码1/0）：" + value);
    }

    private String importErrorMessage(Exception e)
    {
        if (e instanceof ServiceException && StringUtils.isNotEmpty(e.getMessage()))
        {
            return e.getMessage();
        }
        return "数据处理失败，请检查该行数据";
    }

    /** 导入结果摘要（前端以 HTML 弹窗展示，用户输入需转义） */
    private String buildImportMessage(int[] counters, List<String> failures)
    {
        StringBuilder message = new StringBuilder();
        message.append("导入完成：新增 ").append(counters[0]).append(" 条，更新 ").append(counters[1])
                .append(" 条，失败 ").append(failures.size()).append(" 条");
        if (!failures.isEmpty())
        {
            message.append("<br/>失败明细：");
            int limit = Math.min(failures.size(), 20);
            for (int i = 0; i < limit; i++)
            {
                message.append("<br/>").append(i + 1).append(". ").append(escapeHtml(failures.get(i)));
            }
            if (failures.size() > limit)
            {
                message.append("<br/>……其余 ").append(failures.size() - limit).append(" 条从略");
            }
        }
        return message.toString();
    }

    private String escapeHtml(String text)
    {
        if (text == null)
        {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
