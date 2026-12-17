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
import com.bory.gad.dorm.base.domain.DormFacility;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.dto.DormFacilityQuery;
import com.bory.gad.dorm.base.dto.DormFacilityStatusRequest;
import com.bory.gad.dorm.base.dto.DormFacilityUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormFacilityMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.service.IDormFacilityService;
import com.bory.gad.dorm.base.vo.DormFacilityVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍设施档案编排：编码用户录入、公司内唯一；楼栋/房间引用同公司且房间归属一致；
 * location/resource/asset 仅存引用 ID；NORMAL/FAULTY/MAINTENANCE 互转、三者可报废 RETIRED 终态；
 * 新增/修改/状态变更均落档案变更历史。
 */
@Service
public class DormFacilityServiceImpl implements IDormFacilityService {

    private static final String BIZ = DormBaseConstants.BIZ_FACILITY;

    private final DormFacilityTxService txService;

    private final DormFacilityMapper facilityMapper;

    private final DormBuildingMapper buildingMapper;

    private final DormRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormFacilityServiceImpl(DormFacilityTxService txService, DormFacilityMapper facilityMapper,
                                   DormBuildingMapper buildingMapper, DormRoomMapper roomMapper,
                                   IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.facilityMapper = facilityMapper;
        this.buildingMapper = buildingMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormFacilityVO> page(DormFacilityQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormSupport.requireCompany(query.getCompanyId());
        long pageNum = DormSupport.pageNum(query.getPageNum());
        long pageSize = DormSupport.pageSize(query.getPageSize());
        Page<DormFacility> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormFacility>lambdaQuery()
                .eq(DormFacility::getCompanyId, companyId)
                .eq(query.getBuildingId() != null, DormFacility::getBuildingId, query.getBuildingId())
                .eq(query.getRoomId() != null, DormFacility::getRoomId, query.getRoomId())
                .eq(StringUtils.hasText(query.getFacilityType()), DormFacility::getFacilityType,
                        DormSupport.normalizeOptionalOrNull(query.getFacilityType(),
                                DormBaseConstants.FACILITY_TYPES, "设施类型"))
                .eq(StringUtils.hasText(query.getFacilityStatus()), DormFacility::getFacilityStatus,
                        DormSupport.normalizeOptionalOrNull(query.getFacilityStatus(),
                                DormBaseConstants.FACILITY_STATUSES, "设施状态"))
                .orderByDesc(DormFacility::getCreatedAt)
                .orderByDesc(DormFacility::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormFacility::getFacilityCode, keyword)
                    .or().like(DormFacility::getFacilityName, keyword));
        }
        IPage<DormFacility> source = facilityMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormFacilityVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormFacility> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormFacilityVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        Long facilityId = ValueFormats.requireId(id, "设施ID");
        return toVO(requireAccessible(resolvedCompanyId, facilityId));
    }

    @Override
    public String create(DormFacilityUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateRefs(companyId, fields);
        requireUniqueCode(companyId, fields.facilityCode, null);
        DormFacility facility = new DormFacility();
        facility.setCompanyId(companyId);
        applyFields(facility, fields);
        facility.setFacilityStatus(DormBaseConstants.FACILITY_STATUS_NORMAL);
        String afterJson = DormSupport.facilitySnapshot(facility);
        return String.valueOf(txService.create(facility, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(DormFacilityUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long facilityId = ValueFormats.requireId(request.getId(), "设施ID");
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_UPDATE, companyId, facilityId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormFacility current = requireAccessible(companyId, facilityId);
        if (DormBaseConstants.FACILITY_STATUS_RETIRED.equals(current.getFacilityStatus())) {
            throw new ServiceException("已报废设施不允许修改");
        }
        validateRefs(companyId, fields);
        requireUniqueCode(companyId, fields.facilityCode, facilityId);
        String beforeJson = DormSupport.facilitySnapshot(current);
        DormFacility after = DormSupport.copyFacility(current);
        applyFields(after, fields);
        String afterJson = DormSupport.facilitySnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, DormFacilityStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long facilityId = ValueFormats.requireId(id, "设施ID");
        String targetStatus = DormSupport.normalizeRequired(
                DormSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                DormBaseConstants.FACILITY_STATUSES, "目标状态");
        String reason = DormSupport.reasonOrDefault(
                DormSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                DormBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormBaseConstants.ACTION_STATUS,
                DormSupport.str(resolvedCompanyId), DormSupport.str(facilityId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormFacility current = requireAccessible(resolvedCompanyId, facilityId);
        String currentStatus = current.getFacilityStatus();
        if (targetStatus.equals(currentStatus)) {
            throw new ServiceException("设施状态不能从 " + currentStatus + " 变更为 " + targetStatus);
        }
        if (!DormBaseConstants.canTransitFacilityStatus(currentStatus, targetStatus)) {
            throw new ServiceException("设施状态不允许从 " + currentStatus + " 变更为 " + targetStatus);
        }
        String beforeJson = DormSupport.facilitySnapshot(current);
        DormFacility after = DormSupport.copyFacility(current);
        after.setFacilityStatus(targetStatus);
        String afterJson = DormSupport.facilitySnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormFacility requireAccessible(Long companyId, Long facilityId) {
        DormFacility facility = facilityMapper.selectById(facilityId);
        if (facility == null || !companyId.equals(facility.getCompanyId())) {
            throw new ServiceException("设施档案不存在或无权访问");
        }
        return facility;
    }

    private void validateRefs(Long companyId, Fields fields) {
        if (fields.buildingId != null) {
            DormBuilding building = buildingMapper.selectById(fields.buildingId);
            if (building == null || !companyId.equals(building.getCompanyId())) {
                throw new ServiceException("楼栋不存在或无权访问");
            }
        }
        if (fields.roomId != null) {
            DormRoom room = roomMapper.selectById(fields.roomId);
            if (room == null || !companyId.equals(room.getCompanyId())) {
                throw new ServiceException("房间不存在或无权访问");
            }
            if (fields.buildingId != null && !fields.buildingId.equals(room.getBuildingId())) {
                throw new ServiceException("房间不属于所选楼栋");
            }
        }
    }

    private void requireUniqueCode(Long companyId, String facilityCode, Long excludeId) {
        Long count = facilityMapper.selectCount(Wrappers.<DormFacility>lambdaQuery()
                .eq(DormFacility::getCompanyId, companyId)
                .eq(DormFacility::getFacilityCode, facilityCode)
                .ne(excludeId != null, DormFacility::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("设施编码已存在");
        }
    }

    private static Fields normalizeFields(DormFacilityUpsertRequest request) {
        Fields fields = new Fields();
        fields.facilityCode = ValueFormats.requireText(request.getFacilityCode(), "设施编码",
                DormBaseConstants.CODE_MAX_LEN);
        fields.facilityName = ValueFormats.requireText(request.getFacilityName(), "设施名称",
                DormBaseConstants.NAME_MAX_LEN);
        fields.facilityType = DormSupport.normalizeRequired(request.getFacilityType(),
                DormBaseConstants.FACILITY_TYPES, "设施类型");
        DormSupport.checkOptionalId(request.getBuildingId(), "楼栋ID");
        fields.buildingId = request.getBuildingId();
        DormSupport.checkOptionalId(request.getRoomId(), "房间ID");
        fields.roomId = request.getRoomId();
        DormSupport.checkOptionalId(request.getLocationId(), "位置ID");
        fields.locationId = request.getLocationId();
        DormSupport.checkOptionalId(request.getResourceId(), "资源ID");
        fields.resourceId = request.getResourceId();
        DormSupport.checkOptionalId(request.getAssetId(), "资产ID");
        fields.assetId = request.getAssetId();
        fields.quantity = request.getQuantity() == null
                ? BigDecimal.ONE : ValueFormats.requirePositive(request.getQuantity(), "设施数量");
        fields.purchaseDate = request.getPurchaseDate();
        fields.warrantyExpiry = request.getWarrantyExpiry();
        if (fields.purchaseDate != null && fields.warrantyExpiry != null
                && fields.warrantyExpiry.isBefore(fields.purchaseDate)) {
            throw new ServiceException("保修到期日不能早于采购日期");
        }
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                DormBaseConstants.FACILITY_REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(DormFacility facility, Fields fields) {
        facility.setFacilityCode(fields.facilityCode);
        facility.setFacilityName(fields.facilityName);
        facility.setFacilityType(fields.facilityType);
        facility.setBuildingId(fields.buildingId);
        facility.setRoomId(fields.roomId);
        facility.setLocationId(fields.locationId);
        facility.setResourceId(fields.resourceId);
        facility.setAssetId(fields.assetId);
        facility.setQuantity(fields.quantity);
        facility.setPurchaseDate(fields.purchaseDate);
        facility.setWarrantyExpiry(fields.warrantyExpiry);
        facility.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long facilityId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormSupport.str(companyId),
                DormSupport.str(facilityId), fields.facilityCode, fields.facilityName, fields.facilityType,
                DormSupport.str(fields.buildingId), DormSupport.str(fields.roomId),
                DormSupport.str(fields.locationId), DormSupport.str(fields.resourceId),
                DormSupport.str(fields.assetId), DormSupport.decimal(fields.quantity),
                DormSupport.date(fields.purchaseDate), DormSupport.date(fields.warrantyExpiry),
                fields.remark, reason));
    }

    private DormFacilityVO toVO(DormFacility facility) {
        DormFacilityVO vo = new DormFacilityVO();
        vo.setId(ValueFormats.id(facility.getId()));
        vo.setCompanyId(ValueFormats.id(facility.getCompanyId()));
        vo.setFacilityCode(facility.getFacilityCode());
        vo.setFacilityName(facility.getFacilityName());
        vo.setFacilityType(facility.getFacilityType());
        vo.setBuildingId(ValueFormats.id(facility.getBuildingId()));
        vo.setRoomId(ValueFormats.id(facility.getRoomId()));
        vo.setLocationId(ValueFormats.id(facility.getLocationId()));
        vo.setResourceId(ValueFormats.id(facility.getResourceId()));
        vo.setAssetId(ValueFormats.id(facility.getAssetId()));
        vo.setQuantity(DormSupport.decimal(facility.getQuantity()));
        vo.setPurchaseDate(DormSupport.date(facility.getPurchaseDate()));
        vo.setWarrantyExpiry(DormSupport.date(facility.getWarrantyExpiry()));
        vo.setFacilityStatus(facility.getFacilityStatus());
        vo.setRemark(facility.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(facility.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(facility.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String facilityCode;
        private String facilityName;
        private String facilityType;
        private Long buildingId;
        private Long roomId;
        private Long locationId;
        private Long resourceId;
        private Long assetId;
        private BigDecimal quantity;
        private LocalDate purchaseDate;
        private LocalDate warrantyExpiry;
        private String remark;
    }
}
