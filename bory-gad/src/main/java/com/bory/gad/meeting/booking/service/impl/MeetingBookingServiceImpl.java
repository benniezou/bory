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
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.domain.MeetingBookingRoom;
import com.bory.gad.meeting.booking.dto.MeetingBookingActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingBookingQuery;
import com.bory.gad.meeting.booking.dto.MeetingBookingReviewRequest;
import com.bory.gad.meeting.booking.dto.MeetingBookingRoomRequest;
import com.bory.gad.meeting.booking.dto.MeetingBookingUpsertRequest;
import com.bory.gad.meeting.booking.mapper.MeetingBookingMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingRoomMapper;
import com.bory.gad.meeting.booking.service.IMeetingBookingService;
import com.bory.gad.meeting.booking.vo.MeetingBookingRoomVO;
import com.bory.gad.meeting.booking.vo.MeetingBookingVO;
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
 * GAD-04 会议预约编排（gad_meeting_booking / gad_meeting_booking_room）。
 *
 * <p>预约单号由统一编码服务 {@code BusinessNumberGenerator.next("GAD_MEETING_BOOKING", null)} 发放，
 * 拒绝手工指定；仅 DRAFT 可编辑；提交与审核通过的事务内重跑会议室可预约性与时间冲突检查，
 * 并将冲突检查结果落 booking_room.conflict_snapshot。
 */
@Service
public class MeetingBookingServiceImpl implements IMeetingBookingService {

    private static final String BIZ = MeetingBookingTxService.BIZ;

    private final MeetingBookingTxService txService;

    private final MeetingBookingMapper bookingMapper;

    private final MeetingBookingRoomMapper bookingRoomMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingBookingServiceImpl(MeetingBookingTxService txService,
                                     MeetingBookingMapper bookingMapper,
                                     MeetingBookingRoomMapper bookingRoomMapper,
                                     BusinessNumberGenerator numberGenerator,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.bookingMapper = bookingMapper;
        this.bookingRoomMapper = bookingRoomMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingBookingVO> page(MeetingBookingQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingBookingSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingBooking> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingBooking>lambdaQuery()
                .eq(MeetingBooking::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getBookingType()), MeetingBooking::getBookingType,
                        MeetingBookingSupport.normalizeOptional(query.getBookingType(),
                                MeetingBookingConstants.BOOKING_TYPES, "预约类型", null))
                .eq(StringUtils.hasText(query.getStatus()), MeetingBooking::getStatus,
                        MeetingBookingSupport.normalizeOptional(query.getStatus(),
                                MeetingBookingConstants.BOOKING_STATUSES, "预约状态", null))
                .eq(StringUtils.hasText(query.getMeetingMode()), MeetingBooking::getMeetingMode,
                        MeetingBookingSupport.normalizeOptional(query.getMeetingMode(),
                                MeetingBookingConstants.MEETING_MODES, "会议方式", null))
                .eq(query.getApplicantId() != null, MeetingBooking::getApplicantId,
                        MeetingBookingSupport.optionalId(query.getApplicantId(), "申请人ID"))
                .orderByDesc(MeetingBooking::getCreatedAt)
                .orderByDesc(MeetingBooking::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingBooking::getBookingNo, kw)
                    .or().like(MeetingBooking::getMeetingSubject, kw));
        }
        IPage<MeetingBooking> source = bookingMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingBookingVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingBookingVO detail(Long companyId, Long id) {
        MeetingBooking booking = requireAccessible(companyId, id);
        MeetingBookingVO vo = toVO(booking);
        List<MeetingBookingRoomVO> rooms = loadRooms(booking.getId()).stream()
                .map(this::toRoomVO).collect(Collectors.toList());
        vo.setRooms(rooms);
        return vo;
    }

    // ------------------------------------------------------------ 新建 / 编辑

    @Override
    public String create(MeetingBookingUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingBookingSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        MeetingBookingSupport.rejectManualNumber(request.getBookingNo(), "预约单号");
        BookingFields fields = normalizeBookingFields(request);
        List<MeetingBookingRoom> rooms = normalizeRooms(request.getRooms(), fields.startAt, fields.endAt);
        if (rooms.isEmpty()) {
            throw new ServiceException("预约会议室明细不能为空");
        }
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingBookingConstants.ACTION_CREATE, companyId, null, fields, rooms);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String bookingNo = numberGenerator.next(MeetingBookingConstants.NUMBER_BOOKING, null);
        if (!StringUtils.hasText(bookingNo)) {
            throw new ServiceException("会议预约编号生成失败");
        }
        MeetingBooking booking = new MeetingBooking();
        booking.setCompanyId(companyId);
        booking.setBookingNo(bookingNo.trim());
        booking.setBookingType(fields.bookingType);
        booking.setApplicantId(operator.getOperatorId());
        booking.setApplicantDeptId(fields.applicantDeptId);
        booking.setMeetingSubject(fields.meetingSubject);
        booking.setMeetingType(fields.meetingType);
        booking.setMeetingMode(fields.meetingMode);
        booking.setExpectedAttendeeCount(fields.expectedAttendeeCount);
        booking.setStartAt(fields.startAt);
        booking.setEndAt(fields.endAt);
        booking.setRecurrenceType(fields.recurrenceType);
        booking.setRecurrenceConfig(fields.recurrenceConfig);
        booking.setStatus(MeetingBookingConstants.BOOKING_STATUS_DRAFT);
        return String.valueOf(txService.create(booking, rooms, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingBookingUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingBookingSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long bookingId = ValueFormats.requireId(id, "会议预约ID");
        MeetingBookingSupport.rejectManualNumber(request.getBookingNo(), "预约单号");
        BookingFields fields = normalizeBookingFields(request);
        List<MeetingBookingRoom> newRooms = request.getRooms() == null ? null
                : normalizeRooms(request.getRooms(), fields.startAt, fields.endAt);
        if (newRooms != null && newRooms.isEmpty()) {
            throw new ServiceException("预约会议室明细不能为空");
        }
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingBookingConstants.ACTION_UPDATE, companyId, bookingId,
                fields, newRooms);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingBooking current = requireAccessible(companyId, bookingId);
        requireStatus(current.getStatus(), MeetingBookingConstants.BOOKING_EDITABLE_STATUSES, "编辑");
        List<MeetingBookingRoom> existingRooms = loadRooms(bookingId);
        MeetingBooking patch = new MeetingBooking();
        patch.setBookingType(fields.bookingType);
        patch.setApplicantDeptId(fields.applicantDeptId);
        patch.setMeetingSubject(fields.meetingSubject);
        patch.setMeetingType(fields.meetingType);
        patch.setMeetingMode(fields.meetingMode);
        patch.setExpectedAttendeeCount(fields.expectedAttendeeCount);
        patch.setStartAt(fields.startAt);
        patch.setEndAt(fields.endAt);
        patch.setRecurrenceType(fields.recurrenceType);
        patch.setRecurrenceConfig(fields.recurrenceConfig);
        txService.update(current, patch, existingRooms, newRooms, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "会议预约ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                MeetingBookingConstants.ACTION_SUBMIT, MeetingBookingSupport.str(resolvedCompanyId),
                MeetingBookingSupport.str(bookingId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingBooking current = requireAccessible(resolvedCompanyId, bookingId);
        requireStatus(current.getStatus(), MeetingBookingConstants.BOOKING_SUBMITTABLE_STATUSES, "提交");
        List<MeetingBookingRoom> rooms = loadRooms(bookingId);
        if (rooms.isEmpty()) {
            throw new ServiceException("预约会议室明细不能为空");
        }
        txService.submit(current, rooms, operator, key, fingerprint);
    }

    @Override
    public void review(Long companyId, Long id, MeetingBookingReviewRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("审核请求不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "会议预约ID");
        String reviewResult = MeetingBookingSupport.normalizeRequired(request.getReviewResult(),
                MeetingBookingConstants.REVIEW_RESULTS, "审核结果");
        String reviewComment = ValueFormats.trimToNull(request.getReviewComment(),
                MeetingBookingConstants.REVIEW_COMMENT_MAX_LEN, "审核意见");
        Long attachmentRelationId = MeetingBookingSupport.optionalId(request.getAttachmentRelationId(),
                "审核附件关系ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                MeetingBookingConstants.ACTION_REVIEW, MeetingBookingSupport.str(resolvedCompanyId),
                MeetingBookingSupport.str(bookingId), reviewResult, reviewComment,
                MeetingBookingSupport.str(attachmentRelationId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingBooking current = requireAccessible(resolvedCompanyId, bookingId);
        requireStatus(current.getStatus(), MeetingBookingConstants.BOOKING_REVIEWABLE_STATUSES, "审核");
        if (current.getApplicantId() != null
                && current.getApplicantId().equals(operator.getOperatorId())) {
            throw new ServiceException("审核人不得为预约申请人");
        }
        List<MeetingBookingRoom> rooms = loadRooms(bookingId);
        txService.review(current, rooms, reviewResult, reviewComment, attachmentRelationId,
                operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, MeetingBookingActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "会议预约ID");
        String reason = ValueFormats.requireText(
                MeetingBookingSupport.firstNonBlank(request.getReason(), request.getChangeReason()),
                "取消原因", MeetingBookingConstants.CANCEL_REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                MeetingBookingConstants.ACTION_CANCEL, MeetingBookingSupport.str(resolvedCompanyId),
                MeetingBookingSupport.str(bookingId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingBooking current = requireAccessible(resolvedCompanyId, bookingId);
        requireStatus(current.getStatus(), MeetingBookingConstants.BOOKING_CANCELLABLE_STATUSES, "取消");
        List<MeetingBookingRoom> rooms = loadRooms(bookingId);
        txService.cancel(current, rooms, reason, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyId, Long id, MeetingBookingActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "会议预约ID");
        String rawReason = request == null ? null
                : MeetingBookingSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = rawReason == null ? MeetingBookingConstants.DEFAULT_BOOKING_COMPLETE_REASON
                : ValueFormats.trimToNull(rawReason, MeetingBookingConstants.REASON_MAX_LEN, "完成说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                MeetingBookingConstants.ACTION_COMPLETE, MeetingBookingSupport.str(resolvedCompanyId),
                MeetingBookingSupport.str(bookingId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingBooking current = requireAccessible(resolvedCompanyId, bookingId);
        requireStatus(current.getStatus(), MeetingBookingConstants.BOOKING_COMPLETABLE_STATUSES, "完成");
        txService.complete(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private MeetingBooking requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        Long bookingId = ValueFormats.requireId(id, "会议预约ID");
        MeetingBooking booking = bookingMapper.selectById(bookingId);
        if (booking == null || !resolvedCompanyId.equals(booking.getCompanyId())) {
            throw new ServiceException("会议预约不存在或无权访问");
        }
        return booking;
    }

    private List<MeetingBookingRoom> loadRooms(Long bookingId) {
        List<MeetingBookingRoom> rows = bookingRoomMapper.selectList(
                Wrappers.<MeetingBookingRoom>lambdaQuery()
                        .eq(MeetingBookingRoom::getBookingId, bookingId)
                        .orderByAsc(MeetingBookingRoom::getStartAt)
                        .orderByAsc(MeetingBookingRoom::getId));
        return rows == null ? new ArrayList<>() : rows;
    }

    private static void requireStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException("会议预约当前状态不允许" + action + "：" + status);
        }
    }

    private static BookingFields normalizeBookingFields(MeetingBookingUpsertRequest request) {
        BookingFields fields = new BookingFields();
        fields.bookingType = MeetingBookingSupport.normalizeRequired(request.getBookingType(),
                MeetingBookingConstants.BOOKING_TYPES, "预约类型");
        fields.applicantDeptId = MeetingBookingSupport.optionalId(request.getApplicantDeptId(), "申请部门ID");
        fields.meetingSubject = ValueFormats.requireText(request.getMeetingSubject(), "会议主题",
                MeetingBookingConstants.SUBJECT_MAX_LEN);
        fields.meetingType = MeetingBookingSupport.normalizeOptional(request.getMeetingType(),
                MeetingBookingConstants.MEETING_TYPES, "会议类型", null);
        fields.meetingMode = MeetingBookingSupport.normalizeOptional(request.getMeetingMode(),
                MeetingBookingConstants.MEETING_MODES, "会议方式",
                MeetingBookingConstants.DEFAULT_MEETING_MODE);
        fields.expectedAttendeeCount = MeetingBookingSupport.optionalPositive(request.getExpectedAttendeeCount(),
                "预计参会人数");
        MeetingBookingSupport.requireTimeRange(request.getStartAt(), request.getEndAt(),
                "预约开始时间", "预约结束时间");
        fields.startAt = request.getStartAt();
        fields.endAt = request.getEndAt();
        fields.recurrenceType = MeetingBookingSupport.normalizeOptional(request.getRecurrenceType(),
                MeetingBookingConstants.RECURRENCE_TYPES, "重复类型",
                MeetingBookingConstants.DEFAULT_RECURRENCE_TYPE);
        if (MeetingBookingConstants.DEFAULT_RECURRENCE_TYPE.equals(fields.recurrenceType)) {
            fields.recurrenceConfig = MeetingBookingSupport.normalizeJsonOrNull(request.getRecurrenceConfig(),
                    "重复规则配置");
        } else {
            fields.recurrenceConfig = MeetingBookingSupport.requireJson(request.getRecurrenceConfig(),
                    "重复规则配置");
        }
        return fields;
    }

    private static List<MeetingBookingRoom> normalizeRooms(List<MeetingBookingRoomRequest> requests,
                                                           LocalDateTime bookingStart, LocalDateTime bookingEnd) {
        List<MeetingBookingRoom> list = new ArrayList<>();
        if (requests == null) {
            return list;
        }
        Set<String> seen = new HashSet<>();
        for (MeetingBookingRoomRequest item : requests) {
            if (item == null) {
                throw new ServiceException("预约会议室明细不能为空");
            }
            MeetingBookingRoom room = new MeetingBookingRoom();
            room.setRoomId(ValueFormats.requireId(item.getRoomId(), "会议室ID"));
            room.setLayoutId(MeetingBookingSupport.optionalId(item.getLayoutId(), "布局ID"));
            room.setExpectedCapacity(MeetingBookingSupport.optionalPositive(item.getExpectedCapacity(),
                    "会议室预计容量"));
            LocalDateTime start = item.getStartAt() == null ? bookingStart : item.getStartAt();
            LocalDateTime end = item.getEndAt() == null ? bookingEnd : item.getEndAt();
            if (!start.isBefore(end)) {
                throw new ServiceException("会议室使用开始时间必须早于结束时间");
            }
            if (start.isBefore(bookingStart) || end.isAfter(bookingEnd)) {
                throw new ServiceException("会议室使用时间必须在会议预约时间范围内");
            }
            room.setStartAt(start);
            room.setEndAt(end);
            String uniqueKey = room.getRoomId() + "|" + start;
            if (!seen.add(uniqueKey)) {
                throw new ServiceException("同一会议室内存在重复时段的预约明细");
            }
            list.add(room);
        }
        return list;
    }

    private static String fingerprintOf(String action, Long companyId, Long bookingId,
                                        BookingFields fields, List<MeetingBookingRoom> rooms) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingBookingSupport.str(companyId));
        parts.add(MeetingBookingSupport.str(bookingId));
        parts.add(fields.bookingType);
        parts.add(MeetingBookingSupport.str(fields.applicantDeptId));
        parts.add(fields.meetingSubject);
        parts.add(fields.meetingType);
        parts.add(fields.meetingMode);
        parts.add(MeetingBookingSupport.str(fields.expectedAttendeeCount));
        parts.add(MeetingBookingSupport.fp(fields.startAt));
        parts.add(MeetingBookingSupport.fp(fields.endAt));
        parts.add(fields.recurrenceType);
        parts.add(fields.recurrenceConfig);
        if (rooms == null) {
            parts.add("rooms:unchanged");
        } else {
            for (MeetingBookingRoom room : rooms) {
                parts.add(MeetingBookingSupport.str(room.getRoomId()));
                parts.add(MeetingBookingSupport.str(room.getLayoutId()));
                parts.add(MeetingBookingSupport.str(room.getExpectedCapacity()));
                parts.add(MeetingBookingSupport.fp(room.getStartAt()));
                parts.add(MeetingBookingSupport.fp(room.getEndAt()));
            }
            parts.add("rooms:" + rooms.size());
        }
        return RequestFingerprint.of(parts);
    }

    private MeetingBookingVO toVO(MeetingBooking booking) {
        MeetingBookingVO vo = new MeetingBookingVO();
        vo.setId(ValueFormats.id(booking.getId()));
        vo.setCompanyId(ValueFormats.id(booking.getCompanyId()));
        vo.setBookingNo(booking.getBookingNo());
        vo.setBookingType(booking.getBookingType());
        vo.setApplicantId(ValueFormats.id(booking.getApplicantId()));
        vo.setApplicantDeptId(ValueFormats.id(booking.getApplicantDeptId()));
        vo.setMeetingSubject(booking.getMeetingSubject());
        vo.setMeetingType(booking.getMeetingType());
        vo.setMeetingMode(booking.getMeetingMode());
        vo.setExpectedAttendeeCount(booking.getExpectedAttendeeCount());
        vo.setStartAt(ValueFormats.dateTime(booking.getStartAt()));
        vo.setEndAt(ValueFormats.dateTime(booking.getEndAt()));
        vo.setRecurrenceType(booking.getRecurrenceType());
        vo.setRecurrenceConfig(booking.getRecurrenceConfig());
        vo.setStatus(booking.getStatus());
        vo.setSubmittedAt(ValueFormats.dateTime(booking.getSubmittedAt()));
        vo.setReviewerId(ValueFormats.id(booking.getReviewerId()));
        vo.setReviewedAt(ValueFormats.dateTime(booking.getReviewedAt()));
        vo.setReviewResult(booking.getReviewResult());
        vo.setReviewComment(booking.getReviewComment());
        vo.setConfirmedAt(ValueFormats.dateTime(booking.getConfirmedAt()));
        vo.setCancelReason(booking.getCancelReason());
        vo.setCreatedAt(ValueFormats.dateTime(booking.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(booking.getUpdatedAt()));
        return vo;
    }

    private MeetingBookingRoomVO toRoomVO(MeetingBookingRoom room) {
        MeetingBookingRoomVO vo = new MeetingBookingRoomVO();
        vo.setId(ValueFormats.id(room.getId()));
        vo.setBookingId(ValueFormats.id(room.getBookingId()));
        vo.setRoomId(ValueFormats.id(room.getRoomId()));
        vo.setLayoutId(ValueFormats.id(room.getLayoutId()));
        vo.setExpectedCapacity(room.getExpectedCapacity());
        vo.setStartAt(ValueFormats.dateTime(room.getStartAt()));
        vo.setEndAt(ValueFormats.dateTime(room.getEndAt()));
        vo.setStatus(room.getStatus());
        vo.setConflictSnapshot(room.getConflictSnapshot());
        vo.setCreatedAt(ValueFormats.dateTime(room.getCreatedAt()));
        return vo;
    }

    private static final class BookingFields {
        private String bookingType;
        private Long applicantDeptId;
        private String meetingSubject;
        private String meetingType;
        private String meetingMode;
        private Integer expectedAttendeeCount;
        private LocalDateTime startAt;
        private LocalDateTime endAt;
        private String recurrenceType;
        private String recurrenceConfig;
    }
}
