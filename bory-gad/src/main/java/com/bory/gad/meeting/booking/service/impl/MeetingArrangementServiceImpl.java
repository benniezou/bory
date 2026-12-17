package com.bory.gad.meeting.booking.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingApplication;
import com.bory.gad.meeting.booking.domain.MeetingArrangement;
import com.bory.gad.meeting.booking.domain.MeetingArrangementRoom;
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.dto.MeetingArrangementActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingArrangementQuery;
import com.bory.gad.meeting.booking.dto.MeetingArrangementRoomRequest;
import com.bory.gad.meeting.booking.dto.MeetingArrangementUpsertRequest;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationMapper;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementMapper;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementRoomMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingMapper;
import com.bory.gad.meeting.booking.service.IMeetingArrangementService;
import com.bory.gad.meeting.booking.vo.MeetingArrangementRoomVO;
import com.bory.gad.meeting.booking.vo.MeetingArrangementVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * GAD-04 会议安排编排（gad_meeting_arrangement / gad_meeting_arrangement_room）。
 *
 * <p>安排单号由 {@code BusinessNumberGenerator.next("GAD_MEETING_ARRANGEMENT", null)} 发放并拒绝手工指定；
 * 按 arrangement_type 校验来源单据（APPLICATION 必填 application_id、BOOKING 必填 booking_id、
 * ADJUSTMENT 必填且仅填其一）；确认人/驳回人不得为安排人或来源单据申请人/发起人。
 */
@Service
public class MeetingArrangementServiceImpl implements IMeetingArrangementService {

    private static final String BIZ = MeetingArrangementTxService.BIZ;

    private final MeetingArrangementTxService txService;

    private final MeetingArrangementMapper arrangementMapper;

    private final MeetingArrangementRoomMapper arrangementRoomMapper;

    private final MeetingBookingMapper bookingMapper;

    private final MeetingApplicationMapper applicationMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingArrangementServiceImpl(MeetingArrangementTxService txService,
                                         MeetingArrangementMapper arrangementMapper,
                                         MeetingArrangementRoomMapper arrangementRoomMapper,
                                         MeetingBookingMapper bookingMapper,
                                         MeetingApplicationMapper applicationMapper,
                                         BusinessNumberGenerator numberGenerator,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.arrangementMapper = arrangementMapper;
        this.arrangementRoomMapper = arrangementRoomMapper;
        this.bookingMapper = bookingMapper;
        this.applicationMapper = applicationMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingArrangementVO> page(MeetingArrangementQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingBookingSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingArrangement> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingArrangement>lambdaQuery()
                .eq(MeetingArrangement::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getArrangementType()), MeetingArrangement::getArrangementType,
                        MeetingBookingSupport.normalizeOptional(query.getArrangementType(),
                                MeetingBookingConstants.ARRANGEMENT_TYPES, "安排类型", null))
                .eq(StringUtils.hasText(query.getConfirmStatus()), MeetingArrangement::getConfirmStatus,
                        MeetingBookingSupport.normalizeOptional(query.getConfirmStatus(),
                                MeetingBookingConstants.ARRANGEMENT_STATUSES, "确认状态", null))
                .eq(query.getApplicationId() != null, MeetingArrangement::getApplicationId,
                        MeetingBookingSupport.optionalId(query.getApplicationId(), "会议申请ID"))
                .eq(query.getBookingId() != null, MeetingArrangement::getBookingId,
                        MeetingBookingSupport.optionalId(query.getBookingId(), "会议预约ID"))
                .orderByDesc(MeetingArrangement::getCreatedAt)
                .orderByDesc(MeetingArrangement::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingArrangement::getArrangementNo, kw)
                    .or().like(MeetingArrangement::getRemark, kw));
        }
        IPage<MeetingArrangement> source = arrangementMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingArrangementVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingArrangementVO detail(Long companyId, Long id) {
        MeetingArrangement arrangement = requireAccessible(companyId, id);
        MeetingArrangementVO vo = toVO(arrangement);
        vo.setRooms(loadRooms(arrangement.getId()).stream().map(this::toRoomVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 新建 / 编辑

    @Override
    public String create(MeetingArrangementUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingBookingSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        MeetingBookingSupport.rejectManualNumber(request.getArrangementNo(), "安排单号");
        ArrangementFields fields = normalizeFields(request);
        resolveSource(companyId, fields.arrangementType, fields.applicationId, fields.bookingId);
        List<MeetingArrangementRoom> rooms = normalizeRooms(request.getRooms());
        if (rooms.isEmpty()) {
            throw new ServiceException("安排会议室明细不能为空");
        }
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingBookingConstants.ACTION_CREATE, companyId, null, fields, rooms);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String arrangementNo = numberGenerator.next(MeetingBookingConstants.NUMBER_ARRANGEMENT, null);
        if (!StringUtils.hasText(arrangementNo)) {
            throw new ServiceException("会议安排编号生成失败");
        }
        MeetingArrangement arrangement = new MeetingArrangement();
        arrangement.setCompanyId(companyId);
        arrangement.setArrangementNo(arrangementNo.trim());
        arrangement.setApplicationId(fields.applicationId);
        arrangement.setBookingId(fields.bookingId);
        arrangement.setArrangementType(fields.arrangementType);
        arrangement.setArrangedBy(operator.getOperatorId());
        arrangement.setConfirmStatus(MeetingBookingConstants.ARRANGEMENT_STATUS_PENDING);
        arrangement.setRemark(fields.remark);
        return String.valueOf(txService.create(arrangement, rooms, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingArrangementUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingBookingSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long arrangementId = ValueFormats.requireId(id, "会议安排ID");
        MeetingBookingSupport.rejectManualNumber(request.getArrangementNo(), "安排单号");
        ArrangementFields fields = normalizeFields(request);
        resolveSource(companyId, fields.arrangementType, fields.applicationId, fields.bookingId);
        List<MeetingArrangementRoom> newRooms = normalizeRooms(request.getRooms());
        if (newRooms.isEmpty()) {
            throw new ServiceException("安排会议室明细不能为空");
        }
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingBookingConstants.ACTION_UPDATE, companyId, arrangementId,
                fields, newRooms);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingArrangement current = requireAccessible(companyId, arrangementId);
        requireStatus(current.getConfirmStatus(), MeetingBookingConstants.ARRANGEMENT_EDITABLE_STATUSES, "编辑");
        MeetingArrangement patch = new MeetingArrangement();
        patch.setApplicationId(fields.applicationId);
        patch.setBookingId(fields.bookingId);
        patch.setArrangementType(fields.arrangementType);
        patch.setRemark(fields.remark);
        txService.update(current, patch, loadRooms(current.getId()), newRooms, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 确认 / 驳回

    @Override
    public void confirm(Long companyId, Long id, MeetingArrangementActionRequest request, String rawKey) {
        MeetingArrangementActionRequest req = request == null ? new MeetingArrangementActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long arrangementId = ValueFormats.requireId(id, "会议安排ID");
        String rawReason = MeetingBookingSupport.firstNonBlank(req.getReason(), req.getChangeReason(),
                req.getRemark());
        String reason = rawReason == null ? MeetingBookingConstants.DEFAULT_CONFIRM_REASON
                : ValueFormats.trimToNull(rawReason, MeetingBookingConstants.REASON_MAX_LEN, "确认说明");
        String reviewComment = ValueFormats.trimToNull(
                MeetingBookingSupport.firstNonBlank(req.getRemark(), reason),
                MeetingBookingConstants.REVIEW_COMMENT_MAX_LEN, "审核意见");
        Long attachmentRelationId = MeetingBookingSupport.optionalId(req.getAttachmentRelationId(),
                "审核附件关系ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                MeetingBookingConstants.ACTION_CONFIRM, MeetingBookingSupport.str(resolvedCompanyId),
                MeetingBookingSupport.str(arrangementId), reason, reviewComment,
                MeetingBookingSupport.str(attachmentRelationId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingArrangement current = requireAccessible(resolvedCompanyId, arrangementId);
        requireStatus(current.getConfirmStatus(), MeetingBookingConstants.ARRANGEMENT_CONFIRMABLE_STATUSES,
                "确认");
        MeetingBooking sourceBooking = current.getBookingId() == null ? null
                : requireSourceBooking(resolvedCompanyId, current.getBookingId());
        MeetingApplication sourceApplication = current.getApplicationId() == null ? null
                : requireSourceApplication(resolvedCompanyId, current.getApplicationId());
        if (isArrangerOrApplicant(operator, current, sourceBooking, sourceApplication)) {
            throw new ServiceException("确认人不得为安排人或申请人");
        }
        List<MeetingArrangementRoom> rooms = loadRooms(current.getId());
        if (rooms.isEmpty()) {
            throw new ServiceException("安排会议室明细不能为空");
        }
        txService.confirm(current, rooms, sourceBooking, sourceApplication, reason, reviewComment,
                attachmentRelationId, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, MeetingArrangementActionRequest request, String rawKey) {
        MeetingArrangementActionRequest req = request == null ? new MeetingArrangementActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long arrangementId = ValueFormats.requireId(id, "会议安排ID");
        String rawReason = MeetingBookingSupport.firstNonBlank(req.getReason(), req.getChangeReason(),
                req.getRemark());
        String reason = rawReason == null ? MeetingBookingConstants.DEFAULT_ARRANGEMENT_REJECT_REASON
                : ValueFormats.trimToNull(rawReason, MeetingBookingConstants.REASON_MAX_LEN, "驳回说明");
        String reviewComment = ValueFormats.trimToNull(
                MeetingBookingSupport.firstNonBlank(req.getRemark(), reason),
                MeetingBookingConstants.REVIEW_COMMENT_MAX_LEN, "审核意见");
        Long attachmentRelationId = MeetingBookingSupport.optionalId(req.getAttachmentRelationId(),
                "审核附件关系ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                MeetingBookingConstants.ACTION_REJECT, MeetingBookingSupport.str(resolvedCompanyId),
                MeetingBookingSupport.str(arrangementId), reason, reviewComment,
                MeetingBookingSupport.str(attachmentRelationId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingArrangement current = requireAccessible(resolvedCompanyId, arrangementId);
        requireStatus(current.getConfirmStatus(), MeetingBookingConstants.ARRANGEMENT_REJECTABLE_STATUSES,
                "驳回");
        MeetingBooking sourceBooking = current.getBookingId() == null ? null
                : requireSourceBooking(resolvedCompanyId, current.getBookingId());
        MeetingApplication sourceApplication = current.getApplicationId() == null ? null
                : requireSourceApplication(resolvedCompanyId, current.getApplicationId());
        if (isArrangerOrApplicant(operator, current, sourceBooking, sourceApplication)) {
            throw new ServiceException("驳回人不得为安排人或申请人");
        }
        List<MeetingArrangementRoom> rooms = loadRooms(current.getId());
        txService.reject(current, rooms, reason, reviewComment, attachmentRelationId,
                operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private MeetingArrangement requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        Long arrangementId = ValueFormats.requireId(id, "会议安排ID");
        MeetingArrangement arrangement = arrangementMapper.selectById(arrangementId);
        if (arrangement == null || !resolvedCompanyId.equals(arrangement.getCompanyId())) {
            throw new ServiceException("会议安排不存在或无权访问");
        }
        return arrangement;
    }

    private MeetingBooking requireSourceBooking(Long companyId, Long bookingId) {
        MeetingBooking booking = bookingMapper.selectById(bookingId);
        if (booking == null || !companyId.equals(booking.getCompanyId())) {
            throw new ServiceException("来源会议预约不存在或无权访问");
        }
        return booking;
    }

    private MeetingApplication requireSourceApplication(Long companyId, Long applicationId) {
        MeetingApplication application = applicationMapper.selectById(applicationId);
        if (application == null || !companyId.equals(application.getCompanyId())) {
            throw new ServiceException("来源会议申请不存在或无权访问");
        }
        return application;
    }

    private static boolean isArrangerOrApplicant(OperatorContext operator, MeetingArrangement arrangement,
                                                 MeetingBooking sourceBooking,
                                                 MeetingApplication sourceApplication) {
        Long operatorId = operator.getOperatorId();
        if (arrangement.getArrangedBy() != null && arrangement.getArrangedBy().equals(operatorId)) {
            return true;
        }
        if (sourceBooking != null && sourceBooking.getApplicantId() != null
                && sourceBooking.getApplicantId().equals(operatorId)) {
            return true;
        }
        return sourceApplication != null && sourceApplication.getOrganizerId() != null
                && sourceApplication.getOrganizerId().equals(operatorId);
    }

    private void resolveSource(Long companyId, String arrangementType, Long applicationId, Long bookingId) {
        if (MeetingBookingConstants.ARRANGEMENT_TYPE_APPLICATION.equals(arrangementType)) {
            if (applicationId == null) {
                throw new ServiceException("会议安排类型为 APPLICATION 时必须关联会议申请");
            }
            if (bookingId != null) {
                throw new ServiceException("会议安排类型为 APPLICATION 时不允许关联会议预约");
            }
            checkSourceApplication(requireSourceApplication(companyId, applicationId));
        } else if (MeetingBookingConstants.ARRANGEMENT_TYPE_BOOKING.equals(arrangementType)) {
            if (bookingId == null) {
                throw new ServiceException("会议安排类型为 BOOKING 时必须关联会议预约");
            }
            if (applicationId != null) {
                throw new ServiceException("会议安排类型为 BOOKING 时不允许关联会议申请");
            }
            checkSourceBooking(requireSourceBooking(companyId, bookingId));
        } else if (MeetingBookingConstants.ARRANGEMENT_TYPE_ADJUSTMENT.equals(arrangementType)) {
            if ((applicationId == null) == (bookingId == null)) {
                throw new ServiceException("会议安排类型为 ADJUSTMENT 时必须且仅能关联一个来源单据");
            }
            if (applicationId != null) {
                checkSourceApplication(requireSourceApplication(companyId, applicationId));
            } else {
                checkSourceBooking(requireSourceBooking(companyId, bookingId));
            }
        } else {
            throw new ServiceException("安排类型不正确：" + arrangementType);
        }
    }

    private static void checkSourceApplication(MeetingApplication application) {
        if (application.getStatus() == null
                || !MeetingBookingConstants.ARRANGEMENT_SOURCE_APPLICATION_STATUSES
                .contains(application.getStatus())) {
            throw new ServiceException("来源会议申请当前状态不允许安排：" + application.getStatus());
        }
    }

    private static void checkSourceBooking(MeetingBooking booking) {
        if (booking.getStatus() == null
                || !MeetingBookingConstants.ARRANGEMENT_SOURCE_BOOKING_STATUSES.contains(booking.getStatus())) {
            throw new ServiceException("来源会议预约当前状态不允许安排：" + booking.getStatus());
        }
    }

    private List<MeetingArrangementRoom> loadRooms(Long arrangementId) {
        List<MeetingArrangementRoom> rows = arrangementRoomMapper.selectList(
                Wrappers.<MeetingArrangementRoom>lambdaQuery()
                        .eq(MeetingArrangementRoom::getArrangementId, arrangementId)
                        .orderByAsc(MeetingArrangementRoom::getStartAt)
                        .orderByAsc(MeetingArrangementRoom::getId));
        return rows == null ? new ArrayList<>() : rows;
    }

    private static void requireStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException("会议安排当前状态不允许" + action + "：" + status);
        }
    }

    private static ArrangementFields normalizeFields(MeetingArrangementUpsertRequest request) {
        ArrangementFields fields = new ArrangementFields();
        fields.arrangementType = MeetingBookingSupport.normalizeRequired(request.getArrangementType(),
                MeetingBookingConstants.ARRANGEMENT_TYPES, "安排类型");
        fields.applicationId = MeetingBookingSupport.optionalId(request.getApplicationId(), "会议申请ID");
        fields.bookingId = MeetingBookingSupport.optionalId(request.getBookingId(), "会议预约ID");
        fields.remark = ValueFormats.trimToNull(request.getRemark(), MeetingBookingConstants.REMARK_MAX_LEN,
                "安排说明");
        return fields;
    }

    private static List<MeetingArrangementRoom> normalizeRooms(List<MeetingArrangementRoomRequest> requests) {
        List<MeetingArrangementRoom> list = new ArrayList<>();
        if (requests == null) {
            return list;
        }
        Set<String> seen = new HashSet<>();
        for (MeetingArrangementRoomRequest item : requests) {
            if (item == null) {
                throw new ServiceException("安排会议室明细不能为空");
            }
            MeetingArrangementRoom room = new MeetingArrangementRoom();
            room.setRoomId(ValueFormats.requireId(item.getRoomId(), "会议室ID"));
            room.setLayoutId(MeetingBookingSupport.optionalId(item.getLayoutId(), "布局ID"));
            MeetingBookingSupport.requireTimeRange(item.getStartAt(), item.getEndAt(),
                    "安排会议室使用开始时间", "安排会议室使用结束时间");
            room.setStartAt(item.getStartAt());
            room.setEndAt(item.getEndAt());
            String uniqueKey = room.getRoomId() + "|" + room.getStartAt();
            if (!seen.add(uniqueKey)) {
                throw new ServiceException("同一会议室内存在重复时段的安排明细");
            }
            list.add(room);
        }
        return list;
    }

    private static String fingerprintOf(String action, Long companyId, Long arrangementId,
                                        ArrangementFields fields, List<MeetingArrangementRoom> rooms) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingBookingSupport.str(companyId));
        parts.add(MeetingBookingSupport.str(arrangementId));
        parts.add(fields.arrangementType);
        parts.add(MeetingBookingSupport.str(fields.applicationId));
        parts.add(MeetingBookingSupport.str(fields.bookingId));
        parts.add(fields.remark);
        if (rooms != null) {
            for (MeetingArrangementRoom room : rooms) {
                parts.add(MeetingBookingSupport.str(room.getRoomId()));
                parts.add(MeetingBookingSupport.str(room.getLayoutId()));
                parts.add(MeetingBookingSupport.fp(room.getStartAt()));
                parts.add(MeetingBookingSupport.fp(room.getEndAt()));
            }
            parts.add("rooms:" + rooms.size());
        }
        return RequestFingerprint.of(parts);
    }

    private MeetingArrangementVO toVO(MeetingArrangement arrangement) {
        MeetingArrangementVO vo = new MeetingArrangementVO();
        vo.setId(ValueFormats.id(arrangement.getId()));
        vo.setCompanyId(ValueFormats.id(arrangement.getCompanyId()));
        vo.setArrangementNo(arrangement.getArrangementNo());
        vo.setApplicationId(ValueFormats.id(arrangement.getApplicationId()));
        vo.setBookingId(ValueFormats.id(arrangement.getBookingId()));
        vo.setArrangementType(arrangement.getArrangementType());
        vo.setArrangedBy(ValueFormats.id(arrangement.getArrangedBy()));
        vo.setArrangedAt(ValueFormats.dateTime(arrangement.getArrangedAt()));
        vo.setConfirmStatus(arrangement.getConfirmStatus());
        vo.setConfirmedBy(ValueFormats.id(arrangement.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(arrangement.getConfirmedAt()));
        vo.setRemark(arrangement.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(arrangement.getCreatedAt()));
        return vo;
    }

    private MeetingArrangementRoomVO toRoomVO(MeetingArrangementRoom room) {
        MeetingArrangementRoomVO vo = new MeetingArrangementRoomVO();
        vo.setId(ValueFormats.id(room.getId()));
        vo.setArrangementId(ValueFormats.id(room.getArrangementId()));
        vo.setRoomId(ValueFormats.id(room.getRoomId()));
        vo.setLayoutId(ValueFormats.id(room.getLayoutId()));
        vo.setStartAt(ValueFormats.dateTime(room.getStartAt()));
        vo.setEndAt(ValueFormats.dateTime(room.getEndAt()));
        vo.setCapacitySnapshot(room.getCapacitySnapshot());
        vo.setLocationSnapshot(ValueFormats.id(room.getLocationSnapshot()));
        vo.setRoomStatusSnapshot(room.getRoomStatusSnapshot());
        vo.setStatus(room.getStatus());
        vo.setCreatedAt(ValueFormats.dateTime(room.getCreatedAt()));
        return vo;
    }

    private static final class ArrangementFields {
        private String arrangementType;
        private Long applicationId;
        private Long bookingId;
        private String remark;
    }
}
