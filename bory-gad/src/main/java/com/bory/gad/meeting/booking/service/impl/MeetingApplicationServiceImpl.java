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
import com.bory.gad.meeting.booking.domain.MeetingApplicationRoom;
import com.bory.gad.meeting.booking.dto.MeetingApplicationActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingApplicationQuery;
import com.bory.gad.meeting.booking.dto.MeetingApplicationReviewRequest;
import com.bory.gad.meeting.booking.dto.MeetingApplicationRoomRequest;
import com.bory.gad.meeting.booking.dto.MeetingApplicationUpsertRequest;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationMapper;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationRoomMapper;
import com.bory.gad.meeting.booking.service.IMeetingApplicationService;
import com.bory.gad.meeting.booking.vo.MeetingApplicationRoomVO;
import com.bory.gad.meeting.booking.vo.MeetingApplicationVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * GAD-04 会议申请编排（gad_meeting_application / gad_meeting_application_room）。
 *
 * <p>申请单号由 {@code BusinessNumberGenerator.next("GAD_MEETING_APPLICATION", null)} 发放并拒绝手工指定；
 * DRAFT/RETURNED 可编辑（会议室需求整单替换），审核人不得为发起人；APPROVED 可由显式安排动作
 * 或关联会议安排确认流转至 ARRANGED。
 */
@Service
public class MeetingApplicationServiceImpl implements IMeetingApplicationService {

    private static final String BIZ = MeetingApplicationTxService.BIZ;

    private final MeetingApplicationTxService txService;

    private final MeetingApplicationMapper applicationMapper;

    private final MeetingApplicationRoomMapper applicationRoomMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingApplicationServiceImpl(MeetingApplicationTxService txService,
                                         MeetingApplicationMapper applicationMapper,
                                         MeetingApplicationRoomMapper applicationRoomMapper,
                                         BusinessNumberGenerator numberGenerator,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.applicationMapper = applicationMapper;
        this.applicationRoomMapper = applicationRoomMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingApplicationVO> page(MeetingApplicationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingBookingSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingApplication> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingApplication>lambdaQuery()
                .eq(MeetingApplication::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getMeetingType()), MeetingApplication::getMeetingType,
                        MeetingBookingSupport.normalizeOptional(query.getMeetingType(),
                                MeetingBookingConstants.MEETING_TYPES, "会议类型", null))
                .eq(StringUtils.hasText(query.getMeetingMode()), MeetingApplication::getMeetingMode,
                        MeetingBookingSupport.normalizeOptional(query.getMeetingMode(),
                                MeetingBookingConstants.MEETING_MODES, "会议方式", null))
                .eq(StringUtils.hasText(query.getStatus()), MeetingApplication::getStatus,
                        MeetingBookingSupport.normalizeOptional(query.getStatus(),
                                MeetingBookingConstants.APPLICATION_STATUSES, "申请状态", null))
                .eq(query.getOrganizerId() != null, MeetingApplication::getOrganizerId,
                        MeetingBookingSupport.optionalId(query.getOrganizerId(), "发起人ID"))
                .orderByDesc(MeetingApplication::getCreatedAt)
                .orderByDesc(MeetingApplication::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingApplication::getApplicationNo, kw)
                    .or().like(MeetingApplication::getMeetingSubject, kw));
        }
        IPage<MeetingApplication> source = applicationMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingApplicationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingApplicationVO detail(Long companyId, Long id) {
        MeetingApplication application = requireAccessible(companyId, id);
        MeetingApplicationVO vo = toVO(application);
        vo.setRooms(loadRooms(application.getId()).stream().map(this::toRoomVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 新建 / 编辑

    @Override
    public String create(MeetingApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingBookingSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        MeetingBookingSupport.rejectManualNumber(request.getApplicationNo(), "申请单号");
        ApplicationFields fields = normalizeFields(request);
        List<MeetingApplicationRoom> rooms = normalizeRooms(request.getRooms(),
                fields.expectedStartAt, fields.expectedEndAt);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingBookingConstants.ACTION_CREATE, companyId, null, fields, rooms);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String applicationNo = numberGenerator.next(MeetingBookingConstants.NUMBER_APPLICATION, null);
        if (!StringUtils.hasText(applicationNo)) {
            throw new ServiceException("会议申请编号生成失败");
        }
        MeetingApplication application = new MeetingApplication();
        application.setCompanyId(companyId);
        application.setApplicationNo(applicationNo.trim());
        application.setMeetingSubject(fields.meetingSubject);
        application.setMeetingType(fields.meetingType);
        application.setMeetingMode(fields.meetingMode);
        application.setOrganizerId(operator.getOperatorId());
        application.setOrganizerDeptId(fields.organizerDeptId);
        application.setExpectedStartAt(fields.expectedStartAt);
        application.setExpectedEndAt(fields.expectedEndAt);
        application.setExpectedAttendeeCount(fields.expectedAttendeeCount);
        application.setMeetingPurpose(fields.meetingPurpose);
        application.setAgenda(fields.agenda);
        application.setOnlinePlatform(fields.onlinePlatform);
        application.setOnlineMeetingUrl(fields.onlineMeetingUrl);
        application.setStatus(MeetingBookingConstants.APPLICATION_STATUS_DRAFT);
        return String.valueOf(txService.create(application, rooms, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingBookingSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long applicationId = ValueFormats.requireId(id, "会议申请ID");
        MeetingBookingSupport.rejectManualNumber(request.getApplicationNo(), "申请单号");
        ApplicationFields fields = normalizeFields(request);
        List<MeetingApplicationRoom> rooms = normalizeRooms(request.getRooms(),
                fields.expectedStartAt, fields.expectedEndAt);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingBookingConstants.ACTION_UPDATE, companyId, applicationId,
                fields, rooms);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingApplication current = requireAccessible(companyId, applicationId);
        requireStatus(current.getStatus(), MeetingBookingConstants.APPLICATION_EDITABLE_STATUSES, "编辑");
        MeetingApplication patch = new MeetingApplication();
        patch.setMeetingSubject(fields.meetingSubject);
        patch.setMeetingType(fields.meetingType);
        patch.setMeetingMode(fields.meetingMode);
        patch.setOrganizerDeptId(fields.organizerDeptId);
        patch.setExpectedStartAt(fields.expectedStartAt);
        patch.setExpectedEndAt(fields.expectedEndAt);
        patch.setExpectedAttendeeCount(fields.expectedAttendeeCount);
        patch.setMeetingPurpose(fields.meetingPurpose);
        patch.setAgenda(fields.agenda);
        patch.setOnlinePlatform(fields.onlinePlatform);
        patch.setOnlineMeetingUrl(fields.onlineMeetingUrl);
        txService.update(current, patch, rooms, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "会议申请ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                MeetingBookingConstants.ACTION_SUBMIT, MeetingBookingSupport.str(resolvedCompanyId),
                MeetingBookingSupport.str(applicationId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingApplication current = requireAccessible(resolvedCompanyId, applicationId);
        requireStatus(current.getStatus(), MeetingBookingConstants.APPLICATION_SUBMITTABLE_STATUSES, "提交");
        txService.submit(current, operator, key, fingerprint);
    }

    @Override
    public void review(Long companyId, Long id, MeetingApplicationReviewRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("审核请求不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "会议申请ID");
        String reviewResult = MeetingBookingSupport.normalizeRequired(request.getReviewResult(),
                MeetingBookingConstants.REVIEW_RESULTS, "审核结果");
        String reviewComment = ValueFormats.trimToNull(request.getReviewComment(),
                MeetingBookingConstants.REVIEW_COMMENT_MAX_LEN, "审核意见");
        Long attachmentRelationId = MeetingBookingSupport.optionalId(request.getAttachmentRelationId(),
                "审核附件关系ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                MeetingBookingConstants.ACTION_REVIEW, MeetingBookingSupport.str(resolvedCompanyId),
                MeetingBookingSupport.str(applicationId), reviewResult, reviewComment,
                MeetingBookingSupport.str(attachmentRelationId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingApplication current = requireAccessible(resolvedCompanyId, applicationId);
        requireStatus(current.getStatus(), MeetingBookingConstants.APPLICATION_REVIEWABLE_STATUSES, "审核");
        if (current.getOrganizerId() != null
                && current.getOrganizerId().equals(operator.getOperatorId())) {
            throw new ServiceException("审核人不得为会议申请发起人");
        }
        txService.review(current, reviewResult, reviewComment, attachmentRelationId,
                operator, key, fingerprint);
    }

    @Override
    public void arrange(Long companyId, Long id, MeetingApplicationActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "会议申请ID");
        String rawReason = request == null ? null : MeetingBookingSupport.firstNonBlank(
                request.getReason(), request.getChangeReason(), request.getRemark());
        String reason = rawReason == null ? MeetingBookingConstants.DEFAULT_APPLICATION_ARRANGE_REASON
                : ValueFormats.trimToNull(rawReason, MeetingBookingConstants.REASON_MAX_LEN, "安排说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                MeetingBookingConstants.ACTION_ARRANGE, MeetingBookingSupport.str(resolvedCompanyId),
                MeetingBookingSupport.str(applicationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingApplication current = requireAccessible(resolvedCompanyId, applicationId);
        requireStatus(current.getStatus(), MeetingBookingConstants.APPLICATION_ARRANGEABLE_STATUSES, "安排");
        txService.arrange(current, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, MeetingApplicationActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "会议申请ID");
        String rawReason = request == null ? null : MeetingBookingSupport.firstNonBlank(
                request.getReason(), request.getChangeReason(), request.getRemark());
        String reason = rawReason == null ? MeetingBookingConstants.DEFAULT_APPLICATION_CANCEL_REASON
                : ValueFormats.trimToNull(rawReason, MeetingBookingConstants.REASON_MAX_LEN, "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                MeetingBookingConstants.ACTION_CANCEL, MeetingBookingSupport.str(resolvedCompanyId),
                MeetingBookingSupport.str(applicationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingApplication current = requireAccessible(resolvedCompanyId, applicationId);
        requireStatus(current.getStatus(), MeetingBookingConstants.APPLICATION_CANCELLABLE_STATUSES, "取消");
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private MeetingApplication requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingBookingSupport.requireCompany(companyId);
        Long applicationId = ValueFormats.requireId(id, "会议申请ID");
        MeetingApplication application = applicationMapper.selectById(applicationId);
        if (application == null || !resolvedCompanyId.equals(application.getCompanyId())) {
            throw new ServiceException("会议申请不存在或无权访问");
        }
        return application;
    }

    private List<MeetingApplicationRoom> loadRooms(Long applicationId) {
        List<MeetingApplicationRoom> rows = applicationRoomMapper.selectList(
                Wrappers.<MeetingApplicationRoom>lambdaQuery()
                        .eq(MeetingApplicationRoom::getApplicationId, applicationId)
                        .orderByAsc(MeetingApplicationRoom::getStartAt)
                        .orderByAsc(MeetingApplicationRoom::getId));
        return rows == null ? new ArrayList<>() : rows;
    }

    private static void requireStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException("会议申请当前状态不允许" + action + "：" + status);
        }
    }

    private static ApplicationFields normalizeFields(MeetingApplicationUpsertRequest request) {
        ApplicationFields fields = new ApplicationFields();
        fields.meetingSubject = ValueFormats.requireText(request.getMeetingSubject(), "会议主题",
                MeetingBookingConstants.SUBJECT_MAX_LEN);
        fields.meetingType = MeetingBookingSupport.normalizeRequired(request.getMeetingType(),
                MeetingBookingConstants.MEETING_TYPES, "会议类型");
        fields.meetingMode = MeetingBookingSupport.normalizeOptional(request.getMeetingMode(),
                MeetingBookingConstants.MEETING_MODES, "会议方式",
                MeetingBookingConstants.DEFAULT_MEETING_MODE);
        fields.organizerDeptId = MeetingBookingSupport.optionalId(request.getOrganizerDeptId(), "发起部门ID");
        MeetingBookingSupport.requireTimeRange(request.getExpectedStartAt(), request.getExpectedEndAt(),
                "预计开始时间", "预计结束时间");
        fields.expectedStartAt = request.getExpectedStartAt();
        fields.expectedEndAt = request.getExpectedEndAt();
        fields.expectedAttendeeCount = MeetingBookingSupport.optionalPositive(request.getExpectedAttendeeCount(),
                "预计参会人数");
        fields.meetingPurpose = ValueFormats.trimToNull(request.getMeetingPurpose(),
                MeetingBookingConstants.PURPOSE_MAX_LEN, "会议目的");
        fields.agenda = MeetingBookingSupport.normalizeJsonOrNull(request.getAgenda(), "会议议程");
        fields.onlinePlatform = ValueFormats.trimToNull(request.getOnlinePlatform(),
                MeetingBookingConstants.ONLINE_PLATFORM_MAX_LEN, "线上平台");
        fields.onlineMeetingUrl = ValueFormats.trimToNull(request.getOnlineMeetingUrl(),
                MeetingBookingConstants.ONLINE_URL_MAX_LEN, "线上会议链接");
        return fields;
    }

    private static List<MeetingApplicationRoom> normalizeRooms(List<MeetingApplicationRoomRequest> requests,
                                                               LocalDateTime expectedStart,
                                                               LocalDateTime expectedEnd) {
        List<MeetingApplicationRoom> list = new ArrayList<>();
        if (requests == null) {
            return list;
        }
        for (MeetingApplicationRoomRequest item : requests) {
            if (item == null) {
                throw new ServiceException("会议室需求明细不能为空");
            }
            MeetingApplicationRoom room = new MeetingApplicationRoom();
            room.setRoomId(MeetingBookingSupport.optionalId(item.getRoomId(), "会议室ID"));
            room.setLocationId(MeetingBookingSupport.optionalId(item.getLocationId(), "地点ID"));
            room.setRequiredCapacity(MeetingBookingSupport.optionalPositive(item.getRequiredCapacity(),
                    "所需容量"));
            room.setRequiredLayout(MeetingBookingSupport.normalizeOptional(item.getRequiredLayout(),
                    MeetingBookingConstants.LAYOUT_TYPES, "期望布局", null));
            room.setRequiredEquipment(MeetingBookingSupport.normalizeJsonOrNull(item.getRequiredEquipment(),
                    "所需设备"));
            LocalDateTime start = item.getStartAt() == null ? expectedStart : item.getStartAt();
            LocalDateTime end = item.getEndAt() == null ? expectedEnd : item.getEndAt();
            if (!start.isBefore(end)) {
                throw new ServiceException("会议室需求开始时间必须早于结束时间");
            }
            if (start.isBefore(expectedStart) || end.isAfter(expectedEnd)) {
                throw new ServiceException("会议室需求时间必须在会议预计时间范围内");
            }
            room.setStartAt(start);
            room.setEndAt(end);
            room.setRemark(ValueFormats.trimToNull(item.getRemark(),
                    MeetingBookingConstants.APPLICATION_ROOM_REMARK_MAX_LEN, "会议室需求备注"));
            list.add(room);
        }
        return list;
    }

    private static String fingerprintOf(String action, Long companyId, Long applicationId,
                                        ApplicationFields fields, List<MeetingApplicationRoom> rooms) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingBookingSupport.str(companyId));
        parts.add(MeetingBookingSupport.str(applicationId));
        parts.add(fields.meetingSubject);
        parts.add(fields.meetingType);
        parts.add(fields.meetingMode);
        parts.add(MeetingBookingSupport.str(fields.organizerDeptId));
        parts.add(MeetingBookingSupport.fp(fields.expectedStartAt));
        parts.add(MeetingBookingSupport.fp(fields.expectedEndAt));
        parts.add(MeetingBookingSupport.str(fields.expectedAttendeeCount));
        parts.add(fields.meetingPurpose);
        parts.add(fields.agenda);
        parts.add(fields.onlinePlatform);
        parts.add(fields.onlineMeetingUrl);
        if (rooms != null) {
            for (MeetingApplicationRoom room : rooms) {
                parts.add(MeetingBookingSupport.str(room.getRoomId()));
                parts.add(MeetingBookingSupport.str(room.getLocationId()));
                parts.add(MeetingBookingSupport.str(room.getRequiredCapacity()));
                parts.add(room.getRequiredLayout());
                parts.add(room.getRequiredEquipment());
                parts.add(MeetingBookingSupport.fp(room.getStartAt()));
                parts.add(MeetingBookingSupport.fp(room.getEndAt()));
                parts.add(room.getRemark());
            }
            parts.add("rooms:" + rooms.size());
        }
        return RequestFingerprint.of(parts);
    }

    private MeetingApplicationVO toVO(MeetingApplication application) {
        MeetingApplicationVO vo = new MeetingApplicationVO();
        vo.setId(ValueFormats.id(application.getId()));
        vo.setCompanyId(ValueFormats.id(application.getCompanyId()));
        vo.setApplicationNo(application.getApplicationNo());
        vo.setMeetingSubject(application.getMeetingSubject());
        vo.setMeetingType(application.getMeetingType());
        vo.setMeetingMode(application.getMeetingMode());
        vo.setOrganizerId(ValueFormats.id(application.getOrganizerId()));
        vo.setOrganizerDeptId(ValueFormats.id(application.getOrganizerDeptId()));
        vo.setExpectedStartAt(ValueFormats.dateTime(application.getExpectedStartAt()));
        vo.setExpectedEndAt(ValueFormats.dateTime(application.getExpectedEndAt()));
        vo.setExpectedAttendeeCount(application.getExpectedAttendeeCount());
        vo.setMeetingPurpose(application.getMeetingPurpose());
        vo.setAgenda(application.getAgenda());
        vo.setOnlinePlatform(application.getOnlinePlatform());
        vo.setOnlineMeetingUrl(application.getOnlineMeetingUrl());
        vo.setStatus(application.getStatus());
        vo.setSubmittedAt(ValueFormats.dateTime(application.getSubmittedAt()));
        vo.setReviewerId(ValueFormats.id(application.getReviewerId()));
        vo.setReviewedAt(ValueFormats.dateTime(application.getReviewedAt()));
        vo.setReviewResult(application.getReviewResult());
        vo.setReviewComment(application.getReviewComment());
        vo.setCreatedAt(ValueFormats.dateTime(application.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(application.getUpdatedAt()));
        return vo;
    }

    private MeetingApplicationRoomVO toRoomVO(MeetingApplicationRoom room) {
        MeetingApplicationRoomVO vo = new MeetingApplicationRoomVO();
        vo.setId(ValueFormats.id(room.getId()));
        vo.setApplicationId(ValueFormats.id(room.getApplicationId()));
        vo.setRoomId(ValueFormats.id(room.getRoomId()));
        vo.setLocationId(ValueFormats.id(room.getLocationId()));
        vo.setRequiredCapacity(room.getRequiredCapacity());
        vo.setRequiredLayout(room.getRequiredLayout());
        vo.setRequiredEquipment(room.getRequiredEquipment());
        vo.setStartAt(ValueFormats.dateTime(room.getStartAt()));
        vo.setEndAt(ValueFormats.dateTime(room.getEndAt()));
        vo.setRemark(room.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(room.getCreatedAt()));
        return vo;
    }

    private static final class ApplicationFields {
        private String meetingSubject;
        private String meetingType;
        private String meetingMode;
        private Long organizerDeptId;
        private LocalDateTime expectedStartAt;
        private LocalDateTime expectedEndAt;
        private Integer expectedAttendeeCount;
        private String meetingPurpose;
        private String agenda;
        private String onlinePlatform;
        private String onlineMeetingUrl;
    }
}
