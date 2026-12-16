package com.bory.gad.eam.service.impl;

import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.eam.domain.AssetRepairRecord;
import com.bory.gad.eam.domain.EamEquipment;
import com.bory.gad.eam.domain.dto.AssetInspectionRecordBundleDTO;
import com.bory.gad.eam.domain.AssetInspectionRecord;
import com.bory.gad.eam.domain.AssetInspectionRecordDetail;
import com.bory.gad.eam.mapper.AssetInspectionRecordDetailMapper;
import com.bory.gad.eam.mapper.AssetInspectionRecordMapper;
import com.bory.gad.eam.mapper.AssetRepairRecordMapper;
import com.bory.gad.eam.mapper.EamEquipmentMapper;
import com.bory.gad.eam.service.IAssetInspectionRecordService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class AssetInspectionRecordServiceImpl implements IAssetInspectionRecordService {

    /** 点检单号编码规则（统一编码引擎，INSP+yyyyMM+5位） */
    private static final String RULE_CODE_INSPECTION = "EAM_INSPECTION";
    /** 维修单号编码规则（与手工报修同口径） */
    private static final String RULE_CODE_REPAIR = "ASSET_REPAIR";
    private static final String REPAIR_PENDING = "PENDING";
    /** md_equipment_repair.fault_desc 列宽 */
    private static final int MAX_FAULT_DESC_LENGTH = 500;
    private static final String REPAIR_IN_PROGRESS = "REPAIRING";
    private static final String SOURCE_INSPECTION = "INSPECTION";
    private static final String EQUIPMENT_SCRAPPED = "SCRAPPED";
    private static final String ASSET_SCRAPPED = "SCRAPPED";
    private static final String INSPECTION_SUBMITTED = "SUBMITTED";
    private static final String RESULT_ABNORMAL = "ABNORMAL";

    private final AssetInspectionRecordMapper recordMapper;
    private final AssetInspectionRecordDetailMapper detailMapper;
    private final EamEquipmentMapper equipmentMapper;
    private final AssetInfoMapper assetInfoMapper;
    private final AssetRepairRecordMapper repairRecordMapper;
    private final BusinessNumberService businessNumberService;
    private final IBusinessCodeService businessCodeService;

    public AssetInspectionRecordServiceImpl(AssetInspectionRecordMapper recordMapper,
                                            AssetInspectionRecordDetailMapper detailMapper,
                                            EamEquipmentMapper equipmentMapper,
                                            AssetInfoMapper assetInfoMapper,
                                            AssetRepairRecordMapper repairRecordMapper,
                                            BusinessNumberService businessNumberService,
                                            IBusinessCodeService businessCodeService) {
        this.recordMapper = recordMapper;
        this.detailMapper = detailMapper;
        this.equipmentMapper = equipmentMapper;
        this.assetInfoMapper = assetInfoMapper;
        this.repairRecordMapper = repairRecordMapper;
        this.businessNumberService = businessNumberService;
        this.businessCodeService = businessCodeService;
    }

    @Override
    public List<AssetInspectionRecord> listRecords(AssetInspectionRecord query) {
        List<AssetInspectionRecord> rows = recordMapper.selectList(buildQueryWrapper(query));
        fillEquipmentDisplay(rows);
        return rows;
    }

    @Override
    public IPage<AssetInspectionRecord> pageRecords(Page<AssetInspectionRecord> page, AssetInspectionRecord query) {
        IPage<AssetInspectionRecord> result = recordMapper.selectPage(page, buildQueryWrapper(query));
        fillEquipmentDisplay(result.getRecords());
        return result;
    }

    /** 列表行回填设备编码/名称展示值（entity 中为不落库字段，按 assetId 批量反查；设备缺失时以资产快照兜底） */
    private void fillEquipmentDisplay(List<AssetInspectionRecord> rows) {
        if (rows == null || rows.isEmpty()) return;
        List<Long> assetIds = rows.stream().map(AssetInspectionRecord::getAssetId)
                .filter(Objects::nonNull).distinct().toList();
        if (assetIds.isEmpty()) return;
        Map<Long, EamEquipment> byAssetId = equipmentMapper.selectList(new LambdaQueryWrapper<EamEquipment>()
                        .in(EamEquipment::getAssetId, assetIds))
                .stream().collect(Collectors.toMap(EamEquipment::getAssetId, e -> e, (a, b) -> a));
        // 设备逻辑删除/未建档时批量补查资产快照，避免历史记录丢失设备编码/名称
        List<Long> missingIds = assetIds.stream().filter(id -> !byAssetId.containsKey(id)).toList();
        Map<Long, AssetInfo> fallback = missingIds.isEmpty() ? Collections.emptyMap()
                : assetInfoMapper.selectBatchIds(missingIds).stream()
                        .collect(Collectors.toMap(AssetInfo::getId, a -> a, (a, b) -> a));
        for (AssetInspectionRecord row : rows) {
            EamEquipment equipment = byAssetId.get(row.getAssetId());
            if (equipment != null) {
                row.setEquipCode(equipment.getEquipCode());
                row.setEquipName(equipment.getAssetName());
                continue;
            }
            AssetInfo asset = row.getAssetId() == null ? null : fallback.get(row.getAssetId());
            if (asset != null) {
                row.setEquipCode(asset.getAssetCode());
                row.setEquipName(asset.getAssetName());
            }
        }
    }

    private LambdaQueryWrapper<AssetInspectionRecord> buildQueryWrapper(AssetInspectionRecord query) {
        LambdaQueryWrapper<AssetInspectionRecord> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetInspectionRecord::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetInspectionRecord::getFactoryId, query.getFactoryId());
            if (StringUtils.hasText(query.getInspectionNo())) wrapper.like(AssetInspectionRecord::getInspectionNo, query.getInspectionNo().trim());
            if (StringUtils.hasText(query.getBusinessType())) wrapper.eq(AssetInspectionRecord::getBusinessType, query.getBusinessType().trim());
            if (query.getBusinessId() != null) wrapper.eq(AssetInspectionRecord::getBusinessId, query.getBusinessId());
            if (query.getAssetId() != null) wrapper.eq(AssetInspectionRecord::getAssetId, query.getAssetId());
            if (query.getTemplateId() != null) wrapper.eq(AssetInspectionRecord::getTemplateId, query.getTemplateId());
            if (query.getInspectorId() != null) wrapper.eq(AssetInspectionRecord::getInspectorId, query.getInspectorId());
            if (StringUtils.hasText(query.getInspectionStatus())) wrapper.eq(AssetInspectionRecord::getInspectionStatus, query.getInspectionStatus().trim());
            if (StringUtils.hasText(query.getInspectionResult())) wrapper.eq(AssetInspectionRecord::getInspectionResult, query.getInspectionResult().trim());
            // 日期范围沿用 beginTime/endTime 键名，按点检日期过滤；结束日按次日零点开区间
            Map<String, Object> params = query.getParams();
            LocalDateTime begin = toLocalDateTime(toDateSafely(params.get("beginTime")));
            LocalDateTime end = toLocalDateTime(toDateSafely(params.get("endTime")));
            if (begin != null) wrapper.ge(AssetInspectionRecord::getInspectionDate, begin);
            if (end != null) wrapper.lt(AssetInspectionRecord::getInspectionDate, end.toLocalDate().plusDays(1).atStartOfDay());
            applyEquipmentFilter(wrapper, query);
        }
        wrapper.orderByDesc(AssetInspectionRecord::getInspectionDate).orderByDesc(AssetInspectionRecord::getId);
        return wrapper;
    }

    @Override
    public AssetInspectionRecordBundleDTO getRecordBundle(Long recordId) {
        if (recordId == null) throw new ServiceException("点检记录ID不能为空");
        AssetInspectionRecord record = recordMapper.selectById(recordId);
        if (record == null) throw new ServiceException("点检记录不存在: " + recordId);
        AssetInspectionRecordBundleDTO bundle = new AssetInspectionRecordBundleDTO();
        bundle.setRecord(record);
        fillEquipmentDisplay(List.of(record));
        bundle.setDetails(listRecordDetails(recordId));
        return bundle;
    }

    @Override
    public List<AssetInspectionRecordDetail> listRecordDetails(Long recordId) {
        if (recordId == null) throw new ServiceException("点检记录ID不能为空");
        LambdaQueryWrapper<AssetInspectionRecordDetail> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssetInspectionRecordDetail::getRecordId, recordId).orderByAsc(AssetInspectionRecordDetail::getId);
        return detailMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRecord(AssetInspectionRecordBundleDTO dto) {
        if (dto == null || dto.getRecord() == null) throw new ServiceException("点检记录参数不能为空");
        AssetInspectionRecord record = dto.getRecord();
        resolveEquipment(dto);
        // BORY-12-0349：不传 equipId 时 assetId 是纯客户端值，指向的资产必须存在且未软删
        requireActiveAsset(record.getAssetId());
        // 业务类型由资产大类服务端推导，不接受客户端自报
        record.setBusinessType(mapBusinessType(record.getAssetId()));
        record.setInspectionNo(businessNumberService.generate(RULE_CODE_INSPECTION, Collections.emptyMap()));
        validateRecordCreate(record);
        checkInspectionNoUnique(record.getInspectionNo().trim(), null);

        if (record.getCompanyId() == null) record.setCompanyId(0L);
        if (record.getFactoryId() == null) record.setFactoryId(0L);
        if (!StringUtils.hasText(record.getPlantCode())) record.setPlantCode("");
        record.setInspectionNo(record.getInspectionNo().trim());
        record.setBusinessType(record.getBusinessType().trim());
        record.setInspectionStatus(record.getInspectionStatus().trim());
        record.setInspectionResult(record.getInspectionResult().trim());
        if (record.getInspectionDate() == null) record.setInspectionDate(LocalDateTime.now());
        if (record.getAbnormalCount() == null) record.setAbnormalCount(0);
        if ("SUBMITTED".equals(record.getInspectionStatus()) && record.getSubmittedAt() == null) {
            record.setSubmittedAt(LocalDateTime.now());
        }
        if (record.getVersion() == null) record.setVersion(0);

        recordMapper.insert(record);
        saveRecordDetails(record, dto.getDetails());
        ensureInspectionRepair(record);
        return record.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateRecord(AssetInspectionRecordBundleDTO dto) {
        if (dto == null || dto.getRecord() == null || dto.getRecord().getId() == null) {
            throw new ServiceException("更新时点检记录ID不能为空");
        }
        AssetInspectionRecord incoming = dto.getRecord();
        AssetInspectionRecord existing = recordMapper.selectById(incoming.getId());
        if (existing == null) throw new ServiceException("点检记录不存在: " + incoming.getId());

        OptimisticLockUtils.requireVersion(incoming.getVersion(), "点检记录");

        if (StringUtils.hasText(incoming.getInspectionNo())) {
            String no = incoming.getInspectionNo().trim();
            checkInspectionNoUnique(no, existing.getId());
            existing.setInspectionNo(no);
        }
        // 点检记录是设备历史证据：资产/关联设备不允许经编辑更换（与创建时的设备解析不变量对齐）
        if ((incoming.getAssetId() != null && !Objects.equals(incoming.getAssetId(), existing.getAssetId()))
                || (incoming.getBusinessId() != null
                        && !Objects.equals(incoming.getBusinessId(), existing.getBusinessId())))
        {
            throw new ServiceException("点检记录不允许更换资产或关联设备，请重新创建点检单");
        }
        // business_type 与创建同口径由资产大类服务端推导，不接受客户端自报；
        // 客户端回传 assetId 即声明资产引用，资产必须存在且未软删，禁止按兜底默认值改写历史证据
        if (incoming.getAssetId() != null) requireActiveAsset(existing.getAssetId());
        existing.setBusinessType(mapBusinessType(existing.getAssetId()));
        if (incoming.getTemplateId() != null) existing.setTemplateId(incoming.getTemplateId());
        if (incoming.getTemplateVersion() != null) existing.setTemplateVersion(incoming.getTemplateVersion());
        if (incoming.getInspectionDate() != null) existing.setInspectionDate(incoming.getInspectionDate());
        if (incoming.getInspectorId() != null) existing.setInspectorId(incoming.getInspectorId());
        if (StringUtils.hasText(incoming.getInspectionStatus())) {
            String status = incoming.getInspectionStatus().trim();
            existing.setInspectionStatus(status);
            if ("SUBMITTED".equals(status) && existing.getSubmittedAt() == null) {
                existing.setSubmittedAt(incoming.getSubmittedAt() != null ? incoming.getSubmittedAt() : LocalDateTime.now());
            }
        }
        if (incoming.getAbnormalCount() != null) existing.setAbnormalCount(incoming.getAbnormalCount());
        if (StringUtils.hasText(incoming.getInspectionResult())) existing.setInspectionResult(incoming.getInspectionResult().trim());
        if (incoming.getCompanyId() != null) existing.setCompanyId(incoming.getCompanyId());
        if (incoming.getFactoryId() != null) existing.setFactoryId(incoming.getFactoryId());
        if (incoming.getPlantCode() != null) existing.setPlantCode(incoming.getPlantCode());
        existing.setRemark(incoming.getRemark());
        if (incoming.getUpdateBy() != null) existing.setUpdateBy(incoming.getUpdateBy());

        OptimisticLockUtils.checkUpdated(recordMapper.updateById(existing), "点检记录");

        if (dto.getDetails() != null) {
            LambdaQueryWrapper<AssetInspectionRecordDetail> delWrapper = new LambdaQueryWrapper<>();
            delWrapper.eq(AssetInspectionRecordDetail::getRecordId, existing.getId());
            detailMapper.delete(delWrapper);
            saveRecordDetails(existing, dto.getDetails());
        }
        ensureInspectionRepair(existing);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRecords(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除点检记录ID列表不能为空");
        for (Long recordId : ids) {
            LambdaQueryWrapper<AssetInspectionRecordDetail> detailWrapper = new LambdaQueryWrapper<>();
            detailWrapper.eq(AssetInspectionRecordDetail::getRecordId, recordId);
            detailMapper.delete(detailWrapper);
        }
        return recordMapper.deleteBatchIds(ids) > 0;
    }

    private void saveRecordDetails(AssetInspectionRecord record, List<AssetInspectionRecordDetail> details) {
        if (details == null || details.isEmpty()) return;
        for (AssetInspectionRecordDetail detail : details) {
            if (detail == null || !StringUtils.hasText(detail.getItemName()) || !StringUtils.hasText(detail.getCheckMethod())
                    || !StringUtils.hasText(detail.getResult())) {
                throw new ServiceException("点检明细的项目名称、检查方式、单项结论不能为空");
            }
            detail.setId(null);
            detail.setCompanyId(record.getCompanyId());
            detail.setFactoryId(record.getFactoryId());
            detail.setPlantCode(record.getPlantCode());
            detail.setRecordId(record.getId());
            detail.setItemName(detail.getItemName().trim());
            detail.setCheckMethod(detail.getCheckMethod().trim());
            detail.setResult(detail.getResult().trim());
            if (detail.getVersion() == null) detail.setVersion(0);
            detailMapper.insert(detail);
        }
    }

    private void validateRecordCreate(AssetInspectionRecord record) {
        // inspectionNo/businessType 由服务端生成或推导，不再要求客户端必传
        if (record.getBusinessId() == null) throw new ServiceException("业务扩展表ID不能为空");
        if (record.getTemplateId() == null) throw new ServiceException("模板ID不能为空");
        if (record.getTemplateVersion() == null) throw new ServiceException("模板版本快照不能为空");
        if (record.getInspectorId() == null) throw new ServiceException("点检人ID不能为空");
        if (!StringUtils.hasText(record.getInspectionStatus())) throw new ServiceException("点检单状态不能为空");
        if (!StringUtils.hasText(record.getInspectionResult())) throw new ServiceException("点检结论不能为空");
    }

    private void checkInspectionNoUnique(String inspectionNo, Long excludeId) {
        LambdaQueryWrapper<AssetInspectionRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssetInspectionRecord::getInspectionNo, inspectionNo);
        if (excludeId != null) wrapper.ne(AssetInspectionRecord::getId, excludeId);
        if (recordMapper.selectCount(wrapper) > 0) {
            throw new ServiceException("点检单号已存在: " + inspectionNo);
        }
    }

    /** 安全地把 params 中的日期值（字符串或 Date）解析为 Date，解析失败返回 null */
    private static Date toDateSafely(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Date) {
            return (Date) value;
        }
        return DateUtils.parseDate(value);
    }

    /** Date 按系统时区转为 LocalDateTime，供 inspection_date（DATETIME）比较 */
    private static LocalDateTime toLocalDateTime(Date value) {
        return value == null ? null : value.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    /** EAM 设备列表页查询：按设备编码/名称过滤时先查设备换得资产ID集合，空集合则返回空结果 */
    private void applyEquipmentFilter(LambdaQueryWrapper<AssetInspectionRecord> wrapper, AssetInspectionRecord query) {
        if (!StringUtils.hasText(query.getEquipCode()) && !StringUtils.hasText(query.getEquipName())) return;
        LambdaQueryWrapper<EamEquipment> eqWrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getEquipCode())) {
            eqWrapper.like(EamEquipment::getEquipCode, query.getEquipCode().trim());
        }
        if (StringUtils.hasText(query.getEquipName())) {
            eqWrapper.like(EamEquipment::getAssetName, query.getEquipName().trim());
        }
        List<Long> assetIds = equipmentMapper.selectList(eqWrapper).stream()
                .map(EamEquipment::getAssetId).filter(Objects::nonNull).distinct().toList();
        if (assetIds.isEmpty()) {
            // 无匹配设备时用永假条件保证空页，避免退化为全量查询
            wrapper.eq(AssetInspectionRecord::getAssetId, -1L);
        } else {
            wrapper.in(AssetInspectionRecord::getAssetId, assetIds);
        }
    }

    /** 传 equipId 时服务端回填 businessId/assetId，并拦截报废设备 */
    private void resolveEquipment(AssetInspectionRecordBundleDTO bundle) {
        if (bundle.getEquipId() == null) return;
        EamEquipment equipment = equipmentMapper.selectById(bundle.getEquipId());
        if (equipment == null) throw new ServiceException("设备不存在: " + bundle.getEquipId());
        if (EQUIPMENT_SCRAPPED.equals(equipment.getStatus())) {
            throw new ServiceException("设备已报废，不能点检");
        }
        bundle.getRecord().setBusinessId(equipment.getId());
        bundle.getRecord().setAssetId(equipment.getAssetId());
    }

    /** 资产大类 → 点检业务类型（点检记录 business_type 自定义扩展口径） */
    private String mapBusinessType(Long assetId) {
        AssetInfo asset = assetId == null ? null : assetInfoMapper.selectById(assetId);
        String type = asset == null ? null : asset.getAssetCategory();
        if ("COMPUTER".equals(type)) return "COMPUTER";
        if ("SERVER".equals(type)) return "SERVER";
        if ("CAMERA".equals(type)) return "SURVEILLANCE";
        return "EQUIPMENT";
    }

    /** 资产引用可信性校验：assetId 非空时必须命中未逻辑删除资产（AssetInfo.delFlag 带 @TableLogic，selectById 已过滤删除行） */
    private void requireActiveAsset(Long assetId) {
        if (assetId == null) return;
        if (assetInfoMapper.selectById(assetId) == null) {
            throw new ServiceException("点检关联资产不存在或已删除: " + assetId);
        }
    }

    /** 点检异常自动报修：仅对已提交的异常点检单，且同一记录/同一资产只保留一张未完结维修单 */
    private void ensureInspectionRepair(AssetInspectionRecord record) {
        if (!RESULT_ABNORMAL.equals(record.getInspectionResult())
                || !INSPECTION_SUBMITTED.equals(record.getInspectionStatus())
                || record.getAssetId() == null) return;
        Long exists = repairRecordMapper.selectCount(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getSourceType, SOURCE_INSPECTION)
                .eq(AssetRepairRecord::getSourceId, record.getId()));
        if (exists != null && exists > 0) return;
        AssetInfo asset = assetInfoMapper.selectById(record.getAssetId());
        if (asset == null) throw new ServiceException("点检关联资产不存在，无法自动报修: " + record.getAssetId());
        // 已报废资产维修域本就拒绝报修：不生成自动单，也不阻断点检本身
        if (ASSET_SCRAPPED.equals(asset.getAssetStatus())) return;
        // 维修域不变量：同一资产至多一张未完结工单（否则完结一张就回置资产状态会误伤其他工单）
        Long openRepairs = repairRecordMapper.selectCount(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                .eq(AssetRepairRecord::getAssetId, record.getAssetId())
                .in(AssetRepairRecord::getRepairStatus, REPAIR_PENDING, REPAIR_IN_PROGRESS));
        if (openRepairs != null && openRepairs > 0) return;
        AssetRepairRecord repair = new AssetRepairRecord();
        // 维修全域按默认公司硬过滤，自动单必须同口径否则列表/详情不可见
        repair.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        repair.setRepairNo(businessCodeService.generate(RULE_CODE_REPAIR));
        repair.setAssetId(asset.getId());
        repair.setAssetCode(asset.getAssetCode());
        repair.setAssetName(asset.getAssetName());
        repair.setSourceType(SOURCE_INSPECTION);
        repair.setSourceId(record.getId());
        repair.setFaultDesc(buildAbnormalFaultDesc(record));
        repair.setRepairStatus(REPAIR_PENDING);
        repair.setRepairCost(BigDecimal.ZERO);
        repairRecordMapper.insert(repair);
    }

    /** 自动报修故障描述：异常项汇总（design §5.2），无异常明细时回退单号提示，超列宽截断 */
    private String buildAbnormalFaultDesc(AssetInspectionRecord record) {
        List<AssetInspectionRecordDetail> abnormalDetails = detailMapper.selectList(
                new LambdaQueryWrapper<AssetInspectionRecordDetail>()
                        .eq(AssetInspectionRecordDetail::getRecordId, record.getId())
                        .eq(AssetInspectionRecordDetail::getResult, RESULT_ABNORMAL)
                        .orderByAsc(AssetInspectionRecordDetail::getId));
        if (abnormalDetails == null || abnormalDetails.isEmpty()) {
            return "点检异常自动报修：" + record.getInspectionNo();
        }
        String summary = abnormalDetails.stream()
                .map(d -> StringUtils.hasText(d.getAbnormalDescription())
                        ? d.getItemName() + "（" + d.getAbnormalDescription().trim() + "）"
                        : d.getItemName())
                .collect(Collectors.joining("；"));
        // 单号前置：截断时优先丢弃尾部异常项描述，保证单号始终可追溯
        String head = "点检异常自动报修：" + record.getInspectionNo() + "；";
        int remain = MAX_FAULT_DESC_LENGTH - head.length() - 1;
        return head + (summary.length() > remain ? summary.substring(0, Math.max(0, remain)) + "…" : summary);
    }
}
