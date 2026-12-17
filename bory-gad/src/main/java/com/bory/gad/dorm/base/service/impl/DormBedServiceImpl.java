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
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.dto.DormBedQuery;
import com.bory.gad.dorm.base.dto.DormBedStatusRequest;
import com.bory.gad.dorm.base.dto.DormBedUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.service.IDormBedService;
import com.bory.gad.dorm.base.vo.DormBedVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍床位档案编排：床位编码公司内唯一、床位序号房间内唯一；所属楼栋/房间不可修改且须一致；
 * OCCUPIED/RESERVED 由入住业务维护不允许人工设置/流转；所有写操作落档案变更历史。
 */
@Service
public class DormBedServiceImpl implements IDormBedService {

    private static final String BIZ = DormBaseConstants.BIZ_BED;

    private final DormBedTxService txService;

    private final DormBedMapper bedMapper;

    private final DormRoomMapper roomMapper;

    private final DormBuildingMapper buildingMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormBedServiceImpl(DormBedTxService txService, DormBedMapper bedMapper,
                              DormRoomMapper roomMapper, DormBuildingMapper buildingMapper,
                              IdempotencyGuard idempotencyGuard,
                              CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.bedMapper = bedMapper;
        this.roomMapper = roomMapper;
        this.buildingMapper = buildingMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormBedVO> page(DormBedQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormSupport.requireCompany(query.getCompanyId());
        long pageNum = DormSupport.pageNum(query.getPageNum());
        long pageSize = DormSupport.pageSize(query.getPageSize());
        Page<DormBed> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormBed>lambdaQuery()
                .eq(DormBed::getCompanyId, companyId)
                .eq(query.getBuildingId() != null, DormBed::getBuildingId, query.getBuildingId())
                .eq(query.getRoomId() != null, DormBed::getRoomId, query.getRoomId())
                .eq(StringUtils.hasText(query.getStatus()), DormBed::getStatus,
                        DormSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormBaseConstants.BED_STATUSES, "床位状态"))
                .orderByDesc(DormBed::getCreatedAt)
                .orderByDesc(DormBed::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormBed::getBedCode, keyword)
                    .or().like(DormBed::getBedName, keyword));
        }
        IPage<DormBed> source = bedMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormBedVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormBed> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormBedVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        Long bedId = ValueFormats.requireId(id, "床位ID");
        return toVO(requireAccessible(resolvedCompanyId, bedId));
    }

    @Override
    public String create(DormBedUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long buildingId = ValueFormats.requireId(request.getBuildingId(), "楼栋ID");
        Long roomId = ValueFormats.requireId(request.getRoomId(), "房间ID");
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_CREATE, companyId, null, buildingId,
                roomId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormBuilding building = requireBuilding(companyId, buildingId);
        DormRoom room = requireRoom(companyId, roomId);
        if (!buildingId.equals(room.getBuildingId())) {
            throw new ServiceException("房间不属于所选楼栋");
        }
        if (DormBaseConstants.BUILDING_STATUS_CLOSED.equals(building.getStatus())) {
            throw new ServiceException("已关闭楼栋不允许新增床位");
        }
        if (DormBaseConstants.ROOM_STATUS_CLOSED.equals(room.getStatus())) {
            throw new ServiceException("已关闭房间不允许新增床位");
        }
        requireUnique(companyId, roomId, fields.bedCode, fields.bedSequence, null);
        DormBed bed = new DormBed();
        bed.setCompanyId(companyId);
        bed.setBuildingId(buildingId);
        bed.setRoomId(roomId);
        bed.setBedCode(fields.bedCode);
        bed.setBedName(fields.bedName);
        bed.setBedSequence(fields.bedSequence);
        bed.setMonthlyRent(fields.monthlyRent);
        bed.setMonthlyServiceFee(fields.monthlyServiceFee);
        bed.setRemark(fields.remark);
        bed.setStatus(DormBaseConstants.BED_STATUS_AVAILABLE);
        String afterJson = DormSupport.bedSnapshot(bed);
        return String.valueOf(txService.create(bed, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(DormBedUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long bedId = ValueFormats.requireId(request.getId(), "床位ID");
        DormSupport.checkOptionalId(request.getBuildingId(), "楼栋ID");
        DormSupport.checkOptionalId(request.getRoomId(), "房间ID");
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_UPDATE, companyId, bedId,
                request.getBuildingId(), request.getRoomId(), fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBed current = requireAccessible(companyId, bedId);
        if (request.getBuildingId() != null && !request.getBuildingId().equals(current.getBuildingId())) {
            throw new ServiceException("床位所属楼栋不允许修改");
        }
        if (request.getRoomId() != null && !request.getRoomId().equals(current.getRoomId())) {
            throw new ServiceException("床位所属房间不允许修改");
        }
        DormBuilding building = requireBuilding(companyId, current.getBuildingId());
        DormRoom room = requireRoom(companyId, current.getRoomId());
        if (!current.getBuildingId().equals(room.getBuildingId())) {
            throw new ServiceException("房间不属于所选楼栋");
        }
        if (DormBaseConstants.BUILDING_STATUS_CLOSED.equals(building.getStatus())) {
            throw new ServiceException("已关闭楼栋不允许修改床位");
        }
        if (DormBaseConstants.ROOM_STATUS_CLOSED.equals(room.getStatus())) {
            throw new ServiceException("已关闭房间不允许修改床位");
        }
        requireUnique(companyId, current.getRoomId(), fields.bedCode, fields.bedSequence, bedId);
        String beforeJson = DormSupport.bedSnapshot(current);
        DormBed after = DormSupport.copyBed(current);
        after.setBedCode(fields.bedCode);
        after.setBedName(fields.bedName);
        after.setBedSequence(fields.bedSequence);
        after.setMonthlyRent(fields.monthlyRent);
        after.setMonthlyServiceFee(fields.monthlyServiceFee);
        after.setRemark(fields.remark);
        String afterJson = DormSupport.bedSnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, DormBedStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bedId = ValueFormats.requireId(id, "床位ID");
        String targetStatus = DormSupport.normalizeRequired(
                DormSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                DormBaseConstants.BED_STATUSES, "目标状态");
        String reason = DormSupport.reasonOrDefault(
                DormSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                DormBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormBaseConstants.ACTION_STATUS,
                DormSupport.str(resolvedCompanyId), DormSupport.str(bedId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBed current = requireAccessible(resolvedCompanyId, bedId);
        DormBuilding building = requireBuilding(resolvedCompanyId, current.getBuildingId());
        DormRoom room = requireRoom(resolvedCompanyId, current.getRoomId());
        if (DormBaseConstants.BUILDING_STATUS_CLOSED.equals(building.getStatus())) {
            throw new ServiceException("已关闭楼栋不允许变更床位状态");
        }
        if (DormBaseConstants.ROOM_STATUS_CLOSED.equals(room.getStatus())) {
            throw new ServiceException("已关闭房间不允许变更床位状态");
        }
        String currentStatus = current.getStatus();
        if (targetStatus.equals(currentStatus)) {
            throw new ServiceException("床位状态不能从 " + currentStatus + " 变更为 " + targetStatus);
        }
        if (DormBaseConstants.BED_STATUS_OCCUPIED.equals(targetStatus)
                || DormBaseConstants.BED_STATUS_RESERVED.equals(targetStatus)) {
            throw new ServiceException("床位状态 " + targetStatus + " 由入住业务维护，不允许人工设置");
        }
        if (DormBaseConstants.BED_STATUS_OCCUPIED.equals(currentStatus)
                || DormBaseConstants.BED_STATUS_RESERVED.equals(currentStatus)) {
            throw new ServiceException("床位状态 " + currentStatus + " 由入住业务维护，不允许人工变更");
        }
        if (!DormBaseConstants.canTransitBedStatus(currentStatus, targetStatus)) {
            throw new ServiceException("床位状态不允许从 " + currentStatus + " 变更为 " + targetStatus);
        }
        String beforeJson = DormSupport.bedSnapshot(current);
        DormBed after = DormSupport.copyBed(current);
        after.setStatus(targetStatus);
        String afterJson = DormSupport.bedSnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormBed requireAccessible(Long companyId, Long bedId) {
        DormBed bed = bedMapper.selectById(bedId);
        if (bed == null || !companyId.equals(bed.getCompanyId())) {
            throw new ServiceException("床位不存在或无权访问");
        }
        return bed;
    }

    private DormBuilding requireBuilding(Long companyId, Long buildingId) {
        DormBuilding building = buildingMapper.selectById(buildingId);
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
        return building;
    }

    private DormRoom requireRoom(Long companyId, Long roomId) {
        DormRoom room = roomMapper.selectById(roomId);
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("房间不存在或无权访问");
        }
        return room;
    }

    private void requireUnique(Long companyId, Long roomId, String bedCode, Integer bedSequence,
                               Long excludeId) {
        Long codeCount = bedMapper.selectCount(Wrappers.<DormBed>lambdaQuery()
                .eq(DormBed::getCompanyId, companyId)
                .eq(DormBed::getBedCode, bedCode)
                .ne(excludeId != null, DormBed::getId, excludeId));
        if (codeCount != null && codeCount > 0L) {
            throw new ServiceException("床位编码已存在");
        }
        Long sequenceCount = bedMapper.selectCount(Wrappers.<DormBed>lambdaQuery()
                .eq(DormBed::getRoomId, roomId)
                .eq(DormBed::getBedSequence, bedSequence)
                .ne(excludeId != null, DormBed::getId, excludeId));
        if (sequenceCount != null && sequenceCount > 0L) {
            throw new ServiceException("床位序号已存在");
        }
    }

    private static Fields normalizeFields(DormBedUpsertRequest request) {
        Fields fields = new Fields();
        fields.bedCode = ValueFormats.requireText(request.getBedCode(), "床位编码",
                DormBaseConstants.CODE_MAX_LEN);
        fields.bedName = ValueFormats.trimToNull(request.getBedName(),
                DormBaseConstants.NAME_MAX_LEN, "床位名称");
        if (request.getBedSequence() == null) {
            throw new ServiceException("床位序号不能为空");
        }
        if (request.getBedSequence() <= 0) {
            throw new ServiceException("床位序号必须大于 0");
        }
        fields.bedSequence = request.getBedSequence();
        fields.monthlyRent = DormSupport.optionalNotNegative(request.getMonthlyRent(), "月租金");
        fields.monthlyServiceFee = DormSupport.optionalNotNegative(request.getMonthlyServiceFee(), "月服务费");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                DormBaseConstants.BED_REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static String fingerprint(String action, Long companyId, Long bedId, Long requestBuildingId,
                                      Long requestRoomId, Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormSupport.str(companyId),
                DormSupport.str(bedId), DormSupport.str(requestBuildingId), DormSupport.str(requestRoomId),
                fields.bedCode, fields.bedName, DormSupport.str(fields.bedSequence),
                DormSupport.decimal(fields.monthlyRent), DormSupport.decimal(fields.monthlyServiceFee),
                fields.remark, reason));
    }

    private DormBedVO toVO(DormBed bed) {
        DormBedVO vo = new DormBedVO();
        vo.setId(ValueFormats.id(bed.getId()));
        vo.setCompanyId(ValueFormats.id(bed.getCompanyId()));
        vo.setBuildingId(ValueFormats.id(bed.getBuildingId()));
        vo.setRoomId(ValueFormats.id(bed.getRoomId()));
        vo.setBedCode(bed.getBedCode());
        vo.setBedName(bed.getBedName());
        vo.setBedSequence(bed.getBedSequence());
        vo.setMonthlyRent(DormSupport.decimal(bed.getMonthlyRent()));
        vo.setMonthlyServiceFee(DormSupport.decimal(bed.getMonthlyServiceFee()));
        vo.setStatus(bed.getStatus());
        vo.setRemark(bed.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(bed.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(bed.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String bedCode;
        private String bedName;
        private Integer bedSequence;
        private BigDecimal monthlyRent;
        private BigDecimal monthlyServiceFee;
        private String remark;
    }
}
