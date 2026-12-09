package com.bory.eam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetEquipmentInfo;
import com.bory.asset.domain.AssetInfo;
import com.bory.eam.domain.AssetRepairRecord;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.eam.domain.EamCalibrationRecord;
import com.bory.eam.domain.EamMaintenanceTask;
import com.bory.eam.mapper.AssetRepairRecordMapper;
import com.bory.eam.mapper.EamCalibrationRecordMapper;
import com.bory.eam.mapper.EamMaintenanceTaskMapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetImportQuery;
import com.bory.eam.domain.vo.AssetImportCandidateVO;
import com.bory.eam.domain.vo.AssetImportResultVO;
import com.bory.eam.domain.vo.EamEquipmentDetailVO;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.service.IEamEquipmentService;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 设备档案服务实现：从固定资产 B 门类引入设备并生成快照。
 *
 * @author bory
 */
@Service
public class EamEquipmentServiceImpl implements IEamEquipmentService
{
    /** 资产报废状态 */
    private static final String STATUS_SCRAPPED = "SCRAPPED";

    /** B 设备门类编码前缀 */
    private static final String CATEGORY_PREFIX_B = "B";

    /** 设备运营编号规则（sys_number_rule.business_type）：EQP-yyyyMM-00001 */
    private static final String RULE_CODE_EQUIPMENT = "EQUIPMENT";

    @Autowired
    private EamEquipmentMapper equipmentMapper;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetCategoryMapper assetCategoryMapper;

    @Autowired
    private AssetEquipmentInfoMapper assetEquipmentInfoMapper;

    @Autowired
    private AssetRepairRecordMapper assetRepairRecordMapper;

    @Autowired
    private EamMaintenanceTaskMapper maintenanceTaskMapper;

    @Autowired
    private EamCalibrationRecordMapper calibrationRecordMapper;

    @Autowired
    private BusinessNumberService businessNumberService;

    @Override
    public List<AssetImportCandidateVO> selectImportCandidates(AssetImportQuery query)
    {
        // 用副本承载条件，不改入参（避免重复调用时转义结果被二次转义）
        AssetImportQuery cond = new AssetImportQuery();
        cond.setCategoryId(query == null ? null : query.getCategoryId());
        cond.setKeyword(escapeLike(query == null ? null : query.getKeyword()));
        if (cond.getCategoryId() != null)
        {
            // 前置校验：分类不存在或不在 B 子树时明确报错，避免静默空列表
            AssetCategory category = assetCategoryMapper.selectById(cond.getCategoryId());
            if (category == null || !isEquipmentCategory(category))
            {
                throw new ServiceException("分类不存在或不属于设备门类(B)");
            }
        }
        return equipmentMapper.selectImportCandidates(cond);
    }

    @Override
    @Transactional
    public AssetImportResultVO importEquipments(List<Long> assetIds)
    {
        if (assetIds == null || assetIds.isEmpty())
        {
            throw new ServiceException("请选择要引入的资产");
        }
        AssetImportResultVO result = new AssetImportResultVO();
        List<AssetImportResultVO.SkipItem> skipped = new ArrayList<>();
        int success = 0;
        for (Long assetId : assetIds)
        {
            AssetInfo asset = assetId == null ? null : assetInfoMapper.selectById(assetId);
            if (asset == null)
            {
                skipped.add(skip(assetId, null, null, "资产不存在"));
                continue;
            }
            AssetCategory category = asset.getCategoryId() == null ? null
                    : assetCategoryMapper.selectById(asset.getCategoryId());
            if (category == null || !isEquipmentCategory(category))
            {
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "分类不在设备门类(B)"));
                continue;
            }
            if (STATUS_SCRAPPED.equals(asset.getAssetStatus()))
            {
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "资产已报废"));
                continue;
            }
            Long exists = equipmentMapper.selectCount(new LambdaQueryWrapper<EamEquipment>()
                    .eq(EamEquipment::getAssetId, assetId));
            if (exists != null && exists > 0)
            {
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "已引入设备"));
                continue;
            }
            AssetEquipmentInfo extension = assetEquipmentInfoMapper.selectOne(
                    new LambdaQueryWrapper<AssetEquipmentInfo>()
                            .eq(AssetEquipmentInfo::getAssetId, assetId).last("LIMIT 1"));
            try
            {
                EamEquipment equipment = buildSnapshot(asset, category, extension);
                // 设备编号独立于固定资产编号，只在建档时取号；取号与插入同事务，整批回滚则不占号
                equipment.setEquipCode(businessNumberService.generate(RULE_CODE_EQUIPMENT, Collections.emptyMap()));
                equipmentMapper.insert(equipment);
                success++;
            }
            catch (DuplicateKeyException e)
            {
                // 唯一键冲突降级为跳过，不拖垮整批（部分成功语义）：
                // 资产维度已存在多为并发重复引入；设备编码维度冲突为跨公司同编号
                String msg = e.getMessage() == null ? "" : e.getMessage();
                String reason = msg.contains("uk_equip_code_active") ? "设备编码已被其他公司占用" : "已引入设备";
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), reason));
            }
        }
        result.setSuccessCount(success);
        result.setSkipCount(skipped.size());
        result.setSkipped(skipped);
        return result;
    }

    @Override
    public EamEquipment buildSnapshot(AssetInfo asset, AssetCategory category, AssetEquipmentInfo extension)
    {
        EamEquipment eq = new EamEquipment();
        eq.setCompanyId(asset.getCompanyId());
        // 工厂/工厂编码仅资产设备扩展表持有，扩展缺失时取默认值
        eq.setFactoryId(extension != null && extension.getFactoryId() != null ? extension.getFactoryId() : 0L);
        eq.setPlantCode(extension != null && extension.getPlantCode() != null ? extension.getPlantCode() : "");
        eq.setAssetId(asset.getId());
        eq.setAssetName(asset.getAssetName());
        eq.setCategoryId(category.getId());
        eq.setCategoryCode(category.getCategoryCode());
        eq.setCategoryName(category.getCategoryName());
        eq.setModelSpec(extension != null && extension.getEquipmentModel() != null
                ? extension.getEquipmentModel() : asset.getSpecModel());
        eq.setManufacturer(extension != null && extension.getManufacturer() != null
                ? extension.getManufacturer() : asset.getBrand());
        eq.setSerialNo(extension != null && extension.getSerialNumber() != null
                ? extension.getSerialNumber() : asset.getSerialNo());
        eq.setUnit(asset.getUnit());
        eq.setEnableDate(extension != null && extension.getCommissionDate() != null
                ? extension.getCommissionDate()
                : (asset.getEnableDate() != null ? asset.getEnableDate() : asset.getPurchaseDate()));
        eq.setAssetValue(asset.getOriginalValue());
        eq.setResponsiblePerson(asset.getCustodianName());
        eq.setStatus(mapStatus(asset.getAssetStatus()));
        return eq;
    }

    @Override
    public String mapStatus(String assetStatus)
    {
        if ("IDLE".equals(assetStatus))
        {
            return "STANDBY";
        }
        if ("REPAIRING".equals(assetStatus))
        {
            return "REPAIRING";
        }
        return "RUNNING";
    }

    @Override
    public IPage<EamEquipment> selectEamEquipmentPage(Page<EamEquipment> page, EamEquipment query)
    {
        // 关键字转义通配符，避免 % _ 被当作模糊匹配符
        String equipCode = escapeLike(query.getEquipCode());
        String assetName = escapeLike(query.getAssetName());
        // 分类树筛选：非末级节点按 category_path 展开整棵子树
        List<Long> categoryScope = query.getCategoryId() == null ? null
                : resolveCategoryScopeIds(query.getCategoryId());
        LambdaQueryWrapper<EamEquipment> w = new LambdaQueryWrapper<EamEquipment>()
                .like(equipCode != null, EamEquipment::getEquipCode, equipCode)
                .like(assetName != null, EamEquipment::getAssetName, assetName)
                .in(categoryScope != null, EamEquipment::getCategoryId, categoryScope)
                .eq(query.getStatus() != null && !query.getStatus().isEmpty(),
                        EamEquipment::getStatus, query.getStatus())
                .eq(query.getWorkshop() != null && !query.getWorkshop().isEmpty(),
                        EamEquipment::getWorkshop, query.getWorkshop())
                .orderByAsc(EamEquipment::getEquipCode);
        return equipmentMapper.selectPage(page, w);
    }

    @Override
    public EamEquipmentDetailVO selectEamEquipmentDetail(Long id)
    {
        EamEquipment eq = equipmentMapper.selectById(id);
        if (eq == null)
        {
            return null;
        }
        EamEquipmentDetailVO vo = new EamEquipmentDetailVO();
        vo.setEquipment(eq);
        vo.setAsset(assetInfoMapper.selectById(eq.getAssetId()));
        vo.setRecentRepairs(assetRepairRecordMapper.selectList(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getAssetId, eq.getAssetId())
                .orderByDesc(AssetRepairRecord::getGmtCreate)
                .last("LIMIT 5")));
        vo.setRecentMaintenances(maintenanceTaskMapper.selectList(new LambdaQueryWrapper<EamMaintenanceTask>()
                .eq(EamMaintenanceTask::getEquipId, eq.getId())
                .orderByDesc(EamMaintenanceTask::getGmtCreate)
                .last("LIMIT 5")));
        vo.setRecentCalibrations(calibrationRecordMapper.selectList(new LambdaQueryWrapper<EamCalibrationRecord>()
                .eq(EamCalibrationRecord::getEquipId, eq.getId())
                .orderByDesc(EamCalibrationRecord::getGmtCreate)
                .last("LIMIT 5")));
        return vo;
    }

    @Override
    public int updateEamEquipment(EamEquipment equipment)
    {
        OptimisticLockUtils.requireVersion(equipment.getVersion(), "设备档案");
        EamEquipment existing = equipmentMapper.selectById(equipment.getId());
        if (existing == null)
        {
            throw new ServiceException("设备不存在");
        }
        // 资产来源字段只读：以库中值为准，仅允许运营字段与备注
        existing.setWorkshop(equipment.getWorkshop());
        existing.setLineName(equipment.getLineName());
        existing.setResponsiblePerson(equipment.getResponsiblePerson());
        existing.setRemark(equipment.getRemark());
        // 状态由维修/保养/点检业务联动写入：仅报废允许手工修改（需资产已报废）
        if (equipment.getStatus() != null && !equipment.getStatus().equals(existing.getStatus()))
        {
            if (!STATUS_SCRAPPED.equals(equipment.getStatus()))
            {
                throw new ServiceException("设备状态由维修/保养/点检业务联动，不支持手工修改");
            }
            AssetInfo asset = assetInfoMapper.selectById(existing.getAssetId());
            if (asset == null || !STATUS_SCRAPPED.equals(asset.getAssetStatus()))
            {
                throw new ServiceException("资产未报废，不能将设备置为已报废");
            }
            existing.setStatus(STATUS_SCRAPPED);
        }
        // 以客户端提交的版本号作为 WHERE 条件，防并发编辑静默覆盖
        existing.setVersion(equipment.getVersion());
        int rows = equipmentMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "设备档案");
        return rows;
    }

    @Override
    @Transactional
    public int deleteEamEquipmentByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的设备");
        }
        List<EamEquipment> equipments = equipmentMapper.selectBatchIds(Arrays.asList(ids));
        if (equipments.isEmpty())
        {
            return 0;
        }
        List<Long> assetIds = equipments.stream().map(EamEquipment::getAssetId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (!assetIds.isEmpty())
        {
            List<AssetRepairRecord> unfinished = assetRepairRecordMapper.selectList(
                    new LambdaQueryWrapper<AssetRepairRecord>()
                            .in(AssetRepairRecord::getAssetId, assetIds)
                            .in(AssetRepairRecord::getRepairStatus, "PENDING", "REPAIRING"));
            if (!unfinished.isEmpty())
            {
                Map<Long, String> codeByAsset = equipments.stream()
                        .filter(e -> e.getAssetId() != null)
                        .collect(Collectors.toMap(EamEquipment::getAssetId, EamEquipment::getEquipCode, (a, b) -> a));
                String codes = unfinished.stream()
                        .map(r -> codeByAsset.getOrDefault(r.getAssetId(), String.valueOf(r.getAssetId())))
                        .distinct().collect(Collectors.joining("、"));
                throw new ServiceException("设备[" + codes + "]存在未完结维修工单，不能删除");
            }
        }
        // design §5.1/§6：存在未完成保养任务（计划中/执行中）同样拒绝，避免任务成为孤儿
        List<Long> equipIds = equipments.stream().map(EamEquipment::getId).collect(Collectors.toList());
        Long openTasks = maintenanceTaskMapper.selectCount(new LambdaQueryWrapper<EamMaintenanceTask>()
                .in(EamMaintenanceTask::getEquipId, equipIds)
                .in(EamMaintenanceTask::getStatus, "SCHEDULED", "EXECUTING"));
        if (openTasks != null && openTasks > 0)
        {
            throw new ServiceException("存在未完成的保养任务，不能删除设备");
        }
        return equipmentMapper.deleteBatchIds(Arrays.asList(ids));
    }

    @Override
    public String syncAssetSnapshot(Long id)
    {
        EamEquipment eq = equipmentMapper.selectById(id);
        if (eq == null)
        {
            throw new ServiceException("设备不存在");
        }
        AssetInfo asset = assetInfoMapper.selectById(eq.getAssetId());
        if (asset == null)
        {
            throw new ServiceException("关联资产不存在");
        }
        AssetCategory category = assetCategoryMapper.selectById(asset.getCategoryId());
        AssetEquipmentInfo extension = assetEquipmentInfoMapper.selectOne(
                new LambdaQueryWrapper<AssetEquipmentInfo>()
                        .eq(AssetEquipmentInfo::getAssetId, asset.getId()).last("LIMIT 1"));
        EamEquipment snapshot = buildSnapshot(asset, category, extension);
        // 只刷新资产来源字段，运营字段（设备编号/车间/产线/责任人/状态/备注）保留
        eq.setAssetName(snapshot.getAssetName());
        eq.setCategoryId(snapshot.getCategoryId());
        eq.setCategoryCode(snapshot.getCategoryCode());
        eq.setCategoryName(snapshot.getCategoryName());
        eq.setModelSpec(snapshot.getModelSpec());
        eq.setManufacturer(snapshot.getManufacturer());
        eq.setSerialNo(snapshot.getSerialNo());
        eq.setUnit(snapshot.getUnit());
        eq.setEnableDate(snapshot.getEnableDate());
        eq.setAssetValue(snapshot.getAssetValue());
        equipmentMapper.updateById(eq);
        // 来源资产已报废：不自动置设备报废（需人工二次确认），返回提示由前端展示
        if (STATUS_SCRAPPED.equals(asset.getAssetStatus()))
        {
            return "来源资产已报废，请人工确认设备报废";
        }
        return null;
    }

    /** 分类过滤范围：末级直接匹配；非末级按路径前缀包含整棵子树 */
    private List<Long> resolveCategoryScopeIds(Long categoryId)
    {
        AssetCategory category = assetCategoryMapper.selectById(categoryId);
        if (category == null || Integer.valueOf(1).equals(category.getIsLeaf()))
        {
            return List.of(categoryId);
        }
        List<AssetCategory> subtree = assetCategoryMapper.selectList(new LambdaQueryWrapper<AssetCategory>()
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

    /** 分类是否属于 B 设备门类（层级编码口径 category_code，而非国标码 national_code） */
    private boolean isEquipmentCategory(AssetCategory category)
    {
        return category.getCategoryCode() != null && category.getCategoryCode().startsWith(CATEGORY_PREFIX_B);
    }

    /** LIKE 关键字转义：剔首尾空格并转义通配符，避免 % _ 被当通配符匹配 */
    private String escapeLike(String keyword)
    {
        if (keyword == null)
        {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty())
        {
            return null;
        }
        return trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private AssetImportResultVO.SkipItem skip(Long assetId, String code, String name, String reason)
    {
        AssetImportResultVO.SkipItem item = new AssetImportResultVO.SkipItem();
        item.setAssetId(assetId);
        item.setAssetCode(code);
        item.setAssetName(name);
        item.setReason(reason);
        return item;
    }
}
