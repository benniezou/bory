package com.bory.gad.asset.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetCameraInfo;
import com.bory.gad.asset.domain.AssetCategory;
import com.bory.gad.asset.domain.AssetCategoryConstants;
import com.bory.gad.asset.domain.AssetCategoryDepreciation;
import com.bory.gad.asset.domain.AssetChangeRecord;
import com.bory.gad.asset.domain.AssetComputerInfo;
import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.domain.AssetDepreciationDetail;
import com.bory.gad.asset.domain.AssetEquipmentInfo;
import com.bory.gad.asset.domain.AssetEquipmentProductRelation;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.domain.AssetItComputer;
import com.bory.gad.asset.domain.AssetItInfoDevice;
import com.bory.gad.asset.domain.AssetItPortable;
import com.bory.gad.asset.domain.AssetItServer;
import com.bory.gad.asset.domain.AssetPurchaseRelation;
import com.bory.gad.asset.domain.AssetScrapRecord;
import com.bory.gad.asset.domain.AssetServerInfo;
import com.bory.gad.asset.domain.AssetTransferLog;
import com.bory.gad.asset.domain.dto.AssetInfoQuery;
import com.bory.gad.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.gad.asset.domain.vo.AssetBusinessRecordView;
import com.bory.gad.asset.domain.vo.AssetInfoDetailVO;
import com.bory.gad.asset.domain.vo.AssetInfoExcelVO;
import com.bory.gad.asset.domain.vo.AssetInfoStatsVO;
import com.bory.gad.asset.domain.vo.AssetTimelineVO;
import com.bory.gad.asset.mapper.AssetBusinessRecordViewMapper;
import com.bory.gad.asset.mapper.AssetCameraInfoMapper;
import com.bory.gad.asset.mapper.AssetCategoryMapper;
import com.bory.gad.asset.mapper.AssetChangeRecordMapper;
import com.bory.gad.asset.mapper.AssetComputerInfoMapper;
import com.bory.gad.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.gad.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.gad.asset.mapper.AssetEquipmentProductRelationMapper;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.asset.mapper.AssetItComputerMapper;
import com.bory.gad.asset.mapper.AssetItInfoDeviceMapper;
import com.bory.gad.asset.mapper.AssetItPortableMapper;
import com.bory.gad.asset.mapper.AssetItServerMapper;
import com.bory.gad.asset.mapper.AssetPurchaseRelationMapper;
import com.bory.gad.asset.mapper.AssetScrapRecordMapper;
import com.bory.gad.asset.mapper.AssetServerInfoMapper;
import com.bory.gad.asset.mapper.AssetTransferLogMapper;
import com.bory.gad.asset.service.IAssetCategoryDepreciationService;
import com.bory.gad.asset.service.IAssetCategoryService;
import com.bory.gad.asset.service.IAssetInfoService;
import com.bory.gad.asset.service.impl.support.AssetDeviceCodeSupport;
import com.bory.common.core.domain.entity.User;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.mapper.UserMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.domain.PlatformOrg;
import com.bory.system.organization.IOrgReadService;
import com.bory.system.service.IUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 资产主档Service业务层处理（design §4.1/§4.2/§4.9）
 * <p>
 * 建档：编码中心发号 + 净残值/净值计算 + 归属快照回填 + 分类扩展与可生产产品（物料快照服务端回填），
 * 主档/扩展/产品/采购关联同一事务。编辑：编号与大类不可变；已计提折旧锁财务字段；
 * 归属/位置必须走变更单；SCRAPPED 仅允许改备注。删除：仅 IDLE、累计折旧为 0 且无业务台账记录时允许。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class AssetInfoServiceImpl implements IAssetInfoService
{
    private static final Logger log = LoggerFactory.getLogger(AssetInfoServiceImpl.class);
    private static final String CATEGORY_EQUIPMENT = "EQUIPMENT";
    private static final String CATEGORY_COMPUTER = "COMPUTER";
    private static final String CATEGORY_SERVER = "SERVER";
    private static final String CATEGORY_CAMERA = "CAMERA";
    private static final String CATEGORY_GENERAL = "GENERAL";

    /** 字典 erp_asset_category 的全部取值 */
    private static final Set<String> ALLOWED_CATEGORIES = Set.of(
            CATEGORY_EQUIPMENT, CATEGORY_COMPUTER, CATEGORY_SERVER, CATEGORY_CAMERA, CATEGORY_GENERAL);

    /** 字典 erp_asset_depreciation_method 的全部取值 */
    private static final Set<String> ALLOWED_DEPRECIATION_METHODS = Set.of("STRAIGHT_LINE", "NONE");

    /** 逻辑删除标记（库内删除值） */
    private static final String DEL_FLAG_DELETED = "2";

    private static final String STATUS_IDLE = "IDLE";
    private static final String STATUS_IN_USE = "IN_USE";
    private static final String STATUS_REPAIRING = "REPAIRING";
    private static final String STATUS_SCRAPPED = "SCRAPPED";

    private static final Set<String> ALLOWED_ASSET_STATUSES = Set.of(
            STATUS_IDLE, STATUS_IN_USE, STATUS_REPAIRING, STATUS_SCRAPPED);

    private static final String DEFAULT_DEPRECIATION_METHOD = "STRAIGHT_LINE";
    private static final String DEFAULT_UNIT = "台";
    private static final String RULE_CODE_ASSET = "ASSET_INFO";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** 下拉选项上限：只给前端搜索选择用，不需要全量 */
    private static final int OPTION_LIMIT = 50;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetCategoryMapper categoryMapper;

    @Autowired
    private IAssetCategoryService categoryService;

    @Autowired
    private IAssetCategoryDepreciationService categoryDepreciationService;

    @Autowired
    private AssetSiteSupport siteSupport;

    @Autowired
    private AssetDeviceCodeSupport deviceCodeSupport;

    @Autowired
    private AssetEquipmentInfoMapper equipmentMapper;

    @Autowired
    private AssetEquipmentProductRelationMapper productMapper;

    @Autowired
    private AssetPurchaseRelationMapper purchaseMapper;

    @Autowired
    private AssetComputerInfoMapper computerMapper;

    @Autowired
    private AssetServerInfoMapper serverMapper;

    @Autowired
    private AssetCameraInfoMapper cameraMapper;

    @Autowired
    private AssetChangeRecordMapper changeRecordMapper;

    /** 资产时间轴/删除守卫的业务记录只读投影（点检/维修已迁入 eam，资产域不反向依赖） */
    @Autowired
    private AssetBusinessRecordViewMapper businessRecordViewMapper;

    @Autowired
    private AssetDepreciationDetailMapper depreciationDetailMapper;

    @Autowired
    private AssetScrapRecordMapper scrapRecordMapper;

    /** IT 扩展层（asset_it_*）与流转台账：资产删除时同事务清理/判存 */
    @Autowired
    private AssetItInfoDeviceMapper itInfoDeviceMapper;

    @Autowired
    private AssetItComputerMapper itComputerMapper;

    @Autowired
    private AssetItServerMapper itServerMapper;

    @Autowired
    private AssetItPortableMapper itPortableMapper;

    @Autowired
    private AssetTransferLogMapper itTransferLogMapper;

    @Autowired
    private MaterialMapper materialMapper;

    /** 统一编码引擎：资产编号 ASSET_INFO 走分段规则（分类段-年月-流水），规则在编码设计器维护 */
    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private IOrgReadService orgReadService;

    @Autowired
    private IUserService userService;

    /** 导入匹配专用：直查 Mapper 绕过用户列表的数据权限过滤 */
    @Autowired
    private UserMapper userMapper;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertAsset(AssetInfoSaveDTO dto)
    {
        validateBaseFields(dto);
        String category = dto.getAssetCategory();
        validateExtensionMatches(category, dto);
        if (dto.getCategoryId() == null)
        {
            throw new ServiceException("资产分类不能为空，请选择末级资产分类");
        }
        // 分类字典只负责归档；大类 assetCategory 仍用于决定扩展表，二者独立校验
        AssetCategory assetCategory = categoryService.requireEnabledLeafCategory(dto.getCategoryId());
        DepreciationParams depreciation = resolveDepreciationForCreate(dto, assetCategory);

        AssetInfo asset = new AssetInfo();
        asset.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        asset.setAssetCode(resolveAssetCode(dto.getAssetCode(), assetCategory.getCategoryCode()));
        asset.setAssetName(dto.getAssetName().trim());
        asset.setAliasName(dto.getAliasName());
        asset.setAssetCategory(category);
        asset.setCategoryId(assetCategory.getId());
        asset.setCategoryCode(assetCategory.getCategoryCode());
        asset.setCategoryName(assetCategory.getCategoryName());
        asset.setSpecModel(dto.getSpecModel());
        asset.setSerialNo(dto.getSerialNo());
        asset.setNameplateNo(dto.getNameplateNo());
        asset.setBrand(dto.getBrand());
        asset.setManufacturer(dto.getManufacturer());
        asset.setAgent(dto.getAgent());
        asset.setUnit(StringUtils.isEmpty(dto.getUnit()) ? DEFAULT_UNIT : dto.getUnit());
        asset.setPurchaseDate(dto.getPurchaseDate());
        asset.setEnableDate(dto.getEnableDate());
        asset.setAcquisitionType(dto.getAcquisitionType());
        asset.setTaxType(dto.getTaxType());
        asset.setOriginalValue(dto.getOriginalValue());
        asset.setResidualRate(depreciation.residualRate);
        asset.setResidualValue(calcResidualValue(dto.getOriginalValue(), depreciation.residualRate));
        // 历史迁移导入可携带累计折旧/净值快照；普通建档不传时维持从零起算、净值按原值
        BigDecimal accumulated = dto.getAccumulatedDepreciation() == null
                ? BigDecimal.ZERO : dto.getAccumulatedDepreciation();
        asset.setAccumulatedDepreciation(accumulated);
        asset.setNetValue(dto.getNetValue() != null ? dto.getNetValue()
                : dto.getOriginalValue().subtract(accumulated));
        asset.setUsefulLifeMonths(depreciation.usefulLifeMonths);
        asset.setDepreciationMethod(depreciation.depreciationMethod);
        asset.setDepreciationStartRule(depreciation.depreciationStartRule);
        asset.setDepreciationStartDate(dto.getDepreciationStartDate());
        // 历史迁移导入可显式指定状态；普通建档仍按保管人有无推断
        asset.setAssetStatus(dto.getAssetStatus() != null ? dto.getAssetStatus()
                : (dto.getCustodianId() != null ? STATUS_IN_USE : STATUS_IDLE));
        asset.setMgmtCategory(dto.getMgmtCategory());
        asset.setIntroduceStatus(0);
        applyOwnership(asset, dto);
        asset.setResponsiblePerson(dto.getResponsiblePerson());
        // 存放地点用途白名单（design §4.12）：设备只能进生产/设备区，电脑/服务器进办公区，监控进安防/办公区
        if (dto.getSiteId() != null)
        {
            siteSupport.requireSiteForCategory(dto.getSiteId(), category);
        }
        asset.setRemark(dto.getRemark());
        try
        {
            assetInfoMapper.insert(asset);
        }
        catch (DuplicateKeyException e)
        {
            // 预检与 insert 之间有并发窗口：兜住 uk_asset_code 冲突，不把 SQL 原文泄露给前端
            throw new ServiceException("资产编号已存在：" + asset.getAssetCode());
        }

        saveExtension(asset, dto);
        saveProducts(asset, dto.getProducts());
        savePurchaseRelation(asset, dto.getPurchaseRelation());
        return asset.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAsset(AssetInfoSaveDTO dto)
    {
        if (dto.getId() == null)
        {
            throw new ServiceException("资产ID不能为空");
        }
        // 行锁与变更/报废口径一致：财务锁判定必须与写入落在同一个锁区间内
        AssetInfo existing = requireAssetForUpdate(dto.getId());
        validateBaseFields(dto);
        AssetCategory categoryForFirstAssign = resolveCategoryForUpdate(existing, dto);
        if (!Objects.equals(existing.getAssetCode(), dto.getAssetCode()))
        {
            throw new ServiceException("资产编号不允许修改");
        }
        if (!Objects.equals(existing.getAssetCategory(), dto.getAssetCategory()))
        {
            throw new ServiceException("资产大类不允许修改");
        }
        // 主档编辑不维护扩展/产品/采购关联（design §4.2 只列主数据）：显式拒绝，避免「保存成功但未生效」
        if (hasExtensionPayload(dto))
        {
            throw new ServiceException("主档编辑不支持维护扩展/产品/采购关联，请在建档时提交");
        }
        boolean financeLocked = isFinanceLocked(existing);
        // 已报废只允许改备注：财务/归属/业务字段任一变更都拒绝，且优先于其它锁报错
        if (STATUS_SCRAPPED.equals(existing.getAssetStatus())
                && (businessChanged(existing, dto) || financeChanged(existing, dto)
                        || ownershipChanged(existing, dto)))
        {
            throw new ServiceException("已报废资产仅允许修改备注");
        }
        if (financeLocked && financeChanged(existing, dto))
        {
            throw new ServiceException("已计提折旧，财务字段（原值/残值率/寿命/折旧方法）不允许修改");
        }
        if (ownershipChanged(existing, dto))
        {
            throw new ServiceException("部门/保管人/存放区域请通过变更单调整");
        }
        // 稀疏更新：只 set 允许修改的列（含显式 null 以支持清空），
        // 不把累计折旧/净值/状态/归属快照等并发敏感列用旧快照写回
        LambdaUpdateWrapper<AssetInfo> update = new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, existing.getId())
                .set(AssetInfo::getAssetName, dto.getAssetName().trim())
                .set(AssetInfo::getAliasName, dto.getAliasName())
                .set(AssetInfo::getSpecModel, dto.getSpecModel())
                .set(AssetInfo::getSerialNo, dto.getSerialNo())
                .set(AssetInfo::getNameplateNo, dto.getNameplateNo())
                .set(AssetInfo::getBrand, dto.getBrand())
                .set(AssetInfo::getManufacturer, dto.getManufacturer())
                .set(AssetInfo::getAgent, dto.getAgent())
                .set(AssetInfo::getUnit, StringUtils.isEmpty(dto.getUnit()) ? DEFAULT_UNIT : dto.getUnit())
                .set(AssetInfo::getPurchaseDate, dto.getPurchaseDate())
                .set(AssetInfo::getEnableDate, dto.getEnableDate())
                .set(AssetInfo::getAcquisitionType, dto.getAcquisitionType())
                .set(AssetInfo::getTaxType, dto.getTaxType())
                .set(AssetInfo::getMgmtCategory, dto.getMgmtCategory())
                .set(AssetInfo::getResponsiblePerson, dto.getResponsiblePerson())
                .set(AssetInfo::getRemark, dto.getRemark())
                .set(AssetInfo::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetInfo::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetInfo::getGmtModified, new Date());
        if (categoryForFirstAssign != null)
        {
            // 只在首次归类时写快照；已归类资产回传相同分类不刷新快照，保证历史名称不变
            update.set(AssetInfo::getCategoryId, categoryForFirstAssign.getId())
                    .set(AssetInfo::getCategoryCode, categoryForFirstAssign.getCategoryCode())
                    .set(AssetInfo::getCategoryName, categoryForFirstAssign.getCategoryName());
        }
        if (!financeLocked)
        {
            Long depreciationCategoryId = categoryForFirstAssign != null
                    ? categoryForFirstAssign.getId() : existing.getCategoryId();
            DepreciationParams depreciation =
                    resolveDepreciationForUpdate(existing, dto, depreciationCategoryId);
            update.set(AssetInfo::getOriginalValue, dto.getOriginalValue())
                    .set(AssetInfo::getResidualRate, depreciation.residualRate)
                    .set(AssetInfo::getResidualValue, depreciation.residualRate == null
                            ? existing.getResidualValue()
                            : calcResidualValue(dto.getOriginalValue(), depreciation.residualRate))
                    .set(AssetInfo::getNetValue, dto.getOriginalValue())
                    .set(AssetInfo::getUsefulLifeMonths, depreciation.usefulLifeMonths)
                    .set(AssetInfo::getDepreciationMethod, depreciation.depreciationMethod)
                    .set(AssetInfo::getDepreciationStartRule, depreciation.depreciationStartRule)
                    .set(AssetInfo::getDepreciationStartDate, dto.getDepreciationStartDate() != null
                            ? dto.getDepreciationStartDate() : existing.getDepreciationStartDate());
        }
        if (assetInfoMapper.update(null, update) <= 0)
        {
            throw new ServiceException("资产不存在或已删除：" + dto.getId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteAsset(Long id)
    {
        // 行锁：守卫通过后到逻辑删除前，不允许并发报修/点检/变更写入新台账
        AssetInfo existing = requireAssetForUpdate(id);
        if (!STATUS_IDLE.equals(existing.getAssetStatus()))
        {
            throw new ServiceException("仅闲置（IDLE）资产允许删除");
        }
        if (existing.getAccumulatedDepreciation() != null && existing.getAccumulatedDepreciation().signum() > 0)
        {
            throw new ServiceException("已计提折旧的资产不允许删除，请走报废流程");
        }
        if (hasBusinessRecords(id))
        {
            throw new ServiceException("已存在变更/点检/维修/折旧/报废/流转/设备档案等业务记录，请走报废流程");
        }
        // 同事务清理扩展与关联，避免孤儿行；产品关联挂在设备扩展行（equipment_id）上
        AssetEquipmentInfo equipment = equipmentMapper.selectOne(new LambdaQueryWrapper<AssetEquipmentInfo>()
                .eq(AssetEquipmentInfo::getAssetId, id).last("LIMIT 1"));
        if (equipment != null)
        {
            productMapper.delete(new LambdaQueryWrapper<AssetEquipmentProductRelation>()
                    .eq(AssetEquipmentProductRelation::getEquipmentId, equipment.getId()));
        }
        equipmentMapper.delete(new LambdaQueryWrapper<AssetEquipmentInfo>()
                .eq(AssetEquipmentInfo::getAssetId, id));
        purchaseMapper.delete(new LambdaQueryWrapper<AssetPurchaseRelation>()
                .eq(AssetPurchaseRelation::getAssetId, id));
        computerMapper.delete(new LambdaQueryWrapper<AssetComputerInfo>()
                .eq(AssetComputerInfo::getAssetId, id));
        serverMapper.delete(new LambdaQueryWrapper<AssetServerInfo>()
                .eq(AssetServerInfo::getAssetId, id));
        cameraMapper.delete(new LambdaQueryWrapper<AssetCameraInfo>()
                .eq(AssetCameraInfo::getAssetId, id));
        itInfoDeviceMapper.delete(new LambdaQueryWrapper<AssetItInfoDevice>()
                .eq(AssetItInfoDevice::getAssetId, id));
        itComputerMapper.delete(new LambdaQueryWrapper<AssetItComputer>()
                .eq(AssetItComputer::getAssetId, id));
        itServerMapper.delete(new LambdaQueryWrapper<AssetItServer>()
                .eq(AssetItServer::getAssetId, id));
        itPortableMapper.delete(new LambdaQueryWrapper<AssetItPortable>()
                .eq(AssetItPortable::getAssetId, id));
        assetInfoMapper.deleteById(id);
    }

    /**
     * 资产台账 Excel 导入：逐行独立事务，失败行不阻塞其它行。
     * <p>
     * 匹配键为资产编号：留空自动发号；填写时命中已有资产，是否覆盖由 updateSupport 决定。
     * 分类/部门/保管人/地点在导入前一次性预加载为内存字典，避免逐行查库。
     * </p>
     */
    @Override
    public String importAsset(List<AssetInfoExcelVO> list, boolean updateSupport)
    {
        if (list == null || list.isEmpty())
        {
            throw new ServiceException("导入数据为空，请填写 Excel 后重试");
        }
        for (AssetInfoExcelVO row : list)
        {
            if (row == null)
            {
                throw new ServiceException("Excel 表头与导入模板不一致，请下载最新模板后重新填写");
            }
        }
        // 分类编码比对不区分大小写（与库表排序规则一致）
        Map<String, AssetCategory> categoryByCode = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (AssetCategory category : categoryMapper.selectList(new LambdaQueryWrapper<>()))
        {
            categoryByCode.put(category.getCategoryCode(), category);
        }
        Map<String, PlatformOrg> deptByName = new HashMap<>();
        for (PlatformOrg dept : orgReadService.listAll())
        {
            String name = trimToNull(dept.getOrgName());
            if (name != null)
            {
                deptByName.putIfAbsent(name, dept);
            }
        }
        Map<String, List<User>> usersByKeyword = new HashMap<>();
        for (User user : userMapper.selectList(new LambdaQueryWrapper<>()))
        {
            addImportUser(usersByKeyword, user.getCnName(), user);
            addImportUser(usersByKeyword, user.getUserName(), user);
        }
        Map<String, Site> siteByCode = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Site site : siteMapper.selectList(new LambdaQueryWrapper<Site>()
                .eq(Site::getStatus, "ENABLED")))
        {
            siteByCode.put(site.getSiteCode(), site);
        }

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        List<String> failures = new ArrayList<>();
        // counters[0] 新增，counters[1] 更新
        int[] counters = new int[2];
        for (int i = 0; i < list.size(); i++)
        {
            AssetInfoExcelVO data = list.get(i);
            int rowNo = i + 2;
            try
            {
                transactionTemplate.executeWithoutResult(status -> importAssetRow(
                        data, updateSupport, categoryByCode, deptByName, usersByKeyword, siteByCode, counters));
            }
            catch (Exception e)
            {
                String code = trimToNull(data.getAssetCode());
                log.warn("资产导入第 {} 行处理失败: assetCode={}", rowNo, code, e);
                failures.add("第" + rowNo + "行" + (code == null ? "" : "[" + code + "]") + "："
                        + importErrorMessage(e));
            }
        }
        return buildImportMessage(counters, failures);
    }

    /** 单行导入：组装建档 DTO 并复用 insertAsset/updateAsset 的全部业务校验 */
    private void importAssetRow(AssetInfoExcelVO data, boolean updateSupport,
            Map<String, AssetCategory> categoryByCode, Map<String, PlatformOrg> deptByName,
            Map<String, List<User>> usersByKeyword, Map<String, Site> siteByCode, int[] counters)
    {
        String code = trimToNull(data.getAssetCode());
        String name = trimToNull(data.getAssetName());
        if (name == null)
        {
            throw new ServiceException("资产名称不能为空");
        }
        String categoryCode = trimToNull(data.getCategoryCode());
        if (categoryCode == null)
        {
            throw new ServiceException("资产分类编码不能为空");
        }
        AssetCategory category = categoryByCode.get(categoryCode);
        if (category == null)
        {
            throw new ServiceException("资产分类编码不存在：" + categoryCode);
        }
        // 停用/非末级分类直接拒绝，与建档同口径
        categoryService.requireEnabledLeafCategory(category.getId());

        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetCode(code);
        dto.setAssetName(name);
        dto.setAssetCategory(normalizeAssetCategory(trimToNull(data.getAssetCategory())));
        dto.setCategoryId(category.getId());
        dto.setSpecModel(trimToNull(data.getSpecModel()));
        dto.setSerialNo(trimToNull(data.getSerialNo()));
        dto.setBrand(trimToNull(data.getBrand()));
        dto.setUnit(trimToNull(data.getUnit()));
        dto.setPurchaseDate(parseImportDate(data.getPurchaseDate(), "购置日期"));
        dto.setEnableDate(parseImportDate(data.getEnableDate(), "启用日期"));
        dto.setAcquisitionType(normalizeAcquisitionType(trimToNull(data.getAcquisitionType())));
        dto.setOriginalValue(data.getOriginalValue());
        dto.setResidualRate(data.getResidualRate());
        dto.setUsefulLifeMonths(data.getUsefulLifeMonths());
        dto.setDepreciationMethod(normalizeDepreciationMethod(trimToNull(data.getDepreciationMethod())));
        dto.setDepreciationStartRule(normalizeStartRule(trimToNull(data.getDepreciationStartRule())));
        applyImportOwnership(dto, data, deptByName, usersByKeyword, siteByCode);
        dto.setDepreciationStartDate(parseImportDate(data.getDepreciationStartDate(), "折旧开始日期"));
        // 历史迁移快照：留空时 insertAsset 保持从零起算/按原值，普通模板行为不变
        dto.setAccumulatedDepreciation(data.getAccumulatedDepreciation());
        dto.setNetValue(data.getNetValue());
        dto.setAssetStatus(normalizeAssetStatus(trimToNull(data.getAssetStatus())));
        dto.setRemark(trimToNull(data.getRemark()));

        if (code == null)
        {
            applyImportAcquisitionDefault(dto);
            insertAsset(dto);
            counters[0]++;
            return;
        }
        AssetInfo existing = assetInfoMapper.selectOne(new LambdaQueryWrapper<AssetInfo>()
                .eq(AssetInfo::getAssetCode, code));
        if (existing == null)
        {
            // 唯一索引不区分 del_flag：曾被删除的编号不能复用
            if (assetInfoMapper.countByAssetCodeIncludeDeleted(code) > 0)
            {
                throw new ServiceException("资产编号已被已删除资产占用：" + code);
            }
            applyImportAcquisitionDefault(dto);
            insertAsset(dto);
            counters[0]++;
            return;
        }
        if (!updateSupport)
        {
            throw new ServiceException("资产编号已存在（如需覆盖更新请勾选对应选项）");
        }
        prepareImportUpdate(dto, existing, category);
        updateAsset(dto);
        counters[1]++;
    }

    /**
     * 导入覆盖更新：大类/分类不可变；Excel 留空的主档字段回填库内值，避免稀疏更新把原值清空。
     * 财务/归属字段留空时 updateAsset 会沿用库内值或直接拒绝，保持与手工编辑同口径。
     */
    private void prepareImportUpdate(AssetInfoSaveDTO dto, AssetInfo existing, AssetCategory category)
    {
        if (!Objects.equals(existing.getAssetCategory(), dto.getAssetCategory()))
        {
            throw new ServiceException("资产大类与库内不一致（库内为 " + existing.getAssetCategory() + "），大类不允许修改");
        }
        dto.setId(existing.getId());
        dto.setAssetCode(existing.getAssetCode());
        dto.setAssetCategory(existing.getAssetCategory());
        if (existing.getCategoryId() != null)
        {
            if (!Objects.equals(existing.getCategoryId(), category.getId()))
            {
                throw new ServiceException("资产分类建档后不允许直接修改，请通过资产分类调整流程处理");
            }
            dto.setCategoryId(existing.getCategoryId());
        }
        if (dto.getSpecModel() == null)
        {
            dto.setSpecModel(existing.getSpecModel());
        }
        if (dto.getSerialNo() == null)
        {
            dto.setSerialNo(existing.getSerialNo());
        }
        if (dto.getBrand() == null)
        {
            dto.setBrand(existing.getBrand());
        }
        if (dto.getAliasName() == null)
        {
            dto.setAliasName(existing.getAliasName());
        }
        if (dto.getNameplateNo() == null)
        {
            dto.setNameplateNo(existing.getNameplateNo());
        }
        if (dto.getManufacturer() == null)
        {
            dto.setManufacturer(existing.getManufacturer());
        }
        if (dto.getAgent() == null)
        {
            dto.setAgent(existing.getAgent());
        }
        if (dto.getTaxType() == null)
        {
            dto.setTaxType(existing.getTaxType());
        }
        if (dto.getMgmtCategory() == null)
        {
            dto.setMgmtCategory(existing.getMgmtCategory());
        }
        if (dto.getResponsiblePerson() == null)
        {
            dto.setResponsiblePerson(existing.getResponsiblePerson());
        }
        if (dto.getUnit() == null)
        {
            dto.setUnit(existing.getUnit());
        }
        if (dto.getPurchaseDate() == null)
        {
            dto.setPurchaseDate(existing.getPurchaseDate());
        }
        if (dto.getEnableDate() == null)
        {
            dto.setEnableDate(existing.getEnableDate());
        }
        if (dto.getRemark() == null)
        {
            dto.setRemark(existing.getRemark());
        }
        // 导入更新未填写取得方式时沿用库内值，不把已有口径静默改成内购
        if (dto.getAcquisitionType() == null)
        {
            dto.setAcquisitionType(existing.getAcquisitionType() == null
                    ? AssetConstants.DEFAULT_ACQUISITION_TYPE : existing.getAcquisitionType());
        }
    }

    /** 导入新增：取得方式留空按内购兜底（与存量回填口径一致） */
    private static void applyImportAcquisitionDefault(AssetInfoSaveDTO dto)
    {
        if (dto.getAcquisitionType() == null)
        {
            dto.setAcquisitionType(AssetConstants.DEFAULT_ACQUISITION_TYPE);
        }
    }

    /** 导入归属解析：部门按名称、保管人按姓名/工号、地点按编码，均只认启用数据 */
    private void applyImportOwnership(AssetInfoSaveDTO dto, AssetInfoExcelVO data,
            Map<String, PlatformOrg> deptByName, Map<String, List<User>> usersByKeyword,
            Map<String, Site> siteByCode)
    {
        String deptName = trimToNull(data.getDeptName());
        if (deptName != null)
        {
            PlatformOrg dept = deptByName.get(deptName);
            if (dept == null)
            {
                throw new ServiceException("使用部门不存在：" + deptName);
            }
            if (!"ACTIVE".equals(dept.getStatus()))
            {
                throw new ServiceException("使用部门已停用：" + deptName);
            }
            dto.setDeptId(dept.getId());
        }
        String custodian = trimToNull(data.getCustodianName());
        if (custodian != null)
        {
            List<User> users = usersByKeyword.get(custodian);
            if (users == null || users.isEmpty())
            {
                throw new ServiceException("保管人不存在：" + custodian);
            }
            if (users.size() > 1)
            {
                throw new ServiceException("保管人存在同名账号，请填写工号：" + custodian);
            }
            User user = users.get(0);
            if (!"0".equals(user.getStatus()))
            {
                throw new ServiceException("保管人已停用：" + custodian);
            }
            dto.setCustodianId(user.getUserId());
        }
        String siteCode = trimToNull(data.getSiteCode());
        if (siteCode != null)
        {
            Site site = siteByCode.get(siteCode);
            if (site == null)
            {
                throw new ServiceException("存放地点编码不存在或已停用：" + siteCode);
            }
            dto.setSiteId(site.getId());
        }
    }

    private static void addImportUser(Map<String, List<User>> usersByKeyword, String keyword, User user)
    {
        String key = trimToNull(keyword);
        if (key == null)
        {
            return;
        }
        List<User> users = usersByKeyword.computeIfAbsent(key, unused -> new ArrayList<>());
        for (User existing : users)
        {
            if (Objects.equals(existing.getUserId(), user.getUserId()))
            {
                return;
            }
        }
        users.add(user);
    }

    /** 取得方式兼容业务码与字典中文名；空值返回 null，由调用方决定兜底口径 */
    private static String normalizeAcquisitionType(String value)
    {
        if (value == null)
        {
            return null;
        }
        String code = value.toUpperCase(Locale.ROOT);
        if (AssetConstants.ALLOWED_ACQUISITION_TYPES.contains(code))
        {
            return code;
        }
        switch (value)
        {
            case "内购":
                return "DOMESTIC";
            case "外购":
                return "OVERSEAS";
            case "投入":
                return "CONTRIBUTED";
            default:
                throw new ServiceException("取得方式不合法：" + value);
        }
    }

    /** 大类兼容业务码与字典中文名 */
    private static String normalizeAssetCategory(String value)
    {
        if (value == null)
        {
            throw new ServiceException("资产大类不能为空");
        }
        String code = value.toUpperCase(Locale.ROOT);
        if (ALLOWED_CATEGORIES.contains(code))
        {
            return code;
        }
        switch (value)
        {
            case "生产设备":
                return CATEGORY_EQUIPMENT;
            case "电脑设备":
                return CATEGORY_COMPUTER;
            case "服务器":
                return CATEGORY_SERVER;
            case "监控设备":
                return CATEGORY_CAMERA;
            case "通用资产":
                return CATEGORY_GENERAL;
            default:
                throw new ServiceException("资产大类不合法：" + value);
        }
    }

    /** 折旧方法兼容业务码与字典中文名 */
    private static String normalizeDepreciationMethod(String value)
    {
        if (value == null)
        {
            return null;
        }
        String code = value.toUpperCase(Locale.ROOT);
        if (ALLOWED_DEPRECIATION_METHODS.contains(code))
        {
            return code;
        }
        if ("直线法".equals(value))
        {
            return "STRAIGHT_LINE";
        }
        if ("不计提".equals(value))
        {
            return "NONE";
        }
        throw new ServiceException("折旧方法不合法：" + value);
    }

    /** 折旧起算规则兼容业务码与字典中文名 */
    private static String normalizeStartRule(String value)
    {
        if (value == null)
        {
            return null;
        }
        String code = value.toUpperCase(Locale.ROOT);
        if (AssetCategoryConstants.ALLOWED_START_RULES.contains(code))
        {
            return code;
        }
        switch (value)
        {
            case "次月起算":
                return "NEXT_MONTH";
            case "当月起算":
                return "CURRENT_MONTH";
            case "人工指定":
                return "MANUAL";
            default:
                throw new ServiceException("折旧起算规则不合法：" + value);
        }
    }

    /** 资产状态兼容业务码与字典中文名；空值返回 null，由建档逻辑按保管人推断 */
    private static String normalizeAssetStatus(String value)
    {
        if (value == null)
        {
            return null;
        }
        String code = value.toUpperCase(Locale.ROOT);
        if (ALLOWED_ASSET_STATUSES.contains(code))
        {
            return code;
        }
        switch (value)
        {
            case "闲置":
                return STATUS_IDLE;
            case "在用":
                return STATUS_IN_USE;
            case "维修中":
                return STATUS_REPAIRING;
            case "已报废":
                return STATUS_SCRAPPED;
            default:
                throw new ServiceException("资产状态不合法：" + value);
        }
    }

    private static LocalDate parseImportDate(String value, String label)
    {
        String text = trimToNull(value);
        if (text == null)
        {
            return null;
        }
        try
        {
            return LocalDate.parse(text);
        }
        catch (DateTimeParseException e)
        {
            throw new ServiceException(label + "格式不正确（应为 yyyy-MM-dd）：" + text);
        }
    }

    private static String trimToNull(String value)
    {
        if (value == null)
        {
            return null;
        }
        String text = value.trim();
        return text.isEmpty() ? null : text;
    }

    private static String importErrorMessage(Exception e)
    {
        if (e instanceof ServiceException)
        {
            return e.getMessage();
        }
        Throwable cause = e.getCause();
        if (cause instanceof ServiceException)
        {
            return cause.getMessage();
        }
        return StringUtils.isEmpty(e.getMessage()) ? "导入失败" : e.getMessage();
    }

    private static String buildImportMessage(int[] counters, List<String> failures)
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

    private static String escapeHtml(String text)
    {
        if (text == null)
        {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override
    public IPage<AssetInfo> selectAssetPage(Page<AssetInfo> page, AssetInfoQuery query)
    {
        LambdaQueryWrapper<AssetInfo> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getAssetCode()))
            {
                wrapper.like(AssetInfo::getAssetCode, query.getAssetCode().trim());
            }
            if (StringUtils.isNotEmpty(query.getAssetName()))
            {
                wrapper.like(AssetInfo::getAssetName, query.getAssetName().trim());
            }
            if (StringUtils.isNotEmpty(query.getAssetCategory()))
            {
                wrapper.eq(AssetInfo::getAssetCategory, query.getAssetCategory());
            }
            if (query.getCategoryId() != null)
            {
                wrapper.in(AssetInfo::getCategoryId, resolveCategoryScopeIds(query.getCategoryId()));
            }
            if (StringUtils.isNotEmpty(query.getAssetStatus()))
            {
                wrapper.eq(AssetInfo::getAssetStatus, query.getAssetStatus());
            }
            if (query.getIntroduceStatus() != null)
            {
                wrapper.eq(AssetInfo::getIntroduceStatus, query.getIntroduceStatus());
            }
            if (StringUtils.isNotEmpty(query.getAcquisitionType()))
            {
                wrapper.eq(AssetInfo::getAcquisitionType, query.getAcquisitionType());
            }
            if (query.getDeptId() != null)
            {
                wrapper.eq(AssetInfo::getDeptId, query.getDeptId());
            }
            if (query.getCustodianId() != null)
            {
                wrapper.eq(AssetInfo::getCustodianId, query.getCustodianId());
            }
            if (query.getSiteId() != null)
            {
                wrapper.eq(AssetInfo::getSiteId, query.getSiteId());
            }
            if (StringUtils.isNotEmpty(query.getKeyword()))
            {
                String keyword = query.getKeyword().trim();
                wrapper.and(w -> w.like(AssetInfo::getAssetCode, keyword)
                        .or().like(AssetInfo::getAssetName, keyword));
            }
        }
        wrapper.orderByDesc(AssetInfo::getGmtCreate).orderByDesc(AssetInfo::getId);
        IPage<AssetInfo> result = assetInfoMapper.selectPage(page, wrapper);
        result.getRecords().forEach(this::applyDepreciationExpiry);
        return result;
    }

    @Override
    public AssetInfoDetailVO selectAssetDetail(Long id)
    {
        AssetInfo asset = requireAsset(id);
        applyDepreciationExpiry(asset);
        AssetInfoDetailVO vo = new AssetInfoDetailVO();
        vo.setAsset(asset);
        String category = asset.getAssetCategory();
        AssetEquipmentInfo equipment = null;
        if (CATEGORY_EQUIPMENT.equals(category))
        {
            equipment = equipmentMapper.selectOne(new LambdaQueryWrapper<AssetEquipmentInfo>()
                    .eq(AssetEquipmentInfo::getAssetId, id).last("LIMIT 1"));
            vo.setEquipment(equipment);
        }
        else if (CATEGORY_COMPUTER.equals(category))
        {
            vo.setComputer(computerMapper.selectOne(new LambdaQueryWrapper<AssetComputerInfo>()
                    .eq(AssetComputerInfo::getAssetId, id).last("LIMIT 1")));
        }
        else if (CATEGORY_SERVER.equals(category))
        {
            vo.setServer(serverMapper.selectOne(new LambdaQueryWrapper<AssetServerInfo>()
                    .eq(AssetServerInfo::getAssetId, id).last("LIMIT 1")));
        }
        else if (CATEGORY_CAMERA.equals(category))
        {
            vo.setCamera(cameraMapper.selectOne(new LambdaQueryWrapper<AssetCameraInfo>()
                    .eq(AssetCameraInfo::getAssetId, id).last("LIMIT 1")));
        }
        vo.setPurchaseRelation(purchaseMapper.selectOne(new LambdaQueryWrapper<AssetPurchaseRelation>()
                .eq(AssetPurchaseRelation::getAssetId, id).last("LIMIT 1")));
        vo.setProducts(equipment == null ? Collections.emptyList()
                : productMapper.selectList(new LambdaQueryWrapper<AssetEquipmentProductRelation>()
                        .eq(AssetEquipmentProductRelation::getEquipmentId, equipment.getId())
                        .orderByAsc(AssetEquipmentProductRelation::getId)));
        return vo;
    }

    @Override
    public List<AssetTimelineVO> selectTimeline(Long id)
    {
        requireAsset(id);
        List<AssetTimelineVO> timeline = new ArrayList<>();

        for (AssetChangeRecord record : changeRecordMapper.selectList(new LambdaQueryWrapper<AssetChangeRecord>()
                .eq(AssetChangeRecord::getAssetId, id)))
        {
            String content = StringUtils.isEmpty(record.getChangeReason())
                    ? record.getChangeType() : record.getChangeType() + "：" + record.getChangeReason();
            timeline.add(line("CHANGE", record.getChangeNo(), "资产变更", content, toLocalDateTime(record.getGmtCreate())));
        }
        for (AssetBusinessRecordView record : businessRecordViewMapper.selectInspectionRecords(id))
        {
            timeline.add(line("INSPECTION", record.getBusinessNo(), "点检记录", record.getSummary(), record.getOccurredAt()));
        }
        for (AssetBusinessRecordView record : businessRecordViewMapper.selectRepairRecords(id))
        {
            timeline.add(line("REPAIR", record.getBusinessNo(), "维修工单", record.getSummary(), record.getOccurredAt()));
        }
        // 折旧明细是独立子资源权限：只有 asset:info:query 的账号不得顺带读到计提数据，
        // 无权限时连折旧表也不查
        if (SecurityUtils.hasPermi("asset:depreciation:query"))
        {
            for (AssetDepreciationDetail detail : depreciationDetailMapper.selectList(new LambdaQueryWrapper<AssetDepreciationDetail>()
                    .eq(AssetDepreciationDetail::getAssetId, id)))
            {
                String content = "计提期间 " + detail.getPeriodMonth() + "，本月折旧 " + detail.getMonthDepreciationAmount();
                timeline.add(line("DEPRECIATION", detail.getPeriodMonth(), "计提折旧", content, toLocalDateTime(detail.getGmtCreate())));
            }
        }
        for (AssetScrapRecord record : scrapRecordMapper.selectList(new LambdaQueryWrapper<AssetScrapRecord>()
                .eq(AssetScrapRecord::getAssetId, id)))
        {
            timeline.add(line("SCRAP", record.getScrapNo(), "资产报废", record.getScrapReason(),
                    record.getScrapDate() == null ? null : record.getScrapDate().atStartOfDay()));
        }
        timeline.sort(Comparator.comparing(AssetTimelineVO::getOccurTime,
                Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder())));
        return timeline;
    }

    @Override
    public AssetInfoStatsVO selectStats()
    {
        AssetInfoStatsVO stats = new AssetInfoStatsVO();
        stats.setTotalCount(assetInfoMapper.selectCount(new LambdaQueryWrapper<AssetInfo>()));
        stats.setInUseCount(assetInfoMapper.selectCount(new LambdaQueryWrapper<AssetInfo>()
                .eq(AssetInfo::getAssetStatus, STATUS_IN_USE)));
        stats.setRepairingCount(assetInfoMapper.selectCount(new LambdaQueryWrapper<AssetInfo>()
                .eq(AssetInfo::getAssetStatus, STATUS_REPAIRING)));
        BigDecimal netValueTotal = assetInfoMapper.sumNetValueExcludingScrapped();
        stats.setNetValueTotal(netValueTotal == null ? BigDecimal.ZERO : netValueTotal);
        return stats;
    }

    @Override
    public List<AssetInfo> selectOptions(String keyword)
    {
        // 前端用该结果同时做「变更/报废/点检」的归属与财务快照回显，列必须够用；
        // 点检执行还要按 assetCategory 匹配模板，缺列会导致整条链路不可用
        LambdaQueryWrapper<AssetInfo> wrapper = new LambdaQueryWrapper<AssetInfo>()
                .select(AssetInfo::getId, AssetInfo::getAssetCode, AssetInfo::getAssetName,
                        AssetInfo::getAssetStatus, AssetInfo::getAssetCategory,
                        AssetInfo::getCategoryId, AssetInfo::getCategoryCode, AssetInfo::getCategoryName,
                        AssetInfo::getCustodianId, AssetInfo::getCustodianName,
                        AssetInfo::getDeptName, AssetInfo::getSiteName,
                        AssetInfo::getOriginalValue, AssetInfo::getAccumulatedDepreciation, AssetInfo::getNetValue)
                .ne(AssetInfo::getAssetStatus, STATUS_SCRAPPED)
                .orderByAsc(AssetInfo::getAssetCode)
                .last("LIMIT " + OPTION_LIMIT);
        if (StringUtils.isNotEmpty(keyword))
        {
            String trimmed = keyword.trim();
            wrapper.and(w -> w.like(AssetInfo::getAssetCode, trimmed)
                    .or().like(AssetInfo::getAssetName, trimmed));
        }
        return assetInfoMapper.selectList(wrapper);
    }

    /**
     * 填充折旧到期派生字段：到期日 = 折旧开始日期 + 使用寿命(月)，今天不早于到期日视为已到期；
     * 缺折旧开始日期或使用寿命时两字段置空，前端显示「-」。
     */
    private void applyDepreciationExpiry(AssetInfo asset)
    {
        LocalDate expireDate = asset.getDepreciationStartDate() == null || asset.getUsefulLifeMonths() == null
                ? null
                : asset.getDepreciationStartDate().plusMonths(asset.getUsefulLifeMonths());
        asset.setDepreciationExpireDate(expireDate);
        asset.setDepreciationExpired(expireDate == null ? null : !LocalDate.now().isBefore(expireDate));
    }

    /** 主数据必填与取值范围校验（design §4.1 第 1 条） */
    private void validateBaseFields(AssetInfoSaveDTO dto)
    {
        if (StringUtils.isEmpty(dto.getAssetName()))
        {
            throw new ServiceException("资产名称不能为空");
        }
        if (StringUtils.isEmpty(dto.getAssetCategory()))
        {
            throw new ServiceException("资产大类不能为空");
        }
        if (!ALLOWED_CATEGORIES.contains(dto.getAssetCategory()))
        {
            throw new ServiceException("资产大类不合法：" + dto.getAssetCategory());
        }
        if (StringUtils.isEmpty(dto.getAcquisitionType()))
        {
            throw new ServiceException("取得方式不能为空");
        }
        if (!AssetConstants.ALLOWED_ACQUISITION_TYPES.contains(dto.getAcquisitionType()))
        {
            throw new ServiceException("取得方式不合法：" + dto.getAcquisitionType());
        }
        if (StringUtils.isNotEmpty(dto.getDepreciationMethod())
                && !ALLOWED_DEPRECIATION_METHODS.contains(dto.getDepreciationMethod()))
        {
            throw new ServiceException("折旧方法不合法：" + dto.getDepreciationMethod());
        }
        if (dto.getOriginalValue() == null || dto.getOriginalValue().signum() < 0)
        {
            throw new ServiceException("原值不能为空且不能为负数");
        }
        if (dto.getResidualRate() != null && (dto.getResidualRate().signum() < 0
                || dto.getResidualRate().compareTo(HUNDRED) > 0))
        {
            throw new ServiceException("残值率必须在0~100之间");
        }
        if (dto.getUsefulLifeMonths() != null && dto.getUsefulLifeMonths() <= 0)
        {
            throw new ServiceException("使用寿命必须大于0");
        }
        // BORY-12-0347：客户端自报状态必须在业务码白名单内（Excel 通道已由 normalizeAssetStatus 转码），
        // 这里同时做规范化（去空格、空串视为未指定），建档/编辑/导入共用同一入口
        if (dto.getAssetStatus() != null)
        {
            String status = dto.getAssetStatus().trim();
            if (status.isEmpty())
            {
                dto.setAssetStatus(null);
            }
            else if (!ALLOWED_ASSET_STATUSES.contains(status))
            {
                throw new ServiceException("资产状态不合法：" + status);
            }
            else
            {
                dto.setAssetStatus(status);
            }
        }
        // 折旧快照有界：累计折旧只能落在 [0, 原值]，杜绝负净值入库
        BigDecimal accumulated = dto.getAccumulatedDepreciation();
        if (accumulated != null)
        {
            if (accumulated.signum() < 0)
            {
                throw new ServiceException("累计折旧不能为负数");
            }
            if (accumulated.compareTo(dto.getOriginalValue()) > 0)
            {
                throw new ServiceException("累计折旧不能超过原值");
            }
        }
        // 净值必须与 原值-累计折旧 一致，不接受客户端独立编造的净值快照
        if (dto.getNetValue() != null)
        {
            if (dto.getNetValue().signum() < 0)
            {
                throw new ServiceException("净值不能为负数");
            }
            BigDecimal derived = dto.getOriginalValue()
                    .subtract(accumulated == null ? BigDecimal.ZERO : accumulated);
            if (dto.getNetValue().compareTo(derived) != 0)
            {
                throw new ServiceException("净值必须等于原值减累计折旧");
            }
        }
    }

    /**
     * 建档折旧参数：用户显式填写 > 分类默认值 > 方法默认值。
     * 年限/残值率都没有默认值时直接拒绝，提示人工填写，不擅自写入未经财务确认的数值。
     */
    private DepreciationParams resolveDepreciationForCreate(AssetInfoSaveDTO dto, AssetCategory category)
    {
        AssetCategoryDepreciation rule = categoryDepreciationService.selectEnabledByCategoryId(category.getId());
        String method = firstNonEmpty(dto.getDepreciationMethod(),
                rule == null ? null : rule.getDepreciationMethod(), DEFAULT_DEPRECIATION_METHOD);
        Integer months = dto.getUsefulLifeMonths() != null ? dto.getUsefulLifeMonths()
                : (rule == null ? null : rule.getUsefulLifeMonths());
        BigDecimal rate = dto.getResidualRate() != null ? dto.getResidualRate()
                : (rule == null ? null : rule.getResidualRate());
        String startRule = firstNonEmpty(dto.getDepreciationStartRule(),
                rule == null ? null : rule.getDepreciationStartRule(),
                AssetCategoryConstants.DEFAULT_START_RULE);
        if (months == null)
        {
            throw new ServiceException("该分类未配置默认预计使用年限，请填写预计使用年限（月）");
        }
        if (rate == null)
        {
            throw new ServiceException("该分类未配置默认净残值率，请填写预计净残值率");
        }
        validateDepreciationParams(method, months, rate, startRule);
        if ("MANUAL".equals(startRule) && dto.getDepreciationStartDate() == null)
        {
            throw new ServiceException("折旧起算规则为人工指定时，必须填写折旧开始日期");
        }
        return new DepreciationParams(method, months, rate, startRule);
    }

    /**
     * 编辑折旧参数：未提交时沿用库内值；历史缺失且本次归类时用分类默认值补齐。
     * 只改名称等非财务字段时，不因历史参数不完整而阻塞保存。
     */
    private DepreciationParams resolveDepreciationForUpdate(AssetInfo existing, AssetInfoSaveDTO dto, Long categoryId)
    {
        String method = firstNonEmpty(dto.getDepreciationMethod(), existing.getDepreciationMethod());
        Integer months = dto.getUsefulLifeMonths() != null
                ? dto.getUsefulLifeMonths() : existing.getUsefulLifeMonths();
        BigDecimal rate = dto.getResidualRate() != null ? dto.getResidualRate() : existing.getResidualRate();
        String startRule = firstNonEmpty(dto.getDepreciationStartRule(), existing.getDepreciationStartRule());

        if ((months == null || rate == null) && categoryId != null)
        {
            AssetCategoryDepreciation rule = categoryDepreciationService.selectEnabledByCategoryId(categoryId);
            if (rule != null)
            {
                method = firstNonEmpty(method, rule.getDepreciationMethod());
                months = months != null ? months : rule.getUsefulLifeMonths();
                rate = rate != null ? rate : rule.getResidualRate();
                startRule = firstNonEmpty(startRule, rule.getDepreciationStartRule());
            }
        }
        method = firstNonEmpty(method, DEFAULT_DEPRECIATION_METHOD);
        startRule = firstNonEmpty(startRule, AssetCategoryConstants.DEFAULT_START_RULE);

        boolean touched = dto.getDepreciationMethod() != null || dto.getUsefulLifeMonths() != null
                || dto.getResidualRate() != null || dto.getDepreciationStartRule() != null;
        if (touched)
        {
            validateDepreciationParams(method, months, rate, startRule);
            if ("MANUAL".equals(startRule) && dto.getDepreciationStartDate() == null
                    && existing.getDepreciationStartDate() == null)
            {
                throw new ServiceException("折旧起算规则为人工指定时，必须填写折旧开始日期");
            }
        }
        return new DepreciationParams(method, months, rate, startRule);
    }

    /**
     * 编辑时的分类规则：历史未归类允许首次归类；已归类只接受原样回传，不允许直接改分类。
     *
     * @return 首次归类对应的分类实体；无需写快照时返回 null
     */
    private AssetCategory resolveCategoryForUpdate(AssetInfo existing, AssetInfoSaveDTO dto)
    {
        if (dto.getCategoryId() == null)
        {
            return null;
        }
        if (existing.getCategoryId() == null)
        {
            return categoryService.requireEnabledLeafCategory(dto.getCategoryId());
        }
        if (!Objects.equals(existing.getCategoryId(), dto.getCategoryId()))
        {
            throw new ServiceException("资产分类建档后不允许直接修改，请通过资产分类调整流程处理");
        }
        return null;
    }

    /** 分类过滤范围：末级直接匹配；非末级按路径前缀包含整棵子树 */
    private List<Long> resolveCategoryScopeIds(Long categoryId)
    {
        AssetCategory category = categoryMapper.selectById(categoryId);
        if (category == null || Integer.valueOf(1).equals(category.getIsLeaf()))
        {
            return List.of(categoryId);
        }
        List<AssetCategory> subtree = categoryMapper.selectList(new LambdaQueryWrapper<AssetCategory>()
                .likeRight(AssetCategory::getCategoryPath, category.getCategoryPath()));
        if (subtree.isEmpty())
        {
            return List.of(categoryId);
        }
        List<Long> ids = new ArrayList<>();
        for (AssetCategory row : subtree)
        {
            ids.add(row.getId());
        }
        return ids;
    }

    private void validateDepreciationParams(String method, Integer months, BigDecimal rate, String startRule)
    {
        if (StringUtils.isEmpty(method) || !ALLOWED_DEPRECIATION_METHODS.contains(method))
        {
            throw new ServiceException("折旧方法不合法：" + method);
        }
        if (months == null || months <= 0)
        {
            throw new ServiceException("预计使用年限必须大于0");
        }
        if (rate == null || rate.signum() < 0 || rate.compareTo(HUNDRED) > 0)
        {
            throw new ServiceException("预计净残值率必须在0~100之间");
        }
        if (StringUtils.isEmpty(startRule) || !AssetCategoryConstants.ALLOWED_START_RULES.contains(startRule))
        {
            throw new ServiceException("折旧起算规则不合法：" + startRule);
        }
    }

    private static String firstNonEmpty(String... values)
    {
        for (String value : values)
        {
            if (StringUtils.isNotEmpty(value))
            {
                return value;
            }
        }
        return null;
    }

    /** 分类与扩展匹配校验（design §4.1 第 6 条） */
    private void validateExtensionMatches(String category, AssetInfoSaveDTO dto)
    {
        if (!CATEGORY_EQUIPMENT.equals(category) && dto.getEquipment() != null)
        {
            throw new ServiceException("仅设备类资产可填写设备扩展信息");
        }
        if (!CATEGORY_COMPUTER.equals(category) && dto.getComputer() != null)
        {
            throw new ServiceException("仅电脑类资产可填写电脑扩展信息");
        }
        if (!CATEGORY_SERVER.equals(category) && dto.getServer() != null)
        {
            throw new ServiceException("仅服务器类资产可填写服务器扩展信息");
        }
        if (!CATEGORY_CAMERA.equals(category) && dto.getCamera() != null)
        {
            throw new ServiceException("仅监控类资产可填写监控扩展信息");
        }
        if (!CATEGORY_EQUIPMENT.equals(category) && dto.getProducts() != null && !dto.getProducts().isEmpty())
        {
            throw new ServiceException("仅设备类资产可维护可生产产品");
        }
    }

    /** 归属快照回填：部门/保管人/区域不存在直接拒绝（design §4.1 第 5 条） */
    private void applyOwnership(AssetInfo asset, AssetInfoSaveDTO dto)
    {
        if (dto.getDeptId() != null)
        {
            PlatformOrg dept = orgReadService.getById(dto.getDeptId());
            if (dept == null)
            {
                throw new ServiceException("使用部门不存在：" + dto.getDeptId());
            }
            asset.setDeptId(dept.getId());
            asset.setDeptName(dept.getOrgName());
        }
        if (dto.getCustodianId() != null)
        {
            User user = userService.selectUserById(dto.getCustodianId());
            if (user == null)
            {
                throw new ServiceException("保管人不存在：" + dto.getCustodianId());
            }
            asset.setCustodianId(user.getUserId());
            asset.setCustodianName(StringUtils.isNotEmpty(user.getCnName()) ? user.getCnName() : user.getUserName());
        }
        if (dto.getSiteId() != null)
        {
            siteSupport.applySite(asset, dto.getSiteId());
        }
    }

    /**
     * 扩展落库：只写与资产大类匹配的那个对象。
     * 分类扩展全部可选填，核心字段为空视为未填写扩展，跳过落库避免空行。
     */
    private void saveExtension(AssetInfo asset, AssetInfoSaveDTO dto)
    {
        AssetEquipmentInfo equipment = dto.getEquipment();
        if (equipment != null && StringUtils.isNotEmpty(equipment.getEquipmentType()))
        {
            equipment.setId(null);
            equipment.setCompanyId(asset.getCompanyId());
            equipment.setAssetId(asset.getId());
            if (StringUtils.isEmpty(equipment.getEquipmentCode())) equipment.setEquipmentCode(asset.getAssetCode());
            if (StringUtils.isEmpty(equipment.getEquipmentName())) equipment.setEquipmentName(asset.getAssetName());
            if (StringUtils.isEmpty(equipment.getEquipmentStatus())) equipment.setEquipmentStatus("RUNNING");
            equipmentMapper.insert(equipment);
        }
        AssetComputerInfo computer = dto.getComputer();
        if (computer != null && StringUtils.isNotEmpty(computer.getComputerType()))
        {
            computer.setId(null);
            computer.setCompanyId(asset.getCompanyId());
            computer.setAssetId(asset.getId());
            if (StringUtils.isEmpty(computer.getComputerCode())) computer.setComputerCode(asset.getAssetCode());
            if (StringUtils.isEmpty(computer.getComputerName())) computer.setComputerName(asset.getAssetName());
            if (StringUtils.isEmpty(computer.getComputerStatus())) computer.setComputerStatus("IN_USE");
            computerMapper.insert(computer);
        }
        AssetServerInfo server = dto.getServer();
        if (server != null && StringUtils.isNotEmpty(server.getHostname()))
        {
            server.setId(null);
            server.setCompanyId(asset.getCompanyId());
            server.setAssetId(asset.getId());
            if (StringUtils.isEmpty(server.getServerCode())) server.setServerCode(asset.getAssetCode());
            if (StringUtils.isEmpty(server.getServerName())) server.setServerName(asset.getAssetName());
            if (StringUtils.isEmpty(server.getServerType())) server.setServerType("PHYSICAL");
            if (StringUtils.isEmpty(server.getServiceStatus())) server.setServiceStatus("RUNNING");
            server.setDeviceCode(deviceCodeSupport.ensure(server.getDeviceCode()));
            serverMapper.insert(server);
        }
        AssetCameraInfo camera = dto.getCamera();
        if (camera != null && StringUtils.isNotEmpty(camera.getCameraType()))
        {
            camera.setId(null);
            camera.setCompanyId(asset.getCompanyId());
            camera.setAssetId(asset.getId());
            if (StringUtils.isEmpty(camera.getCameraCode())) camera.setCameraCode(asset.getAssetCode());
            if (StringUtils.isEmpty(camera.getCameraName())) camera.setCameraName(asset.getAssetName());
            if (StringUtils.isEmpty(camera.getCameraStatus())) camera.setCameraStatus("ONLINE");
            cameraMapper.insert(camera);
        }
    }

    /** 可生产产品落库：挂在设备扩展行（equipment_id）上，物料快照由服务端回填（design §4.1 第 7 条） */
    private void saveProducts(AssetInfo asset, List<AssetEquipmentProductRelation> products)
    {
        if (products == null || products.isEmpty())
        {
            return;
        }
        AssetEquipmentInfo equipment = equipmentMapper.selectOne(new LambdaQueryWrapper<AssetEquipmentInfo>()
                .eq(AssetEquipmentInfo::getAssetId, asset.getId()).last("LIMIT 1"));
        if (equipment == null)
        {
            throw new ServiceException("可生产产品需先填写设备扩展信息（设备类型不能为空）");
        }
        List<Long> ids = products.stream().map(AssetEquipmentProductRelation::getProductId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, Material> materials = ids.isEmpty() ? Collections.emptyMap()
                : materialMapper.selectByIds(ids).stream()
                        .collect(Collectors.toMap(Material::getId, Function.identity(), (a, b) -> a));
        Set<Long> seen = new HashSet<>();
        for (AssetEquipmentProductRelation row : products)
        {
            if (row.getProductId() == null || !seen.add(row.getProductId()))
            {
                // 重复物料会撞设备产品唯一索引；提前拒绝，不把 SQL 原文泄给前端
                throw new ServiceException("可生产产品的物料为空或重复：" + row.getProductId());
            }
            Material material = materials.get(row.getProductId());
            if (material == null)
            {
                throw new ServiceException("物料不存在：" + row.getProductId());
            }
            row.setId(null);
            row.setCompanyId(asset.getCompanyId());
            row.setFactoryId(equipment.getFactoryId());
            row.setPlantCode(equipment.getPlantCode());
            row.setEquipmentId(equipment.getId());
            row.setProductCode(material.getMaterialCode());
            row.setProductName(material.getMaterialName());
            if (row.getPriorityLevel() == null) row.setPriorityLevel(10);
            if (row.getStatus() == null) row.setStatus(1);
            if (row.getVersion() == null) row.setVersion(0);
            productMapper.insert(row);
        }
    }

    /** 采购关联落库（design §4.1 第 8 条） */
    private void savePurchaseRelation(AssetInfo asset, AssetPurchaseRelation relation)
    {
        if (relation == null)
        {
            return;
        }
        relation.setId(null);
        relation.setCompanyId(asset.getCompanyId());
        relation.setAssetId(asset.getId());
        purchaseMapper.insert(relation);
    }

    /**
     * 编号为空走统一编码引擎发号，非空校验唯一（design §4.1 第 2 条）。
     * ASSET_INFO 规则的分段为「分类代码-年月-流水」，分类段取上下文 categoryCode。
     */
    private String resolveAssetCode(String assetCode, String categoryCode)
    {
        if (StringUtils.isEmpty(assetCode))
        {
            Map<String, Object> context = new HashMap<>();
            context.put("categoryCode", categoryCode);
            return businessNumberService.generate(RULE_CODE_ASSET, context);
        }
        String code = assetCode.trim();
        // 包含已逻辑删除行：唯一键 uk_asset_code 不区分 del_flag
        if (assetInfoMapper.countByAssetCodeIncludeDeleted(code) > 0)
        {
            throw new ServiceException("资产编号已存在：" + code);
        }
        return code;
    }

    /** 财务锁：已有累计折旧或存在折旧明细（design §4.2） */
    private boolean isFinanceLocked(AssetInfo asset)
    {
        if (asset.getAccumulatedDepreciation() != null && asset.getAccumulatedDepreciation().signum() > 0)
        {
            return true;
        }
        return depreciationDetailMapper.selectCount(new LambdaQueryWrapper<AssetDepreciationDetail>()
                .eq(AssetDepreciationDetail::getAssetId, asset.getId())) > 0;
    }

    /**
     * 财务字段变更判定：只比较请求里显式给出的字段。
     * 编辑表单不回传折旧方法（或未改动的字段）时不应误判为「财务变更」而抢先于归属锁报错。
     */
    private boolean financeChanged(AssetInfo existing, AssetInfoSaveDTO dto)
    {
        return decimalChanged(dto.getOriginalValue(), existing.getOriginalValue())
                || decimalChanged(dto.getResidualRate(), existing.getResidualRate())
                || changed(dto.getUsefulLifeMonths(), existing.getUsefulLifeMonths())
                || changed(dto.getDepreciationMethod(), existing.getDepreciationMethod())
                || changed(dto.getDepreciationStartRule(), existing.getDepreciationStartRule())
                || changed(dto.getDepreciationStartDate(), existing.getDepreciationStartDate());
    }

    /** 归属/位置变更判定：主档编辑不允许改，必须走变更单 */
    private boolean ownershipChanged(AssetInfo existing, AssetInfoSaveDTO dto)
    {
        return changed(dto.getDeptId(), existing.getDeptId())
                || changed(dto.getCustodianId(), existing.getCustodianId())
                || changed(dto.getSiteId(), existing.getSiteId());
    }

    /** 已报废资产的业务字段变更判定：只允许改备注 */
    private boolean businessChanged(AssetInfo existing, AssetInfoSaveDTO dto)
    {
        return changed(dto.getAssetName(), existing.getAssetName())
                || changed(dto.getAliasName(), existing.getAliasName())
                || changed(dto.getSpecModel(), existing.getSpecModel())
                || changed(dto.getSerialNo(), existing.getSerialNo())
                || changed(dto.getNameplateNo(), existing.getNameplateNo())
                || changed(dto.getBrand(), existing.getBrand())
                || changed(dto.getManufacturer(), existing.getManufacturer())
                || changed(dto.getAgent(), existing.getAgent())
                || changed(dto.getUnit(), existing.getUnit())
                || changed(dto.getPurchaseDate(), existing.getPurchaseDate())
                || changed(dto.getEnableDate(), existing.getEnableDate())
                || changed(dto.getAcquisitionType(), existing.getAcquisitionType())
                || changed(dto.getTaxType(), existing.getTaxType())
                || changed(dto.getMgmtCategory(), existing.getMgmtCategory())
                || changed(dto.getResponsiblePerson(), existing.getResponsiblePerson())
                || changed(dto.getCategoryId(), existing.getCategoryId());
    }

    /** 删除守卫：变更/点检/维修/折旧/报废/流转/EAM 设备档案任一有记录即拒绝（design §4.9） */
    private boolean hasBusinessRecords(Long assetId)
    {
        return changeRecordMapper.selectCount(new LambdaQueryWrapper<AssetChangeRecord>()
                .eq(AssetChangeRecord::getAssetId, assetId)) > 0
                || businessRecordViewMapper.countInspectionRecords(assetId) > 0
                || businessRecordViewMapper.countRepairRecords(assetId) > 0
                || depreciationDetailMapper.selectCount(new LambdaQueryWrapper<AssetDepreciationDetail>()
                        .eq(AssetDepreciationDetail::getAssetId, assetId)) > 0
                || scrapRecordMapper.selectCount(new LambdaQueryWrapper<AssetScrapRecord>()
                        .eq(AssetScrapRecord::getAssetId, assetId)) > 0
                || itTransferLogMapper.selectCount(new LambdaQueryWrapper<AssetTransferLog>()
                        .eq(AssetTransferLog::getAssetId, assetId)) > 0
                || businessRecordViewMapper.countEamEquipments(assetId) > 0;
    }

    private AssetInfo requireAsset(Long id)
    {
        AssetInfo asset = id == null ? null : assetInfoMapper.selectById(id);
        if (asset == null)
        {
            throw new ServiceException("资产不存在或已删除：" + id);
        }
        return asset;
    }

    /** 编辑/删除前锁行；selectByIdForUpdate 不过滤 del_flag，需自行排除已删行 */
    private AssetInfo requireAssetForUpdate(Long id)
    {
        AssetInfo asset = id == null ? null : assetInfoMapper.selectByIdForUpdate(id);
        if (asset == null || DEL_FLAG_DELETED.equals(asset.getDelFlag()))
        {
            throw new ServiceException("资产不存在或已删除：" + id);
        }
        return asset;
    }

    /** 主档编辑不支持维护扩展/产品/采购关联，请求携带则拒绝 */
    private boolean hasExtensionPayload(AssetInfoSaveDTO dto)
    {
        return dto.getEquipment() != null || dto.getComputer() != null || dto.getServer() != null
                || dto.getCamera() != null || dto.getPurchaseRelation() != null
                || (dto.getProducts() != null && !dto.getProducts().isEmpty());
    }

    private BigDecimal calcResidualValue(BigDecimal originalValue, BigDecimal residualRate)
    {
        return originalValue.multiply(residualRate).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    /** 请求值非空且与库内不一致才视为变更；null 表示本次不修改该字段 */
    private static boolean changed(Object dtoValue, Object existingValue)
    {
        return dtoValue != null && !Objects.equals(dtoValue, existingValue);
    }

    /** BigDecimal 按数值比较，避免请求体与库内 scale 不同（100000 vs 100000.00）被误判为变更 */
    private static boolean decimalChanged(BigDecimal dtoValue, BigDecimal existingValue)
    {
        return dtoValue != null && (existingValue == null || dtoValue.compareTo(existingValue) != 0);
    }

    private static LocalDateTime toLocalDateTime(Date date)
    {
        return date == null ? null : date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    private static AssetTimelineVO line(String bizType, String bizNo, String title, String content,
            LocalDateTime occurTime)
    {
        AssetTimelineVO vo = new AssetTimelineVO();
        vo.setBizType(bizType);
        vo.setBizNo(bizNo);
        vo.setTitle(title);
        vo.setContent(content);
        vo.setOccurTime(occurTime);
        return vo;
    }

    /** 折旧参数解析结果（仅在本次写库时使用，不单独落库） */
    private static final class DepreciationParams
    {
        private final String depreciationMethod;
        private final Integer usefulLifeMonths;
        private final BigDecimal residualRate;
        private final String depreciationStartRule;

        private DepreciationParams(String depreciationMethod, Integer usefulLifeMonths,
                BigDecimal residualRate, String depreciationStartRule)
        {
            this.depreciationMethod = depreciationMethod;
            this.usefulLifeMonths = usefulLifeMonths;
            this.residualRate = residualRate;
            this.depreciationStartRule = depreciationStartRule;
        }
    }
}
