package com.bory.eam.equipment.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.port.AssetArchivePort;
import com.bory.eam.repair.domain.AssetRepairRecord;
import com.bory.eam.calibration.domain.EamCalibrationRecord;
import com.bory.eam.maintenance.domain.EamMaintTask;
import com.bory.eam.repair.mapper.AssetRepairRecordMapper;
import com.bory.eam.calibration.mapper.EamCalibrationRecordMapper;
import com.bory.eam.maintenance.mapper.EamMaintTaskMapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.domain.dto.AssetImportQuery;
import com.bory.eam.equipment.domain.vo.AssetImportCandidateVO;
import com.bory.eam.equipment.domain.vo.AssetImportResultVO;
import com.bory.eam.equipment.domain.vo.EamEquipmentDetailVO;
import com.bory.eam.equipment.mapper.EamEquipmentMapper;
import com.bory.eam.equipment.service.IEamEquipmentService;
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
 * <p>持久化落点在统一设备身份主表 {@code md_equipment}（实体 {@link EamEquipment} 的
 * {@code @TableField} 做列词表换算），{@code eam_equipment} 自 2026-12-09 起不再被本服务读写。</p>
 *
 * @author bory
 */
@Service
public class EamEquipmentServiceImpl implements IEamEquipmentService
{
    private static final Logger log = LoggerFactory.getLogger(EamEquipmentServiceImpl.class);
    /** 资产报废状态 */
    private static final String STATUS_SCRAPPED = "SCRAPPED";

    /** B 设备门类编码前缀 */
    private static final String CATEGORY_PREFIX_B = "B";

    /** 设备运营编号规则（sys_number_rule.business_type）：EQP-yyyyMM-00001 */
    private static final String RULE_CODE_EQUIPMENT = "EQUIPMENT";

    /** 建档来源：由固定资产引入（md_equipment.management_source 取值之一） */
    private static final String SOURCE_ASSET_IMPORT = "ASSET_IMPORT";

    /** 设备大类兜底：分类编码前缀不在已知档位时 */
    private static final String TYPE_OTHER = "OTHER";

    @Autowired
    private EamEquipmentMapper equipmentMapper;

    @Autowired
    private AssetArchivePort assetArchivePort;

    @Autowired
    private AssetRepairRecordMapper assetRepairRecordMapper;

    @Autowired
    private EamMaintTaskMapper maintenanceTaskMapper;

    @Autowired
    private EamCalibrationRecordMapper calibrationRecordMapper;

    @Autowired
    private BusinessNumberService businessNumberService;

    @Override
    public List<AssetImportCandidateVO> selectImportCandidates(AssetImportQuery query)
    {
        Long categoryId = query == null ? null : query.getCategoryId();
        String keyword = query == null ? null : query.getKeyword();
        if (categoryId != null)
        {
            // 前置校验：分类不存在或不在 B 子树时明确报错，避免静默空列表
            AssetArchivePort.AssetCategoryRef category = assetArchivePort.findCategoryById(categoryId);
            if (category == null || !isEquipmentCategory(category))
            {
                throw new ServiceException("分类不存在或不属于设备门类(B)");
            }
        }
        List<AssetArchivePort.AssetSnapshot> candidates =
                assetArchivePort.findEquipmentImportCandidates(keyword, categoryId);
        List<AssetImportCandidateVO> result = new ArrayList<>();
        if (candidates == null)
        {
            return result;
        }
        for (AssetArchivePort.AssetSnapshot asset : candidates)
        {
            if (asset == null)
            {
                continue;
            }
            AssetImportCandidateVO vo = new AssetImportCandidateVO();
            vo.setAssetId(asset.getId());
            vo.setAssetCode(asset.getAssetCode());
            vo.setAssetName(asset.getAssetName());
            vo.setCategoryId(asset.getCategoryId());
            vo.setCategoryName(asset.getCategoryName());
            vo.setSpecModel(asset.getSpecModel());
            vo.setOriginalValue(asset.getOriginalValue());
            vo.setCustodianName(asset.getCustodianName());
            vo.setDeptName(asset.getDeptName());
            vo.setAssetStatus(asset.getAssetStatus());
            result.add(vo);
        }
        return result;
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
            AssetArchivePort.AssetSnapshot asset = assetId == null ? null : assetArchivePort.findAssetById(assetId);
            if (asset == null)
            {
                skipped.add(skip(assetId, null, null, "资产不存在"));
                continue;
            }
            AssetArchivePort.AssetCategoryRef category = asset.getCategoryId() == null ? null
                    : assetArchivePort.findCategoryById(asset.getCategoryId());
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
            try
            {
                EamEquipment equipment = buildSnapshot(asset, category);
                // 设备编号独立于固定资产编号，只在建档时取号；取号与插入同事务，整批回滚则不占号
                equipment.setEquipCode(businessNumberService.generate(RULE_CODE_EQUIPMENT, Collections.emptyMap()));
                equipmentMapper.insert(equipment);
                success++;
            }
            catch (DuplicateKeyException e)
            {
                // 唯一键冲突降级为跳过，不拖垮整批（部分成功语义）：
                // 资产维度（uk_equipment_asset_active = active_asset_id）已存在多为并发重复引入；
                // 设备编号维度（uk_equipment_code_active）
                // 撞它只可能是编号重复（即取号出了问题）
                String msg = e.getMessage() == null ? "" : e.getMessage();
                String reason = msg.contains("uk_equipment_code_active") ? "设备编号在本公司内重复（取号异常，请排查编号规则）" : "已引入设备";
                log.warn("设备引入唯一键冲突降级跳过: assetId={}, assetCode={}, reason={}",
                        assetId, asset.getAssetCode(), reason, e);
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), reason));
            }
        }
        result.setSuccessCount(success);
        result.setSkipCount(skipped.size());
        result.setSkipped(skipped);
        return result;
    }

    @Override
    public EamEquipment buildSnapshot(AssetArchivePort.AssetSnapshot asset, AssetArchivePort.AssetCategoryRef category)
    {
        EamEquipment eq = new EamEquipment();
        // 旧设备扩展表已退役，工厂/工厂编码按默认值写入
        eq.setFactoryId(0L);
        eq.setPlantCode("");
        eq.setAssetId(asset.getId());
        eq.setAssetName(asset.getAssetName());
        // 设备类型与建档来源是 md_equipment 的 NOT NULL 列，建档必须显式给值（缺值在严格模式下 1048）
        eq.setEquipmentType(deriveEquipmentType(category.getCategoryCode()));
        eq.setManagementSource(SOURCE_ASSET_IMPORT);
        eq.setCategoryId(category.getId());
        eq.setCategoryCode(category.getCategoryCode());
        eq.setCategoryName(category.getCategoryName());
        eq.setAssetCode(asset.getAssetCode());
        eq.setModelSpec(asset.getSpecModel());
        eq.setManufacturer(asset.getBrand());
        eq.setSerialNo(asset.getSerialNo());
        eq.setUnit(asset.getUnit());
        eq.setEnableDate(asset.getEnableDate() != null ? asset.getEnableDate() : asset.getPurchaseDate());
        eq.setAssetValue(asset.getOriginalValue());
        eq.setResponsiblePerson(asset.getCustodianName());
        eq.setStatus(mapStatus(asset.getAssetStatus()));
        return eq;
    }

    /**
     * 资产分类编码前缀 → 设备大类，与 sql/equipment_v11/02_migrate_eam_equipment.sql 的 CASE
     * 逐档一致（改这里必须同时改那边，否则存量与新增两套分法）。
     * B010101(服务器) 必须排在 B01 之前；B03/B05 是 2026-12-09 按现网数据补的档。
     */
    private String deriveEquipmentType(String categoryCode)
    {
        if (categoryCode == null)
        {
            return TYPE_OTHER;
        }
        if (categoryCode.startsWith("B010101"))
        {
            return "SERVER";
        }
        if (categoryCode.startsWith("B01"))
        {
            return "COMPUTER";
        }
        if (categoryCode.startsWith("B02"))
        {
            return "OFFICE";
        }
        if (categoryCode.startsWith("B06"))
        {
            return "NETWORK";
        }
        if (categoryCode.startsWith("B07"))
        {
            return "SURVEILLANCE";
        }
        if (categoryCode.startsWith("B08") || categoryCode.startsWith("B09"))
        {
            return "INSPECTION";
        }
        if (categoryCode.startsWith("B03"))
        {
            return "TRANSPORT";
        }
        if (categoryCode.startsWith("B05"))
        {
            return "AUXILIARY";
        }
        if (categoryCode.startsWith("B04") || categoryCode.startsWith("B10") || categoryCode.startsWith("B11"))
        {
            return "PRODUCTION";
        }
        return TYPE_OTHER;
    }

    @Override
    public String mapStatus(String assetStatus)
    {
        // 词表 = 字典 erp_eam_equipment_status（RUNNING/STANDBY/REPAIRING/MAINTENANCE/SCRAPPED），
        // 落在 md_equipment.equipment_status。设计文档的 IDLE/REPAIR/STOPPED 口径未裁定，
        // 切换这批不改前端可见值（见 sql/equipment_v11/00_README.md 已知遗留 #13）。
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
        // 关键字转义通配符，避免 % _ 被当作模糊匹配符；条件用副本承载，不改入参
        EamEquipment cond = new EamEquipment();
        cond.setEquipCode(escapeLike(query.getEquipCode()));
        cond.setAssetName(escapeLike(query.getAssetName()));
        cond.setAssetCode(escapeLike(query.getAssetCode()));
        cond.setStatus(query.getStatus());
        cond.setWorkshop(query.getWorkshop());
        // 分类树筛选：由资产档案端口解析成资产ID范围，设备台账只查 md_equipment
        List<Long> assetScope = query.getCategoryId() == null ? null
                : assetArchivePort.findAssetIdsByCategoryTree(query.getCategoryId());
        IPage<EamEquipment> result = equipmentMapper.selectEquipmentLedgerPage(page, cond, assetScope);
        enrichDerivedFields(result == null ? null : result.getRecords());
        return result;
    }

    @Override
    public EamEquipmentDetailVO selectEamEquipmentDetail(Long id)
    {
        EamEquipment eq = equipmentMapper.selectEquipmentLedgerById(id);
        if (eq == null)
        {
            return null;
        }
        enrichDerivedFields(List.of(eq));
        EamEquipmentDetailVO vo = new EamEquipmentDetailVO();
        vo.setEquipment(eq);
        // 聚合块按子资源权限裁剪：仅有 eam:equipment:query 的账号不得顺带读到
        // 来源资产、维修、保养、校准；无权限时连子查询也不发起
        vo.setAsset(SecurityUtils.hasPermi("asset:info:query") && eq.getAssetId() != null
                ? assetArchivePort.findAssetById(eq.getAssetId()) : null);
        vo.setRecentRepairs(SecurityUtils.hasPermi("eam:repair:query")
                ? assetRepairRecordMapper.selectList(new LambdaQueryWrapper<AssetRepairRecord>()
                        .eq(AssetRepairRecord::getAssetId, eq.getAssetId())
                        .orderByDesc(AssetRepairRecord::getGmtCreate)
                        .last("LIMIT 5"))
                : Collections.emptyList());
        vo.setRecentMaintenances(SecurityUtils.hasPermi("eam:maintenance:query")
                ? maintenanceTaskMapper.selectList(new LambdaQueryWrapper<EamMaintTask>()
                        .eq(EamMaintTask::getEquipmentId, eq.getId())
                        .orderByDesc(EamMaintTask::getCreateTime)
                        .last("LIMIT 5"))
                : Collections.emptyList());
        vo.setRecentCalibrations(SecurityUtils.hasPermi("eam:calibration:query")
                ? calibrationRecordMapper.selectList(new LambdaQueryWrapper<EamCalibrationRecord>()
                        .eq(EamCalibrationRecord::getEquipId, eq.getId())
                        .orderByDesc(EamCalibrationRecord::getGmtCreate)
                        .last("LIMIT 5"))
                : Collections.emptyList());
        return vo;
    }

    @Override
    public EamEquipment selectEamEquipmentById(Long id)
    {
        return id == null ? null : equipmentMapper.selectById(id);
    }

    @Override
    public EamEquipment selectEamEquipmentByCode(String equipCode)
    {
        if (equipCode == null || equipCode.trim().isEmpty())
        {
            return null;
        }
        return equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getEquipCode, equipCode.trim())
                .last("limit 1"));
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
            AssetArchivePort.AssetSnapshot asset = assetArchivePort.findAssetById(existing.getAssetId());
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
        Long openTasks = maintenanceTaskMapper.selectCount(new LambdaQueryWrapper<EamMaintTask>()
                .in(EamMaintTask::getEquipmentId, equipIds)
                .notIn(EamMaintTask::getTaskStatus, "COMPLETED", "CANCELLED"));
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
        AssetArchivePort.AssetSnapshot asset = assetArchivePort.findAssetById(eq.getAssetId());
        if (asset == null)
        {
            throw new ServiceException("关联资产不存在");
        }
        AssetArchivePort.AssetCategoryRef category = asset.getCategoryId() == null ? null
                : assetArchivePort.findCategoryById(asset.getCategoryId());
        if (category == null)
        {
            throw new ServiceException("关联资产分类不存在");
        }
        EamEquipment snapshot = buildSnapshot(asset, category);
        // 只刷新资产来源字段，运营字段（设备编号/车间/产线/责任人/状态/备注）保留。
        // 分类名称、计量单位、资产原值、分类ID 不再回写：md_equipment 没有这些列，
        // 台账读取时现取 asset_info，所以资产侧改单位/改原值不需要"同步"就生效。
        eq.setAssetName(snapshot.getAssetName());
        eq.setCategoryCode(snapshot.getCategoryCode());
        eq.setEquipmentType(snapshot.getEquipmentType());
        eq.setAssetCode(snapshot.getAssetCode());
        eq.setModelSpec(snapshot.getModelSpec());
        eq.setManufacturer(snapshot.getManufacturer());
        eq.setSerialNo(snapshot.getSerialNo());
        eq.setEnableDate(snapshot.getEnableDate());
        equipmentMapper.updateById(eq);
        // 来源资产已报废：不自动置设备报废（需人工二次确认），返回提示由前端展示
        if (STATUS_SCRAPPED.equals(asset.getAssetStatus()))
        {
            return "来源资产已报废，请人工确认设备报废";
        }
        return null;
    }

    /** 台账派生列（分类/单位/原值）由资产档案端口按来源资产批量回填 */
    private void enrichDerivedFields(List<EamEquipment> records)
    {
        if (records == null || records.isEmpty())
        {
            return;
        }
        List<Long> assetIds = records.stream().map(EamEquipment::getAssetId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (assetIds.isEmpty())
        {
            return;
        }
        Map<Long, AssetArchivePort.AssetDerived> derivedById = assetArchivePort.findAssetDerivedByIds(assetIds);
        if (derivedById == null || derivedById.isEmpty())
        {
            return;
        }
        for (EamEquipment record : records)
        {
            if (record == null || record.getAssetId() == null)
            {
                continue;
            }
            AssetArchivePort.AssetDerived derived = derivedById.get(record.getAssetId());
            if (derived == null)
            {
                continue;
            }
            record.setCategoryId(derived.getCategoryId());
            record.setCategoryName(derived.getCategoryName());
            record.setUnit(derived.getUnit());
            record.setAssetValue(derived.getOriginalValue());
        }
    }

    /** 分类是否属于 B 设备门类（层级编码口径 category_code，而非国标码 national_code） */
    private boolean isEquipmentCategory(AssetArchivePort.AssetCategoryRef category)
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
