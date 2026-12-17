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
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.domain.DormType;
import com.bory.gad.dorm.base.dto.DormRoomQuery;
import com.bory.gad.dorm.base.dto.DormRoomStatusRequest;
import com.bory.gad.dorm.base.dto.DormRoomUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormFloorMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.mapper.DormTypeMapper;
import com.bory.gad.dorm.base.service.IDormRoomService;
import com.bory.gad.dorm.base.vo.DormRoomVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍房间档案编排：楼栋/楼层/类型引用一致性与公司隔离；current_occupancy 固定由系统维护（新增 0、修改不接收），
 * FULL 由入住业务自动维护不允许人工流转；关闭/维修前校验在住人数，所有写操作落档案变更历史。
 */
@Service
public class DormRoomServiceImpl implements IDormRoomService {

    private static final String BIZ = DormBaseConstants.BIZ_ROOM;

    private final DormRoomTxService txService;

    private final DormRoomMapper roomMapper;

    private final DormBuildingMapper buildingMapper;

    private final DormFloorMapper floorMapper;

    private final DormTypeMapper typeMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormRoomServiceImpl(DormRoomTxService txService, DormRoomMapper roomMapper,
                               DormBuildingMapper buildingMapper, DormFloorMapper floorMapper,
                               DormTypeMapper typeMapper, IdempotencyGuard idempotencyGuard,
                               CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.roomMapper = roomMapper;
        this.buildingMapper = buildingMapper;
        this.floorMapper = floorMapper;
        this.typeMapper = typeMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormRoomVO> page(DormRoomQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormSupport.requireCompany(query.getCompanyId());
        long pageNum = DormSupport.pageNum(query.getPageNum());
        long pageSize = DormSupport.pageSize(query.getPageSize());
        Page<DormRoom> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormRoom>lambdaQuery()
                .eq(DormRoom::getCompanyId, companyId)
                .eq(query.getBuildingId() != null, DormRoom::getBuildingId, query.getBuildingId())
                .eq(query.getFloorId() != null, DormRoom::getFloorId, query.getFloorId())
                .eq(query.getRoomTypeId() != null, DormRoom::getRoomTypeId, query.getRoomTypeId())
                .eq(StringUtils.hasText(query.getGenderPolicy()), DormRoom::getGenderPolicy,
                        DormSupport.normalizeOptionalOrNull(query.getGenderPolicy(),
                                DormBaseConstants.GENDER_POLICIES, "性别策略"))
                .eq(StringUtils.hasText(query.getStatus()), DormRoom::getStatus,
                        DormSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormBaseConstants.ROOM_STATUSES, "房间状态"))
                .orderByDesc(DormRoom::getCreatedAt)
                .orderByDesc(DormRoom::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormRoom::getRoomCode, keyword)
                    .or().like(DormRoom::getRoomName, keyword));
        }
        IPage<DormRoom> source = roomMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormRoomVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormRoom> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormRoomVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        Long roomId = ValueFormats.requireId(id, "房间ID");
        return toVO(requireAccessible(resolvedCompanyId, roomId));
    }

    @Override
    public String create(DormRoomUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long buildingId = ValueFormats.requireId(request.getBuildingId(), "楼栋ID");
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_CREATE, companyId, null, buildingId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormBuilding building = requireBuildingForWrite(companyId, buildingId);
        if (DormBaseConstants.BUILDING_STATUS_CLOSED.equals(building.getStatus())) {
            throw new ServiceException("已关闭楼栋不允许新增房间");
        }
        validateFloorAndType(buildingId, companyId, fields);
        requireUniqueCode(companyId, buildingId, fields.roomCode, null);
        DormRoom room = new DormRoom();
        room.setCompanyId(companyId);
        room.setBuildingId(buildingId);
        room.setFloorId(fields.floorId);
        room.setRoomCode(fields.roomCode);
        room.setRoomName(fields.roomName);
        room.setRoomTypeId(fields.roomTypeId);
        room.setLocationId(fields.locationId);
        room.setGenderPolicy(fields.genderPolicy);
        room.setCapacity(fields.capacity);
        room.setCurrentOccupancy(0);
        room.setRoomArea(fields.roomArea);
        room.setMonthlyRent(fields.monthlyRent);
        room.setMonthlyServiceFee(fields.monthlyServiceFee);
        room.setFacilities(fields.facilities);
        room.setManagerEmployeeId(fields.managerEmployeeId);
        room.setRemark(fields.remark);
        room.setStatus(DormBaseConstants.ROOM_STATUS_AVAILABLE);
        String afterJson = DormSupport.roomSnapshot(room);
        return String.valueOf(txService.create(room, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(DormRoomUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long roomId = ValueFormats.requireId(request.getId(), "房间ID");
        DormSupport.checkOptionalId(request.getBuildingId(), "楼栋ID");
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_UPDATE, companyId, roomId,
                request.getBuildingId(), fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormRoom current = requireAccessible(companyId, roomId);
        if (request.getBuildingId() != null && !request.getBuildingId().equals(current.getBuildingId())) {
            throw new ServiceException("房间所属楼栋不允许修改");
        }
        DormBuilding building = requireBuildingForWrite(companyId, current.getBuildingId());
        if (DormBaseConstants.BUILDING_STATUS_CLOSED.equals(building.getStatus())) {
            throw new ServiceException("已关闭楼栋不允许修改房间");
        }
        if (DormBaseConstants.ROOM_STATUS_CLOSED.equals(current.getStatus())) {
            throw new ServiceException("已关闭房间不允许修改");
        }
        validateFloorAndType(current.getBuildingId(), companyId, fields);
        int occupancy = current.getCurrentOccupancy() == null ? 0 : current.getCurrentOccupancy();
        if (fields.capacity < occupancy) {
            throw new ServiceException("房间容纳人数不能小于当前入住人数");
        }
        requireUniqueCode(companyId, current.getBuildingId(), fields.roomCode, roomId);
        String beforeJson = DormSupport.roomSnapshot(current);
        DormRoom after = DormSupport.copyRoom(current);
        after.setFloorId(fields.floorId);
        after.setRoomCode(fields.roomCode);
        after.setRoomName(fields.roomName);
        after.setRoomTypeId(fields.roomTypeId);
        after.setLocationId(fields.locationId);
        after.setGenderPolicy(fields.genderPolicy);
        after.setCapacity(fields.capacity);
        after.setRoomArea(fields.roomArea);
        after.setMonthlyRent(fields.monthlyRent);
        after.setMonthlyServiceFee(fields.monthlyServiceFee);
        after.setFacilities(fields.facilities);
        after.setManagerEmployeeId(fields.managerEmployeeId);
        after.setRemark(fields.remark);
        String afterJson = DormSupport.roomSnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, DormRoomStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long roomId = ValueFormats.requireId(id, "房间ID");
        String targetStatus = DormSupport.normalizeRequired(
                DormSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                DormBaseConstants.ROOM_STATUSES, "目标状态");
        String reason = DormSupport.reasonOrDefault(
                DormSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                DormBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormBaseConstants.ACTION_STATUS,
                DormSupport.str(resolvedCompanyId), DormSupport.str(roomId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormRoom current = requireAccessible(resolvedCompanyId, roomId);
        String currentStatus = current.getStatus();
        if (targetStatus.equals(currentStatus)) {
            throw new ServiceException("房间状态不能从 " + currentStatus + " 变更为 " + targetStatus);
        }
        if (DormBaseConstants.ROOM_STATUS_FULL.equals(targetStatus)) {
            throw new ServiceException("房间状态 FULL 由入住业务自动维护，不允许人工设置");
        }
        if (DormBaseConstants.ROOM_STATUS_FULL.equals(currentStatus)) {
            throw new ServiceException("房间状态 FULL 由入住业务维护，不允许人工变更");
        }
        int occupancy = current.getCurrentOccupancy() == null ? 0 : current.getCurrentOccupancy();
        if ((DormBaseConstants.ROOM_STATUS_CLOSED.equals(targetStatus)
                || DormBaseConstants.ROOM_STATUS_MAINTENANCE.equals(targetStatus)) && occupancy > 0) {
            throw new ServiceException("房间仍有在住人员，不允许变更为 " + targetStatus);
        }
        if (DormBaseConstants.ROOM_STATUS_AVAILABLE.equals(targetStatus)
                && current.getCapacity() != null && occupancy >= current.getCapacity()) {
            throw new ServiceException("房间已满，不允许变更为 AVAILABLE");
        }
        if (!DormBaseConstants.canTransitRoomStatus(currentStatus, targetStatus)) {
            throw new ServiceException("房间状态不允许从 " + currentStatus + " 变更为 " + targetStatus);
        }
        String beforeJson = DormSupport.roomSnapshot(current);
        DormRoom after = DormSupport.copyRoom(current);
        after.setStatus(targetStatus);
        String afterJson = DormSupport.roomSnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormRoom requireAccessible(Long companyId, Long roomId) {
        DormRoom room = roomMapper.selectById(roomId);
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("房间不存在或无权访问");
        }
        return room;
    }

    private DormBuilding requireBuildingForWrite(Long companyId, Long buildingId) {
        DormBuilding building = buildingMapper.selectById(buildingId);
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
        return building;
    }

    private void validateFloorAndType(Long buildingId, Long companyId, Fields fields) {
        if (fields.floorId != null) {
            DormFloor floor = floorMapper.selectById(fields.floorId);
            if (floor == null || !buildingId.equals(floor.getBuildingId())) {
                throw new ServiceException("楼层不存在或不属于该楼栋");
            }
        }
        if (fields.roomTypeId != null) {
            DormType type = typeMapper.selectById(fields.roomTypeId);
            if (type == null || !companyId.equals(type.getCompanyId())) {
                throw new ServiceException("宿舍类型不存在或无权访问");
            }
        }
    }

    private void requireUniqueCode(Long companyId, Long buildingId, String roomCode, Long excludeId) {
        Long count = roomMapper.selectCount(Wrappers.<DormRoom>lambdaQuery()
                .eq(DormRoom::getCompanyId, companyId)
                .eq(DormRoom::getBuildingId, buildingId)
                .eq(DormRoom::getRoomCode, roomCode)
                .ne(excludeId != null, DormRoom::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("房间编码已存在");
        }
    }

    private static Fields normalizeFields(DormRoomUpsertRequest request) {
        Fields fields = new Fields();
        DormSupport.checkOptionalId(request.getFloorId(), "楼层ID");
        fields.floorId = request.getFloorId();
        fields.roomCode = ValueFormats.requireText(request.getRoomCode(), "房间编码",
                DormBaseConstants.CODE_MAX_LEN);
        fields.roomName = ValueFormats.requireText(request.getRoomName(), "房间名称",
                DormBaseConstants.NAME_MAX_LEN);
        DormSupport.checkOptionalId(request.getRoomTypeId(), "宿舍类型ID");
        fields.roomTypeId = request.getRoomTypeId();
        DormSupport.checkOptionalId(request.getLocationId(), "位置ID");
        fields.locationId = request.getLocationId();
        String genderPolicy = DormSupport.trimToNull(request.getGenderPolicy());
        fields.genderPolicy = genderPolicy == null ? DormBaseConstants.GENDER_UNRESTRICTED
                : DormSupport.normalizeRequired(genderPolicy, DormBaseConstants.GENDER_POLICIES, "性别策略");
        if (request.getCapacity() == null) {
            throw new ServiceException("房间容纳人数不能为空");
        }
        if (request.getCapacity() < DormBaseConstants.MIN_CAPACITY) {
            throw new ServiceException("房间容纳人数必须大于等于 " + DormBaseConstants.MIN_CAPACITY);
        }
        fields.capacity = request.getCapacity();
        fields.roomArea = DormSupport.optionalNotNegative(request.getRoomArea(), "房间面积");
        fields.monthlyRent = DormSupport.optionalNotNegative(request.getMonthlyRent(), "月租金");
        fields.monthlyServiceFee = DormSupport.optionalNotNegative(request.getMonthlyServiceFee(), "月服务费");
        fields.facilities = DormSupport.normalizeJsonOrNull(request.getFacilities(), "房间设施");
        DormSupport.checkOptionalId(request.getManagerEmployeeId(), "房间管理员ID");
        fields.managerEmployeeId = request.getManagerEmployeeId();
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                DormBaseConstants.ROOM_REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static String fingerprint(String action, Long companyId, Long roomId, Long requestBuildingId,
                                      Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormSupport.str(companyId),
                DormSupport.str(roomId), DormSupport.str(requestBuildingId), DormSupport.str(fields.floorId),
                fields.roomCode, fields.roomName, DormSupport.str(fields.roomTypeId),
                DormSupport.str(fields.locationId), fields.genderPolicy, DormSupport.str(fields.capacity),
                DormSupport.decimal(fields.roomArea), DormSupport.decimal(fields.monthlyRent),
                DormSupport.decimal(fields.monthlyServiceFee), fields.facilities,
                DormSupport.str(fields.managerEmployeeId), fields.remark, reason));
    }

    private DormRoomVO toVO(DormRoom room) {
        DormRoomVO vo = new DormRoomVO();
        vo.setId(ValueFormats.id(room.getId()));
        vo.setCompanyId(ValueFormats.id(room.getCompanyId()));
        vo.setBuildingId(ValueFormats.id(room.getBuildingId()));
        vo.setFloorId(ValueFormats.id(room.getFloorId()));
        vo.setRoomCode(room.getRoomCode());
        vo.setRoomName(room.getRoomName());
        vo.setRoomTypeId(ValueFormats.id(room.getRoomTypeId()));
        vo.setLocationId(ValueFormats.id(room.getLocationId()));
        vo.setGenderPolicy(room.getGenderPolicy());
        vo.setCapacity(room.getCapacity());
        vo.setCurrentOccupancy(room.getCurrentOccupancy());
        vo.setRoomArea(DormSupport.decimal(room.getRoomArea()));
        vo.setMonthlyRent(DormSupport.decimal(room.getMonthlyRent()));
        vo.setMonthlyServiceFee(DormSupport.decimal(room.getMonthlyServiceFee()));
        vo.setFacilities(room.getFacilities());
        vo.setManagerEmployeeId(ValueFormats.id(room.getManagerEmployeeId()));
        vo.setStatus(room.getStatus());
        vo.setRemark(room.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(room.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(room.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long floorId;
        private String roomCode;
        private String roomName;
        private Long roomTypeId;
        private Long locationId;
        private String genderPolicy;
        private Integer capacity;
        private BigDecimal roomArea;
        private BigDecimal monthlyRent;
        private BigDecimal monthlyServiceFee;
        private String facilities;
        private Long managerEmployeeId;
        private String remark;
    }
}
