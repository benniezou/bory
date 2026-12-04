package com.bory.asset.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetCameraInfo;
import com.bory.asset.domain.AssetChangeRecord;
import com.bory.asset.domain.AssetComputerInfo;
import com.bory.asset.domain.AssetConstants;
import com.bory.asset.domain.AssetDepreciationDetail;
import com.bory.asset.domain.AssetEquipmentInfo;
import com.bory.asset.domain.AssetEquipmentProductRelation;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.AssetInspectionRecord;
import com.bory.asset.domain.AssetPurchaseRelation;
import com.bory.asset.domain.AssetRepairRecord;
import com.bory.asset.domain.AssetScrapRecord;
import com.bory.asset.domain.AssetServerInfo;
import com.bory.asset.domain.dto.AssetInfoQuery;
import com.bory.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.asset.domain.vo.AssetInfoDetailVO;
import com.bory.asset.domain.vo.AssetInfoStatsVO;
import com.bory.asset.domain.vo.AssetTimelineVO;
import com.bory.asset.mapper.AssetCameraInfoMapper;
import com.bory.asset.mapper.AssetChangeRecordMapper;
import com.bory.asset.mapper.AssetComputerInfoMapper;
import com.bory.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.asset.mapper.AssetEquipmentProductRelationMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.mapper.AssetInspectionRecordMapper;
import com.bory.asset.mapper.AssetPurchaseRelationMapper;
import com.bory.asset.mapper.AssetRepairRecordMapper;
import com.bory.asset.mapper.AssetScrapRecordMapper;
import com.bory.asset.mapper.AssetServerInfoMapper;
import com.bory.asset.service.IAssetInfoService;
import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.ISysDeptService;
import com.bory.system.service.ISysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    private static final String DEFAULT_DEPRECIATION_METHOD = "STRAIGHT_LINE";
    private static final String DEFAULT_UNIT = "台";
    private static final String RULE_CODE_ASSET = "ASSET_INFO";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** 下拉选项上限：只给前端搜索选择用，不需要全量 */
    private static final int OPTION_LIMIT = 50;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetSiteSupport siteSupport;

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

    @Autowired
    private AssetInspectionRecordMapper inspectionRecordMapper;

    @Autowired
    private AssetRepairRecordMapper repairRecordMapper;

    @Autowired
    private AssetDepreciationDetailMapper depreciationDetailMapper;

    @Autowired
    private AssetScrapRecordMapper scrapRecordMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private ISysDeptService deptService;

    @Autowired
    private ISysUserService userService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertAsset(AssetInfoSaveDTO dto)
    {
        validateBaseFields(dto);
        String category = dto.getAssetCategory();
        validateExtensionMatches(category, dto);

        AssetInfo asset = new AssetInfo();
        asset.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        asset.setAssetCode(resolveAssetCode(dto.getAssetCode()));
        asset.setAssetName(dto.getAssetName().trim());
        asset.setAssetCategory(category);
        asset.setSpecModel(dto.getSpecModel());
        asset.setSerialNo(dto.getSerialNo());
        asset.setBrand(dto.getBrand());
        asset.setUnit(StringUtils.isEmpty(dto.getUnit()) ? DEFAULT_UNIT : dto.getUnit());
        asset.setPurchaseDate(dto.getPurchaseDate());
        asset.setEnableDate(dto.getEnableDate());
        asset.setOriginalValue(dto.getOriginalValue());
        asset.setResidualRate(dto.getResidualRate());
        asset.setResidualValue(calcResidualValue(dto.getOriginalValue(), dto.getResidualRate()));
        asset.setAccumulatedDepreciation(BigDecimal.ZERO);
        asset.setNetValue(dto.getOriginalValue());
        asset.setUsefulLifeMonths(dto.getUsefulLifeMonths());
        asset.setDepreciationMethod(StringUtils.isEmpty(dto.getDepreciationMethod())
                ? DEFAULT_DEPRECIATION_METHOD : dto.getDepreciationMethod());
        asset.setAssetStatus(dto.getCustodianId() != null ? STATUS_IN_USE : STATUS_IDLE);
        applyOwnership(asset, dto);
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
                .set(AssetInfo::getSpecModel, dto.getSpecModel())
                .set(AssetInfo::getSerialNo, dto.getSerialNo())
                .set(AssetInfo::getBrand, dto.getBrand())
                .set(AssetInfo::getUnit, StringUtils.isEmpty(dto.getUnit()) ? DEFAULT_UNIT : dto.getUnit())
                .set(AssetInfo::getPurchaseDate, dto.getPurchaseDate())
                .set(AssetInfo::getEnableDate, dto.getEnableDate())
                .set(AssetInfo::getRemark, dto.getRemark())
                .set(AssetInfo::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetInfo::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetInfo::getGmtModified, new Date());
        if (!financeLocked)
        {
            update.set(AssetInfo::getOriginalValue, dto.getOriginalValue())
                    .set(AssetInfo::getResidualRate, dto.getResidualRate())
                    .set(AssetInfo::getResidualValue, calcResidualValue(dto.getOriginalValue(), dto.getResidualRate()))
                    .set(AssetInfo::getNetValue, dto.getOriginalValue())
                    .set(AssetInfo::getUsefulLifeMonths, dto.getUsefulLifeMonths())
                    .set(AssetInfo::getDepreciationMethod, StringUtils.isEmpty(dto.getDepreciationMethod())
                            ? existing.getDepreciationMethod() : dto.getDepreciationMethod());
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
            throw new ServiceException("已存在变更/点检/维修/折旧/报废等业务记录，请走报废流程");
        }
        // 同事务清理扩展与关联，避免孤儿行
        equipmentMapper.delete(new LambdaQueryWrapper<AssetEquipmentInfo>()
                .eq(AssetEquipmentInfo::getAssetId, id));
        productMapper.delete(new LambdaQueryWrapper<AssetEquipmentProductRelation>()
                .eq(AssetEquipmentProductRelation::getAssetId, id));
        purchaseMapper.delete(new LambdaQueryWrapper<AssetPurchaseRelation>()
                .eq(AssetPurchaseRelation::getAssetId, id));
        computerMapper.delete(new LambdaQueryWrapper<AssetComputerInfo>()
                .eq(AssetComputerInfo::getAssetId, id));
        serverMapper.delete(new LambdaQueryWrapper<AssetServerInfo>()
                .eq(AssetServerInfo::getAssetId, id));
        cameraMapper.delete(new LambdaQueryWrapper<AssetCameraInfo>()
                .eq(AssetCameraInfo::getAssetId, id));
        assetInfoMapper.deleteById(id);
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
            if (StringUtils.isNotEmpty(query.getAssetStatus()))
            {
                wrapper.eq(AssetInfo::getAssetStatus, query.getAssetStatus());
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
        return assetInfoMapper.selectPage(page, wrapper);
    }

    @Override
    public AssetInfoDetailVO selectAssetDetail(Long id)
    {
        AssetInfo asset = requireAsset(id);
        AssetInfoDetailVO vo = new AssetInfoDetailVO();
        vo.setAsset(asset);
        String category = asset.getAssetCategory();
        if (CATEGORY_EQUIPMENT.equals(category))
        {
            vo.setEquipment(equipmentMapper.selectOne(new LambdaQueryWrapper<AssetEquipmentInfo>()
                    .eq(AssetEquipmentInfo::getAssetId, id).last("LIMIT 1")));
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
        vo.setProducts(productMapper.selectList(new LambdaQueryWrapper<AssetEquipmentProductRelation>()
                .eq(AssetEquipmentProductRelation::getAssetId, id)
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
        for (AssetInspectionRecord record : inspectionRecordMapper.selectList(new LambdaQueryWrapper<AssetInspectionRecord>()
                .eq(AssetInspectionRecord::getAssetId, id)))
        {
            timeline.add(line("INSPECTION", record.getRecordNo(), "点检记录", record.getOverallResult(), record.getInspectTime()));
        }
        for (AssetRepairRecord record : repairRecordMapper.selectList(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getAssetId, id)))
        {
            LocalDateTime occurTime = record.getCompletedTime() != null
                    ? record.getCompletedTime() : toLocalDateTime(record.getGmtCreate());
            timeline.add(line("REPAIR", record.getRepairNo(), "维修工单", record.getFaultDesc(), occurTime));
        }
        for (AssetDepreciationDetail detail : depreciationDetailMapper.selectList(new LambdaQueryWrapper<AssetDepreciationDetail>()
                .eq(AssetDepreciationDetail::getAssetId, id)))
        {
            String content = "计提期间 " + detail.getPeriodMonth() + "，本月折旧 " + detail.getMonthDepreciationAmount();
            timeline.add(line("DEPRECIATION", detail.getPeriodMonth(), "计提折旧", content, toLocalDateTime(detail.getGmtCreate())));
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
        if (StringUtils.isNotEmpty(dto.getDepreciationMethod())
                && !ALLOWED_DEPRECIATION_METHODS.contains(dto.getDepreciationMethod()))
        {
            throw new ServiceException("折旧方法不合法：" + dto.getDepreciationMethod());
        }
        if (dto.getOriginalValue() == null || dto.getOriginalValue().signum() < 0)
        {
            throw new ServiceException("原值不能为空且不能为负数");
        }
        if (dto.getResidualRate() == null || dto.getResidualRate().signum() < 0
                || dto.getResidualRate().compareTo(HUNDRED) > 0)
        {
            throw new ServiceException("残值率必须在0~100之间");
        }
        if (dto.getUsefulLifeMonths() == null || dto.getUsefulLifeMonths() <= 0)
        {
            throw new ServiceException("使用寿命必须大于0");
        }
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
            SysDept dept = deptService.selectDeptById(dto.getDeptId());
            if (dept == null)
            {
                throw new ServiceException("使用部门不存在：" + dto.getDeptId());
            }
            asset.setDeptId(dept.getDeptId());
            asset.setDeptName(dept.getDeptName());
        }
        if (dto.getCustodianId() != null)
        {
            SysUser user = userService.selectUserById(dto.getCustodianId());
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

    /** 扩展落库：只写与资产大类匹配的那个对象 */
    private void saveExtension(AssetInfo asset, AssetInfoSaveDTO dto)
    {
        if (dto.getEquipment() != null)
        {
            AssetEquipmentInfo equipment = dto.getEquipment();
            equipment.setId(null);
            equipment.setCompanyId(asset.getCompanyId());
            equipment.setAssetId(asset.getId());
            equipmentMapper.insert(equipment);
        }
        if (dto.getComputer() != null)
        {
            AssetComputerInfo computer = dto.getComputer();
            computer.setId(null);
            computer.setCompanyId(asset.getCompanyId());
            computer.setAssetId(asset.getId());
            computerMapper.insert(computer);
        }
        if (dto.getServer() != null)
        {
            AssetServerInfo server = dto.getServer();
            server.setId(null);
            server.setCompanyId(asset.getCompanyId());
            server.setAssetId(asset.getId());
            serverMapper.insert(server);
        }
        if (dto.getCamera() != null)
        {
            AssetCameraInfo camera = dto.getCamera();
            camera.setId(null);
            camera.setCompanyId(asset.getCompanyId());
            camera.setAssetId(asset.getId());
            cameraMapper.insert(camera);
        }
    }

    /** 可生产产品落库：物料快照由服务端回填，不信任前端（design §4.1 第 7 条） */
    private void saveProducts(AssetInfo asset, List<AssetEquipmentProductRelation> products)
    {
        if (products == null || products.isEmpty())
        {
            return;
        }
        List<Long> ids = products.stream().map(AssetEquipmentProductRelation::getMaterialId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, Material> materials = ids.isEmpty() ? Collections.emptyMap()
                : materialMapper.selectByIds(ids).stream()
                        .collect(Collectors.toMap(Material::getId, Function.identity(), (a, b) -> a));
        Set<Long> seen = new HashSet<>();
        for (AssetEquipmentProductRelation row : products)
        {
            if (row.getMaterialId() == null || !seen.add(row.getMaterialId()))
            {
                // 重复物料会撞 uk_eq_prod_asset_material；提前拒绝，不把 SQL 原文泄给前端
                throw new ServiceException("可生产产品的物料为空或重复：" + row.getMaterialId());
            }
            Material material = materials.get(row.getMaterialId());
            if (material == null)
            {
                throw new ServiceException("物料不存在：" + row.getMaterialId());
            }
            row.setId(null);
            row.setCompanyId(asset.getCompanyId());
            row.setAssetId(asset.getId());
            row.setMaterialCode(material.getMaterialCode());
            row.setMaterialName(material.getMaterialName());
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

    /** 编号为空走编码中心发号，非空校验唯一（design §4.1 第 2 条） */
    private String resolveAssetCode(String assetCode)
    {
        if (StringUtils.isEmpty(assetCode))
        {
            return businessCodeService.generate(RULE_CODE_ASSET);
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
                || changed(dto.getDepreciationMethod(), existing.getDepreciationMethod());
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
                || changed(dto.getSpecModel(), existing.getSpecModel())
                || changed(dto.getSerialNo(), existing.getSerialNo())
                || changed(dto.getBrand(), existing.getBrand())
                || changed(dto.getUnit(), existing.getUnit())
                || changed(dto.getPurchaseDate(), existing.getPurchaseDate())
                || changed(dto.getEnableDate(), existing.getEnableDate());
    }

    /** 删除守卫：变更/点检/维修/折旧/报废任一有记录即拒绝（design §4.9） */
    private boolean hasBusinessRecords(Long assetId)
    {
        return changeRecordMapper.selectCount(new LambdaQueryWrapper<AssetChangeRecord>()
                .eq(AssetChangeRecord::getAssetId, assetId)) > 0
                || inspectionRecordMapper.selectCount(new LambdaQueryWrapper<AssetInspectionRecord>()
                        .eq(AssetInspectionRecord::getAssetId, assetId)) > 0
                || repairRecordMapper.selectCount(new LambdaQueryWrapper<AssetRepairRecord>()
                        .eq(AssetRepairRecord::getAssetId, assetId)) > 0
                || depreciationDetailMapper.selectCount(new LambdaQueryWrapper<AssetDepreciationDetail>()
                        .eq(AssetDepreciationDetail::getAssetId, assetId)) > 0
                || scrapRecordMapper.selectCount(new LambdaQueryWrapper<AssetScrapRecord>()
                        .eq(AssetScrapRecord::getAssetId, assetId)) > 0;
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
}
