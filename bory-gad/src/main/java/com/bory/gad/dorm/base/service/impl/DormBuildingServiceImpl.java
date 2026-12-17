package com.bory.gad.dorm.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.dto.DormBuildingQuery;
import com.bory.gad.dorm.base.dto.DormBuildingStatusRequest;
import com.bory.gad.dorm.base.dto.DormBuildingUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.service.IDormBuildingService;
import com.bory.gad.dorm.base.vo.DormBuildingVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍楼栋档案编排：编码用户录入、公司内唯一且不可修改；楼栋状态 DRAFT/ACTIVE/SUSPENDED/CLOSED 按矩阵流转，
 * CLOSED 终态且禁止修改；新增/修改/状态变更均写档案变更历史。
 */
@Service
public class DormBuildingServiceImpl implements IDormBuildingService {

    private static final String BIZ = DormBaseConstants.BIZ_BUILDING;

    private final DormBuildingTxService txService;

    private final DormBuildingMapper buildingMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormBuildingServiceImpl(DormBuildingTxService txService, DormBuildingMapper buildingMapper,
                                   IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.buildingMapper = buildingMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormBuildingVO> page(DormBuildingQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormSupport.requireCompany(query.getCompanyId());
        long pageNum = DormSupport.pageNum(query.getPageNum());
        long pageSize = DormSupport.pageSize(query.getPageSize());
        Page<DormBuilding> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormBuilding>lambdaQuery()
                .eq(DormBuilding::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getBuildingType()), DormBuilding::getBuildingType,
                        DormSupport.normalizeOptionalOrNull(query.getBuildingType(),
                                DormBaseConstants.BUILDING_TYPES, "楼栋类型"))
                .eq(StringUtils.hasText(query.getStatus()), DormBuilding::getStatus,
                        DormSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormBaseConstants.BUILDING_STATUSES, "楼栋状态"))
                .eq(query.getLocationId() != null, DormBuilding::getLocationId, query.getLocationId())
                .orderByDesc(DormBuilding::getCreatedAt)
                .orderByDesc(DormBuilding::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormBuilding::getBuildingCode, keyword)
                    .or().like(DormBuilding::getBuildingName, keyword)
                    .or().like(DormBuilding::getAddressSnapshot, keyword));
        }
        IPage<DormBuilding> source = buildingMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormBuildingVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormBuilding> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormBuildingVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        Long buildingId = ValueFormats.requireId(id, "楼栋ID");
        return toVO(requireAccessible(resolvedCompanyId, buildingId));
    }

    @Override
    public String create(DormBuildingUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fields.buildingCode == null) {
            throw new ServiceException("楼栋编码不能为空");
        }
        String initialStatus = fields.status == null
                ? DormBaseConstants.BUILDING_STATUS_ACTIVE : fields.status;
        if (!DormBaseConstants.BUILDING_STATUS_DRAFT.equals(initialStatus)
                && !DormBaseConstants.BUILDING_STATUS_ACTIVE.equals(initialStatus)) {
            throw new ServiceException("新建楼栋状态仅支持 DRAFT 或 ACTIVE");
        }
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireUniqueCode(companyId, fields.buildingCode);
        DormBuilding building = new DormBuilding();
        building.setCompanyId(companyId);
        building.setBuildingCode(fields.buildingCode);
        applyFields(building, fields);
        building.setStatus(initialStatus);
        building.setCreatedBy(operator.getOperatorId());
        String afterJson = DormSupport.buildingSnapshot(building);
        return String.valueOf(txService.create(building, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(DormBuildingUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long buildingId = ValueFormats.requireId(request.getId(), "楼栋ID");
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_UPDATE, companyId, buildingId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBuilding current = requireAccessible(companyId, buildingId);
        if (DormBaseConstants.BUILDING_STATUS_CLOSED.equals(current.getStatus())) {
            throw new ServiceException("已关闭楼栋不允许修改");
        }
        if (fields.buildingCode != null && !fields.buildingCode.equals(current.getBuildingCode())) {
            throw new ServiceException("楼栋编码不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getStatus())) {
            throw new ServiceException("楼栋状态请通过状态变更接口维护");
        }
        String beforeJson = DormSupport.buildingSnapshot(current);
        DormBuilding after = DormSupport.copyBuilding(current);
        applyFields(after, fields);
        String afterJson = DormSupport.buildingSnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, DormBuildingStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long buildingId = ValueFormats.requireId(id, "楼栋ID");
        String targetStatus = DormSupport.normalizeRequired(
                DormSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                DormBaseConstants.BUILDING_STATUSES, "目标状态");
        String reason = DormSupport.reasonOrDefault(
                DormSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                DormBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormBaseConstants.ACTION_STATUS,
                DormSupport.str(resolvedCompanyId), DormSupport.str(buildingId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBuilding current = requireAccessible(resolvedCompanyId, buildingId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("楼栋状态不能从 " + current.getStatus() + " 变更为 " + targetStatus);
        }
        if (!DormBaseConstants.canTransitBuildingStatus(current.getStatus(), targetStatus)) {
            throw new ServiceException("楼栋状态不允许从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        String beforeJson = DormSupport.buildingSnapshot(current);
        DormBuilding after = DormSupport.copyBuilding(current);
        after.setStatus(targetStatus);
        String afterJson = DormSupport.buildingSnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormBuilding requireAccessible(Long companyId, Long buildingId) {
        DormBuilding building = buildingMapper.selectById(buildingId);
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
        return building;
    }

    private void requireUniqueCode(Long companyId, String buildingCode) {
        Long count = buildingMapper.selectCount(Wrappers.<DormBuilding>lambdaQuery()
                .eq(DormBuilding::getCompanyId, companyId)
                .eq(DormBuilding::getBuildingCode, buildingCode));
        if (count != null && count > 0L) {
            throw new ServiceException("楼栋编码已存在");
        }
    }

    private static Fields normalizeFields(DormBuildingUpsertRequest request) {
        Fields fields = new Fields();
        fields.buildingCode = ValueFormats.trimToNull(request.getBuildingCode(),
                DormBaseConstants.CODE_MAX_LEN, "楼栋编码");
        fields.buildingName = ValueFormats.requireText(request.getBuildingName(), "楼栋名称",
                DormBaseConstants.NAME_MAX_LEN);
        String buildingType = DormSupport.trimToNull(request.getBuildingType());
        fields.buildingType = buildingType == null ? DormBaseConstants.BUILDING_TYPE_EMPLOYEE
                : DormSupport.normalizeRequired(buildingType, DormBaseConstants.BUILDING_TYPES, "楼栋类型");
        fields.locationId = ValueFormats.requireId(request.getLocationId(), "位置ID");
        fields.addressSnapshot = ValueFormats.trimToNull(request.getAddressSnapshot(),
                DormBaseConstants.ADDRESS_MAX_LEN, "地址快照");
        if (request.getFloorCount() != null && request.getFloorCount() < 0) {
            throw new ServiceException("楼层数不能为负数");
        }
        fields.floorCount = request.getFloorCount();
        fields.roomCount = DormSupport.integerNotNegative(request.getRoomCount(), 0, "房间数");
        fields.bedCount = DormSupport.integerNotNegative(request.getBedCount(), 0, "床位数");
        fields.managerEmployeeId = request.getManagerEmployeeId();
        DormSupport.checkOptionalId(fields.managerEmployeeId, "楼栋管理员ID");
        fields.contactMobile = ValueFormats.trimToNull(request.getContactMobile(),
                DormBaseConstants.CONTACT_MAX_LEN, "联系电话");
        fields.openingDate = request.getOpeningDate();
        fields.closingDate = request.getClosingDate();
        if (fields.openingDate != null && fields.closingDate != null
                && fields.closingDate.isBefore(fields.openingDate)) {
            throw new ServiceException("停用日期不能早于启用日期");
        }
        fields.status = DormSupport.normalizeOptionalOrNull(request.getStatus(),
                DormBaseConstants.BUILDING_STATUSES, "楼栋状态");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                DormBaseConstants.BUILDING_REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(DormBuilding building, Fields fields) {
        building.setBuildingName(fields.buildingName);
        building.setBuildingType(fields.buildingType);
        building.setLocationId(fields.locationId);
        building.setAddressSnapshot(fields.addressSnapshot);
        building.setFloorCount(fields.floorCount);
        building.setRoomCount(fields.roomCount);
        building.setBedCount(fields.bedCount);
        building.setManagerEmployeeId(fields.managerEmployeeId);
        building.setContactMobile(fields.contactMobile);
        building.setOpeningDate(fields.openingDate);
        building.setClosingDate(fields.closingDate);
        building.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long buildingId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormSupport.str(companyId),
                DormSupport.str(buildingId), fields.buildingCode, fields.buildingName, fields.buildingType,
                DormSupport.str(fields.locationId), fields.addressSnapshot,
                DormSupport.str(fields.floorCount), DormSupport.str(fields.roomCount),
                DormSupport.str(fields.bedCount), DormSupport.str(fields.managerEmployeeId),
                fields.contactMobile, DormSupport.date(fields.openingDate),
                DormSupport.date(fields.closingDate), fields.status, fields.remark, reason));
    }

    private DormBuildingVO toVO(DormBuilding building) {
        DormBuildingVO vo = new DormBuildingVO();
        vo.setId(ValueFormats.id(building.getId()));
        vo.setCompanyId(ValueFormats.id(building.getCompanyId()));
        vo.setBuildingCode(building.getBuildingCode());
        vo.setBuildingName(building.getBuildingName());
        vo.setBuildingType(building.getBuildingType());
        vo.setLocationId(ValueFormats.id(building.getLocationId()));
        vo.setAddressSnapshot(building.getAddressSnapshot());
        vo.setFloorCount(building.getFloorCount());
        vo.setRoomCount(building.getRoomCount());
        vo.setBedCount(building.getBedCount());
        vo.setManagerEmployeeId(ValueFormats.id(building.getManagerEmployeeId()));
        vo.setContactMobile(building.getContactMobile());
        vo.setOpeningDate(DormSupport.date(building.getOpeningDate()));
        vo.setClosingDate(DormSupport.date(building.getClosingDate()));
        vo.setStatus(building.getStatus());
        vo.setRemark(building.getRemark());
        vo.setCreatedBy(ValueFormats.id(building.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(building.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(building.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String buildingCode;
        private String buildingName;
        private String buildingType;
        private Long locationId;
        private String addressSnapshot;
        private Integer floorCount;
        private Integer roomCount;
        private Integer bedCount;
        private Long managerEmployeeId;
        private String contactMobile;
        private LocalDate openingDate;
        private LocalDate closingDate;
        private String status;
        private String remark;
    }
}
