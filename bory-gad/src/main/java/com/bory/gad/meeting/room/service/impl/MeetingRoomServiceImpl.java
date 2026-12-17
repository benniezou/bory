package com.bory.gad.meeting.room.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomStatusHistory;
import com.bory.gad.meeting.room.domain.MeetingRoomVersion;
import com.bory.gad.meeting.room.dto.MeetingRoomQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomStatusChangeRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomUpsertRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomStatusHistoryMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomVersionMapper;
import com.bory.gad.meeting.room.service.IMeetingRoomService;
import com.bory.gad.meeting.room.vo.MeetingRoomStatusHistoryVO;
import com.bory.gad.meeting.room.vo.MeetingRoomVO;
import com.bory.gad.meeting.room.vo.MeetingRoomVersionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 会议室档案编排（gad_meeting_room / version / status_history）。
 *
 * <p>新建时通过公共编码服务 {@code BusinessNumberGenerator.next("GAD_MEETING_ROOM", null)} 发放永久编码，
 * 不做 max 查询、不回收；每次修改或状态/开放状态变更推进 version_no 并写版本快照，
 * 任何 room_status/open_status 变更同步写状态历史。
 */
@Service
public class MeetingRoomServiceImpl implements IMeetingRoomService {

    private static final String BIZ = MeetingRoomTxService.BIZ;

    private final MeetingRoomTxService txService;

    private final MeetingRoomMapper roomMapper;

    private final MeetingRoomVersionMapper versionMapper;

    private final MeetingRoomStatusHistoryMapper statusHistoryMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingRoomServiceImpl(MeetingRoomTxService txService,
                                  MeetingRoomMapper roomMapper,
                                  MeetingRoomVersionMapper versionMapper,
                                  MeetingRoomStatusHistoryMapper statusHistoryMapper,
                                  BusinessNumberGenerator numberGenerator,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.roomMapper = roomMapper;
        this.versionMapper = versionMapper;
        this.statusHistoryMapper = statusHistoryMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingRoomVO> page(MeetingRoomQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingRoomSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingRoom> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingRoom>lambdaQuery()
                .eq(MeetingRoom::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getRoomType()), MeetingRoom::getRoomType,
                        MeetingRoomSupport.normalizeOptionalOrNull(query.getRoomType(),
                                MeetingRoomConstants.ROOM_TYPES, "会议室类型"))
                .eq(StringUtils.hasText(query.getOpenStatus()), MeetingRoom::getOpenStatus,
                        MeetingRoomSupport.normalizeOptionalOrNull(query.getOpenStatus(),
                                MeetingRoomConstants.OPEN_STATUSES, "开放状态"))
                .eq(StringUtils.hasText(query.getRoomStatus()), MeetingRoom::getRoomStatus,
                        MeetingRoomSupport.normalizeOptionalOrNull(query.getRoomStatus(),
                                MeetingRoomConstants.ROOM_STATUSES, "会议室状态"))
                .eq(query.getLocationId() != null, MeetingRoom::getLocationId, query.getLocationId())
                .orderByDesc(MeetingRoom::getCreatedAt)
                .orderByDesc(MeetingRoom::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingRoom::getRoomCode, kw)
                    .or().like(MeetingRoom::getRoomName, kw)
                    .or().like(MeetingRoom::getBuildingName, kw));
        }
        IPage<MeetingRoom> source = roomMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingRoomVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingRoomVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id, false));
    }

    @Override
    public List<MeetingRoomVersionVO> versions(Long companyId, Long id) {
        MeetingRoom room = requireAccessible(companyId, id, false);
        List<MeetingRoomVersion> rows = versionMapper.selectList(
                Wrappers.<MeetingRoomVersion>lambdaQuery()
                        .eq(MeetingRoomVersion::getRoomId, room.getId())
                        .orderByDesc(MeetingRoomVersion::getVersionNo));
        return rows == null ? new ArrayList<>()
                : rows.stream().map(this::toVersionVO).collect(Collectors.toList());
    }

    @Override
    public List<MeetingRoomStatusHistoryVO> statusHistory(Long companyId, Long id) {
        MeetingRoom room = requireAccessible(companyId, id, false);
        List<MeetingRoomStatusHistory> rows = statusHistoryMapper.selectList(
                Wrappers.<MeetingRoomStatusHistory>lambdaQuery()
                        .eq(MeetingRoomStatusHistory::getCompanyId, room.getCompanyId())
                        .eq(MeetingRoomStatusHistory::getRoomId, room.getId())
                        .orderByDesc(MeetingRoomStatusHistory::getOperatedAt)
                        .orderByDesc(MeetingRoomStatusHistory::getId));
        return rows == null ? new ArrayList<>()
                : rows.stream().map(this::toStatusHistoryVO).collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(MeetingRoomUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        rejectManualRoomCode(request.getRoomCode());
        RoomFields fields = normalizeRoomFields(request);
        String requestedReason = ValueFormats.trimToNull(request.getChangeReason(),
                MeetingRoomConstants.CHANGE_REASON_MAX_LEN, "变更原因");
        String createReason = requestedReason == null
                ? MeetingRoomConstants.DEFAULT_CREATE_REASON : requestedReason;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_CREATE,
                MeetingRoomSupport.str(companyId), fields.roomName, fields.roomType,
                MeetingRoomSupport.str(fields.locationId), MeetingRoomSupport.str(fields.buildingName),
                MeetingRoomSupport.str(fields.floorName), MeetingRoomSupport.decimal(fields.roomArea),
                MeetingRoomSupport.str(fields.capacity), MeetingRoomSupport.str(fields.maxCapacity),
                MeetingRoomSupport.str(fields.layoutType), MeetingRoomSupport.str(fields.managerDeptId),
                MeetingRoomSupport.str(fields.managerEmployeeId), MeetingRoomSupport.str(fields.description),
                createReason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String roomCode = numberGenerator.next(MeetingRoomConstants.ROOM_NUMBER_BUSINESS_TYPE, null);
        if (!StringUtils.hasText(roomCode)) {
            throw new ServiceException("会议室编码生成失败");
        }
        MeetingRoom room = new MeetingRoom();
        room.setCompanyId(companyId);
        room.setRoomCode(roomCode.trim());
        room.setRoomName(fields.roomName);
        room.setRoomType(fields.roomType);
        room.setLocationId(fields.locationId);
        room.setBuildingName(fields.buildingName);
        room.setFloorName(fields.floorName);
        room.setRoomArea(fields.roomArea);
        room.setCapacity(fields.capacity);
        room.setMaxCapacity(fields.maxCapacity);
        room.setLayoutType(fields.layoutType);
        room.setOpenStatus(MeetingRoomConstants.OPEN_STATUS_OPEN);
        room.setRoomStatus(MeetingRoomConstants.ROOM_STATUS_AVAILABLE);
        room.setManagerDeptId(fields.managerDeptId);
        room.setManagerEmployeeId(fields.managerEmployeeId);
        room.setDescription(fields.description);
        room.setVersionNo(1);
        room.setCreatedBy(operator.getOperatorId());
        room.setUpdatedBy(operator.getOperatorId());
        MeetingRoomVersion version = new MeetingRoomVersion();
        version.setVersionNo(1);
        version.setBeforeSnapshot(null);
        version.setAfterSnapshot(MeetingRoomSupport.roomSnapshot(room));
        version.setChangeReason(createReason);
        MeetingRoomStatusHistory history = new MeetingRoomStatusHistory();
        history.setBeforeStatus(null);
        history.setAfterStatus(room.getRoomStatus());
        history.setReason(createReason);
        history.setSourceType(MeetingRoomConstants.SOURCE_CREATE);
        return String.valueOf(txService.create(room, version, history, operator, key, fingerprint));
    }

    @Override
    public void update(MeetingRoomUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        Long roomId = ValueFormats.requireId(request.getId(), "会议室ID");
        rejectManualRoomCode(request.getRoomCode());
        RoomFields fields = normalizeRoomFields(request);
        String reason = ValueFormats.requireText(request.getChangeReason(), "变更原因",
                MeetingRoomConstants.CHANGE_REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_UPDATE,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(roomId),
                MeetingRoomSupport.str(request.getVersionNo()), fields.roomName, fields.roomType,
                MeetingRoomSupport.str(fields.locationId), MeetingRoomSupport.str(fields.buildingName),
                MeetingRoomSupport.str(fields.floorName), MeetingRoomSupport.decimal(fields.roomArea),
                MeetingRoomSupport.str(fields.capacity), MeetingRoomSupport.str(fields.maxCapacity),
                MeetingRoomSupport.str(fields.layoutType), MeetingRoomSupport.str(fields.managerDeptId),
                MeetingRoomSupport.str(fields.managerEmployeeId), MeetingRoomSupport.str(fields.description),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoom current = requireAccessible(companyId, roomId, true);
        checkVersion(request.getVersionNo(), current.getVersionNo());
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        MeetingRoom before = MeetingRoomSupport.copyRoom(current);
        MeetingRoom after = MeetingRoomSupport.copyRoom(current);
        after.setRoomName(fields.roomName);
        after.setRoomType(fields.roomType);
        after.setLocationId(fields.locationId);
        after.setBuildingName(fields.buildingName);
        after.setFloorName(fields.floorName);
        after.setRoomArea(fields.roomArea);
        after.setCapacity(fields.capacity);
        after.setMaxCapacity(fields.maxCapacity);
        after.setLayoutType(fields.layoutType);
        after.setManagerDeptId(fields.managerDeptId);
        after.setManagerEmployeeId(fields.managerEmployeeId);
        after.setDescription(fields.description);
        after.setVersionNo(newVersion);
        MeetingRoom patch = MeetingRoomSupport.copyRoom(after);
        MeetingRoomVersion version = new MeetingRoomVersion();
        version.setVersionNo(newVersion);
        version.setBeforeSnapshot(MeetingRoomSupport.roomSnapshot(before));
        version.setAfterSnapshot(MeetingRoomSupport.roomSnapshot(after));
        version.setChangeReason(reason);
        txService.update(current, patch, version, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, MeetingRoomStatusChangeRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long roomId = ValueFormats.requireId(id, "会议室ID");
        String targetRoomStatus = MeetingRoomSupport.normalizeOptionalOrNull(request.getRoomStatus(),
                MeetingRoomConstants.ROOM_STATUSES, "会议室状态");
        String targetOpenStatus = MeetingRoomSupport.normalizeOptionalOrNull(request.getOpenStatus(),
                MeetingRoomConstants.OPEN_STATUSES, "开放状态");
        if (targetRoomStatus == null && targetOpenStatus == null) {
            throw new ServiceException("至少需要指定一个目标状态（roomStatus/openStatus）");
        }
        String reason = ValueFormats.requireText(
                MeetingRoomSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "变更原因", MeetingRoomConstants.CHANGE_REASON_MAX_LEN);
        String sourceType = ValueFormats.trimToNull(request.getSourceType(),
                MeetingRoomConstants.SOURCE_TYPE_MAX_LEN, "来源业务类型");
        MeetingRoomSupport.checkOptionalId(request.getSourceId(), "来源业务ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_STATUS,
                MeetingRoomSupport.str(resolvedCompanyId), MeetingRoomSupport.str(roomId),
                MeetingRoomSupport.str(request.getVersionNo()), MeetingRoomSupport.str(targetRoomStatus),
                MeetingRoomSupport.str(targetOpenStatus), reason, MeetingRoomSupport.str(sourceType),
                MeetingRoomSupport.str(request.getSourceId())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoom current = requireAccessible(resolvedCompanyId, roomId, true);
        checkVersion(request.getVersionNo(), current.getVersionNo());
        boolean roomChanged = targetRoomStatus != null && !targetRoomStatus.equals(current.getRoomStatus());
        boolean openChanged = targetOpenStatus != null && !targetOpenStatus.equals(current.getOpenStatus());
        if (targetRoomStatus != null && !roomChanged) {
            throw new ServiceException("会议室状态不能从 " + current.getRoomStatus()
                    + " 变更为 " + targetRoomStatus);
        }
        if (targetOpenStatus != null && !openChanged) {
            throw new ServiceException("开放状态不能从 " + current.getOpenStatus()
                    + " 变更为 " + targetOpenStatus);
        }
        if (roomChanged && !MeetingRoomConstants.canTransitRoomStatus(current.getRoomStatus(), targetRoomStatus)) {
            throw new ServiceException("会议室状态不允许从 " + current.getRoomStatus()
                    + " 变更为 " + targetRoomStatus);
        }
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        LocalDateTime now = LocalDateTime.now();
        MeetingRoom before = MeetingRoomSupport.copyRoom(current);
        MeetingRoom after = MeetingRoomSupport.copyRoom(current);
        if (roomChanged) {
            after.setRoomStatus(targetRoomStatus);
        }
        if (openChanged) {
            after.setOpenStatus(targetOpenStatus);
        }
        after.setVersionNo(newVersion);
        MeetingRoom patch = MeetingRoomSupport.copyRoom(after);
        MeetingRoomVersion version = new MeetingRoomVersion();
        version.setVersionNo(newVersion);
        version.setBeforeSnapshot(MeetingRoomSupport.roomSnapshot(before));
        version.setAfterSnapshot(MeetingRoomSupport.roomSnapshot(after));
        version.setChangeReason(reason);
        List<MeetingRoomStatusHistory> histories = new ArrayList<>();
        if (roomChanged) {
            MeetingRoomStatusHistory history = new MeetingRoomStatusHistory();
            history.setBeforeStatus(current.getRoomStatus());
            history.setAfterStatus(targetRoomStatus);
            history.setReason(reason);
            history.setSourceType(sourceType != null ? sourceType : MeetingRoomConstants.SOURCE_ROOM_STATUS);
            history.setSourceId(request.getSourceId());
            history.setOperatorId(operator.getOperatorId());
            history.setOperatedAt(now);
            histories.add(history);
        }
        if (openChanged) {
            MeetingRoomStatusHistory history = new MeetingRoomStatusHistory();
            history.setBeforeStatus(current.getOpenStatus());
            history.setAfterStatus(targetOpenStatus);
            history.setReason(reason);
            history.setSourceType(sourceType != null ? sourceType : MeetingRoomConstants.SOURCE_OPEN_STATUS);
            history.setSourceId(request.getSourceId());
            history.setOperatorId(operator.getOperatorId());
            history.setOperatedAt(now);
            histories.add(history);
        }
        txService.transition(current, patch, version, histories, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private MeetingRoom requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long roomId = ValueFormats.requireId(id, "会议室ID");
        MeetingRoom room = roomMapper.selectById(roomId);
        if (room == null || !resolvedCompanyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return room;
    }

    private static void rejectManualRoomCode(String roomCode) {
        if (StringUtils.hasText(roomCode)) {
            throw new ServiceException("会议室编码由系统生成，不允许手工指定");
        }
    }

    private static void checkVersion(Integer requested, Integer current) {
        if (requested != null && !requested.equals(current)) {
            throw new ServiceException("会议室档案已被他人修改，请刷新后重试", HttpStatus.CONFLICT);
        }
    }

    private static RoomFields normalizeRoomFields(MeetingRoomUpsertRequest request) {
        RoomFields fields = new RoomFields();
        fields.roomName = ValueFormats.requireText(request.getRoomName(), "会议室名称",
                MeetingRoomConstants.NAME_MAX_LEN);
        fields.roomType = MeetingRoomSupport.normalizeRequired(request.getRoomType(),
                MeetingRoomConstants.ROOM_TYPES, "会议室类型");
        fields.locationId = ValueFormats.requireId(request.getLocationId(), "地点ID");
        fields.buildingName = ValueFormats.trimToNull(request.getBuildingName(),
                MeetingRoomConstants.BUILDING_MAX_LEN, "建筑名称");
        fields.floorName = ValueFormats.trimToNull(request.getFloorName(),
                MeetingRoomConstants.FLOOR_MAX_LEN, "楼层名称");
        fields.roomArea = request.getRoomArea() == null ? null
                : ValueFormats.requireNotNegative(request.getRoomArea(), "会议室面积");
        fields.capacity = request.getCapacity() == null
                ? MeetingRoomConstants.DEFAULT_CAPACITY : request.getCapacity();
        if (fields.capacity < MeetingRoomConstants.MIN_CAPACITY) {
            throw new ServiceException("标准容纳人数必须大于等于 1");
        }
        fields.maxCapacity = request.getMaxCapacity();
        if (fields.maxCapacity != null && fields.maxCapacity < fields.capacity) {
            throw new ServiceException("最大容纳人数不能小于标准容纳人数");
        }
        fields.layoutType = MeetingRoomSupport.normalizeOptionalOrNull(request.getLayoutType(),
                MeetingRoomConstants.LAYOUT_TYPES, "布局类型");
        fields.managerDeptId = request.getManagerDeptId();
        MeetingRoomSupport.checkOptionalId(fields.managerDeptId, "管理部门ID");
        fields.managerEmployeeId = request.getManagerEmployeeId();
        MeetingRoomSupport.checkOptionalId(fields.managerEmployeeId, "管理责任人ID");
        fields.description = ValueFormats.trimToNull(request.getDescription(),
                MeetingRoomConstants.ROOM_DESC_MAX_LEN, "会议室说明");
        return fields;
    }

    private MeetingRoomVO toVO(MeetingRoom room) {
        MeetingRoomVO vo = new MeetingRoomVO();
        vo.setId(ValueFormats.id(room.getId()));
        vo.setCompanyId(ValueFormats.id(room.getCompanyId()));
        vo.setRoomCode(room.getRoomCode());
        vo.setRoomName(room.getRoomName());
        vo.setRoomType(room.getRoomType());
        vo.setLocationId(ValueFormats.id(room.getLocationId()));
        vo.setBuildingName(room.getBuildingName());
        vo.setFloorName(room.getFloorName());
        vo.setRoomArea(ValueFormats.decimal(room.getRoomArea()));
        vo.setCapacity(room.getCapacity());
        vo.setMaxCapacity(room.getMaxCapacity());
        vo.setLayoutType(room.getLayoutType());
        vo.setOpenStatus(room.getOpenStatus());
        vo.setRoomStatus(room.getRoomStatus());
        vo.setManagerDeptId(ValueFormats.id(room.getManagerDeptId()));
        vo.setManagerEmployeeId(ValueFormats.id(room.getManagerEmployeeId()));
        vo.setDescription(room.getDescription());
        vo.setVersionNo(room.getVersionNo());
        vo.setCreatedBy(ValueFormats.id(room.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(room.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(room.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(room.getUpdatedAt()));
        return vo;
    }

    private MeetingRoomVersionVO toVersionVO(MeetingRoomVersion version) {
        MeetingRoomVersionVO vo = new MeetingRoomVersionVO();
        vo.setId(ValueFormats.id(version.getId()));
        vo.setCompanyId(ValueFormats.id(version.getCompanyId()));
        vo.setRoomId(ValueFormats.id(version.getRoomId()));
        vo.setVersionNo(version.getVersionNo());
        vo.setBeforeSnapshot(version.getBeforeSnapshot());
        vo.setAfterSnapshot(version.getAfterSnapshot());
        vo.setChangeReason(version.getChangeReason());
        vo.setOperatorId(ValueFormats.id(version.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(version.getOperatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(version.getCreatedAt()));
        return vo;
    }

    private MeetingRoomStatusHistoryVO toStatusHistoryVO(MeetingRoomStatusHistory history) {
        MeetingRoomStatusHistoryVO vo = new MeetingRoomStatusHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setCompanyId(ValueFormats.id(history.getCompanyId()));
        vo.setRoomId(ValueFormats.id(history.getRoomId()));
        vo.setBeforeStatus(history.getBeforeStatus());
        vo.setAfterStatus(history.getAfterStatus());
        vo.setReason(history.getReason());
        vo.setSourceType(history.getSourceType());
        vo.setSourceId(ValueFormats.id(history.getSourceId()));
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(history.getOperatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }

    private static final class RoomFields {
        private String roomName;
        private String roomType;
        private Long locationId;
        private String buildingName;
        private String floorName;
        private BigDecimal roomArea;
        private Integer capacity;
        private Integer maxCapacity;
        private String layoutType;
        private Long managerDeptId;
        private Long managerEmployeeId;
        private String description;
    }
}
