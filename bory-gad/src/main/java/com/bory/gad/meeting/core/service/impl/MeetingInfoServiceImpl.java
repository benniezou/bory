package com.bory.gad.meeting.core.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingApplication;
import com.bory.gad.meeting.booking.domain.MeetingArrangement;
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationMapper;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingMapper;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.dto.MeetingInfoActionRequest;
import com.bory.gad.meeting.core.dto.MeetingInfoQuery;
import com.bory.gad.meeting.core.dto.MeetingInfoUpsertRequest;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.service.IMeetingInfoService;
import com.bory.gad.meeting.core.vo.MeetingInfoVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5C 正式会议主档编排（gad_meeting）。
 *
 * <p>编号规则：会议编号统一由 {@code BusinessNumberGenerator.next("GAD_MEETING", null)} 发放（GAD-MTxxxxxx），
 * 请求中手工传入 meetingNo 直接拒绝。
 *
 * <p>字段策略（本批选择「显式必填 + 来源一致性校验」）：
 * <ul>
 *   <li>meeting_subject/meeting_type/meeting_mode/organizer_id/planned_start_at/planned_end_at 始终由请求必填，
 *       不从来源申请/预约/安排隐式回填，避免来源主档后续变更导致正式会议字段与用户确认内容漂移；</li>
 *   <li>来源关联 application_id/booking_id/arrangement_id 可选：arrangement_id 非空时读取 5B 安排校验
 *       存在、同公司、confirm_status=CONFIRMED；请求未传 application_id/booking_id 时从来源安排回填，
 *       传了但与安排不一致则拒绝；application_id/booking_id 非空时逐一校验存在且同公司；</li>
 *   <li>来源关联创建后不可变更（更新时如传入必须与原值一致）。</li>
 * </ul>
 *
 * <p>状态机：仅 PLANNED/READY/POSTPONED 可编辑；PLANNED →(ready) READY；
 * PLANNED/READY →(postpone) POSTPONED（必填原因）；POSTPONED →(reschedule) PLANNED（必填新计划时间）；
 * PLANNED/READY/POSTPONED →(cancel) CANCELLED（必填原因）；其他流转一律拒绝。
 */
@Service
public class MeetingInfoServiceImpl implements IMeetingInfoService {

    private static final String BIZ = MeetingCoreConstants.BIZ_MEETING;

    private final MeetingInfoTxService txService;

    private final MeetingInfoMapper meetingInfoMapper;

    private final MeetingApplicationMapper applicationMapper;

    private final MeetingBookingMapper bookingMapper;

    private final MeetingArrangementMapper arrangementMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingInfoServiceImpl(MeetingInfoTxService txService,
                                  MeetingInfoMapper meetingInfoMapper,
                                  MeetingApplicationMapper applicationMapper,
                                  MeetingBookingMapper bookingMapper,
                                  MeetingArrangementMapper arrangementMapper,
                                  BusinessNumberGenerator numberGenerator,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.meetingInfoMapper = meetingInfoMapper;
        this.applicationMapper = applicationMapper;
        this.bookingMapper = bookingMapper;
        this.arrangementMapper = arrangementMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingInfoVO> page(MeetingInfoQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingCoreSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingInfo> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingInfo>lambdaQuery()
                .eq(MeetingInfo::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getMeetingType()), MeetingInfo::getMeetingType,
                        MeetingCoreSupport.normalizeOptional(query.getMeetingType(),
                                MeetingCoreConstants.MEETING_TYPES, "会议类型", null))
                .eq(StringUtils.hasText(query.getMeetingMode()), MeetingInfo::getMeetingMode,
                        MeetingCoreSupport.normalizeOptional(query.getMeetingMode(),
                                MeetingCoreConstants.MEETING_MODES, "会议方式", null))
                .eq(StringUtils.hasText(query.getStatus()), MeetingInfo::getStatus,
                        MeetingCoreSupport.normalizeOptional(query.getStatus(),
                                MeetingCoreConstants.MEETING_STATUSES, "会议状态", null))
                .eq(query.getOrganizerId() != null, MeetingInfo::getOrganizerId,
                        MeetingCoreSupport.optionalId(query.getOrganizerId(), "组织人ID"))
                .eq(query.getApplicationId() != null, MeetingInfo::getApplicationId,
                        MeetingCoreSupport.optionalId(query.getApplicationId(), "来源会议申请ID"))
                .eq(query.getBookingId() != null, MeetingInfo::getBookingId,
                        MeetingCoreSupport.optionalId(query.getBookingId(), "来源会议预约ID"))
                .eq(query.getArrangementId() != null, MeetingInfo::getArrangementId,
                        MeetingCoreSupport.optionalId(query.getArrangementId(), "来源会议安排ID"))
                .ge(query.getPlannedStartFrom() != null, MeetingInfo::getPlannedStartAt,
                        query.getPlannedStartFrom())
                .le(query.getPlannedStartTo() != null, MeetingInfo::getPlannedStartAt,
                        query.getPlannedStartTo())
                .orderByDesc(MeetingInfo::getPlannedStartAt)
                .orderByDesc(MeetingInfo::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingInfo::getMeetingNo, kw)
                    .or().like(MeetingInfo::getMeetingSubject, kw));
        }
        IPage<MeetingInfo> source = meetingInfoMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingInfoVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingInfoVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    // ------------------------------------------------------------ 新建 / 编辑

    @Override
    public String create(MeetingInfoUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingCoreSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        MeetingCoreSupport.rejectManualNumber(request.getMeetingNo(), "会议编号");
        MeetingFields fields = normalizeFields(request);
        Long rawApplicationId = MeetingCoreSupport.optionalId(request.getApplicationId(), "来源会议申请ID");
        Long rawBookingId = MeetingCoreSupport.optionalId(request.getBookingId(), "来源会议预约ID");
        Long rawArrangementId = MeetingCoreSupport.optionalId(request.getArrangementId(), "来源会议安排ID");
        SourceLink source = resolveSource(companyId, rawApplicationId, rawBookingId, rawArrangementId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingCoreConstants.ACTION_CREATE, companyId, null, null,
                fields, source);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String meetingNo = numberGenerator.next(MeetingCoreConstants.NUMBER_MEETING, null);
        if (!StringUtils.hasText(meetingNo)) {
            throw new ServiceException("正式会议编号生成失败");
        }
        MeetingInfo meeting = new MeetingInfo();
        meeting.setCompanyId(companyId);
        meeting.setMeetingNo(meetingNo.trim());
        meeting.setApplicationId(source.applicationId);
        meeting.setBookingId(source.bookingId);
        meeting.setArrangementId(source.arrangementId);
        applyFields(meeting, fields);
        return String.valueOf(txService.create(meeting, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingInfoUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingCoreSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long meetingId = ValueFormats.requireId(id, "正式会议ID");
        MeetingCoreSupport.rejectManualNumber(request.getMeetingNo(), "会议编号");
        OptimisticLockUtils.requireVersion(request.getDataVersion(), "正式会议");
        MeetingFields fields = normalizeFields(request);
        Long requestApplicationId = MeetingCoreSupport.optionalId(request.getApplicationId(), "来源会议申请ID");
        Long requestBookingId = MeetingCoreSupport.optionalId(request.getBookingId(), "来源会议预约ID");
        Long requestArrangementId = MeetingCoreSupport.optionalId(request.getArrangementId(), "来源会议安排ID");
        String key = idempotencyGuard.requireKey(rawKey);
        List<String> parts = fieldsFingerprintParts(MeetingCoreConstants.ACTION_UPDATE, companyId, meetingId, fields);
        parts.add(MeetingCoreSupport.str(request.getDataVersion()));
        parts.add(MeetingCoreSupport.str(requestApplicationId));
        parts.add(MeetingCoreSupport.str(requestBookingId));
        parts.add(MeetingCoreSupport.str(requestArrangementId));
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingInfo current = requireAccessible(companyId, meetingId);
        requireStatus(current.getStatus(), MeetingCoreConstants.MEETING_EDITABLE_STATUSES, "编辑");
        assertSameVersion(current, request.getDataVersion());
        assertSourceUnchanged(current, requestApplicationId, requestBookingId, requestArrangementId);
        MeetingInfo patch = new MeetingInfo();
        applyFields(patch, fields);
        txService.update(current, patch, request.getDataVersion(), operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void markReady(Long companyId, Long id, MeetingInfoActionRequest request, String rawKey) {
        MeetingInfoActionRequest req = request == null ? new MeetingInfoActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long meetingId = ValueFormats.requireId(id, "正式会议ID");
        OptimisticLockUtils.requireVersion(req.getDataVersion(), "正式会议");
        String rawReason = MeetingCoreSupport.firstNonBlank(req.getReason(), req.getChangeReason(), req.getRemark());
        String reason = rawReason == null ? MeetingCoreConstants.DEFAULT_READY_REASON
                : ValueFormats.trimToNull(rawReason, MeetingCoreConstants.REASON_MAX_LEN, "就绪说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingCoreConstants.ACTION_READY, resolvedCompanyId, meetingId,
                req.getDataVersion(), reason, null, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingInfo current = requireAccessible(resolvedCompanyId, meetingId);
        requireStatus(current.getStatus(), MeetingCoreConstants.MEETING_READY_FROM_STATUSES, "标记就绪");
        assertSameVersion(current, req.getDataVersion());
        txService.markReady(current, req.getDataVersion(), reason, operator, key, fingerprint);
    }

    @Override
    public void postpone(Long companyId, Long id, MeetingInfoActionRequest request, String rawKey) {
        MeetingInfoActionRequest req = request == null ? new MeetingInfoActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long meetingId = ValueFormats.requireId(id, "正式会议ID");
        OptimisticLockUtils.requireVersion(req.getDataVersion(), "正式会议");
        String rawReason = MeetingCoreSupport.firstNonBlank(req.getReason(), req.getChangeReason(), req.getRemark());
        String postponeReason = MeetingCoreSupport.requireReason(rawReason, "延期原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingCoreConstants.ACTION_POSTPONE, resolvedCompanyId, meetingId,
                req.getDataVersion(), postponeReason, null, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingInfo current = requireAccessible(resolvedCompanyId, meetingId);
        requireStatus(current.getStatus(), MeetingCoreConstants.MEETING_POSTPONABLE_STATUSES, "延期");
        assertSameVersion(current, req.getDataVersion());
        txService.postpone(current, req.getDataVersion(), postponeReason, operator, key, fingerprint);
    }

    @Override
    public void reschedule(Long companyId, Long id, MeetingInfoActionRequest request, String rawKey) {
        MeetingInfoActionRequest req = request == null ? new MeetingInfoActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long meetingId = ValueFormats.requireId(id, "正式会议ID");
        OptimisticLockUtils.requireVersion(req.getDataVersion(), "正式会议");
        MeetingCoreSupport.requireTimeRange(req.getPlannedStartAt(), req.getPlannedEndAt(),
                "改期计划开始时间", "改期计划结束时间");
        String rawReason = MeetingCoreSupport.firstNonBlank(req.getReason(), req.getChangeReason(), req.getRemark());
        String reason = rawReason == null ? MeetingCoreConstants.DEFAULT_RESCHEDULE_REASON
                : ValueFormats.trimToNull(rawReason, MeetingCoreConstants.REASON_MAX_LEN, "改期说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingCoreConstants.ACTION_RESCHEDULE, resolvedCompanyId, meetingId,
                req.getDataVersion(), reason, req.getPlannedStartAt(), req.getPlannedEndAt());
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingInfo current = requireAccessible(resolvedCompanyId, meetingId);
        requireStatus(current.getStatus(), MeetingCoreConstants.MEETING_RESCHEDULABLE_STATUSES, "改期");
        assertSameVersion(current, req.getDataVersion());
        txService.reschedule(current, req.getDataVersion(), req.getPlannedStartAt(), req.getPlannedEndAt(),
                reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, MeetingInfoActionRequest request, String rawKey) {
        MeetingInfoActionRequest req = request == null ? new MeetingInfoActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long meetingId = ValueFormats.requireId(id, "正式会议ID");
        OptimisticLockUtils.requireVersion(req.getDataVersion(), "正式会议");
        String rawReason = MeetingCoreSupport.firstNonBlank(req.getReason(), req.getChangeReason(), req.getRemark());
        String cancelReason = MeetingCoreSupport.requireReason(rawReason, "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingCoreConstants.ACTION_CANCEL, resolvedCompanyId, meetingId,
                req.getDataVersion(), cancelReason, null, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingInfo current = requireAccessible(resolvedCompanyId, meetingId);
        requireStatus(current.getStatus(), MeetingCoreConstants.MEETING_CANCELLABLE_STATUSES, "取消");
        assertSameVersion(current, req.getDataVersion());
        txService.cancel(current, req.getDataVersion(), cancelReason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：访问与校验

    private MeetingInfo requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        Long meetingId = ValueFormats.requireId(id, "正式会议ID");
        MeetingInfo meeting = meetingInfoMapper.selectById(meetingId);
        if (meeting == null || !resolvedCompanyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
        return meeting;
    }

    private static void requireStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException("正式会议当前状态不允许" + action + "：" + status);
        }
    }

    private static void assertSameVersion(MeetingInfo current, Integer expectedVersion) {
        if (current.getDataVersion() == null || !current.getDataVersion().equals(expectedVersion)) {
            throw new ServiceException("正式会议已被他人修改，请刷新后重试", HttpStatus.CONFLICT);
        }
    }

    private static void assertSourceUnchanged(MeetingInfo current, Long applicationId, Long bookingId,
                                              Long arrangementId) {
        if (applicationId != null && !applicationId.equals(current.getApplicationId())) {
            throw new ServiceException("来源会议申请创建后不允许修改");
        }
        if (bookingId != null && !bookingId.equals(current.getBookingId())) {
            throw new ServiceException("来源会议预约创建后不允许修改");
        }
        if (arrangementId != null && !arrangementId.equals(current.getArrangementId())) {
            throw new ServiceException("来源会议安排创建后不允许修改");
        }
    }

    /**
     * 校验来源关联并回填可推导的关联：arrangement_id 非空时必须是同公司且 CONFIRMED 的 5B 安排；
     * 未传 application_id/booking_id 时从安排回填；传入且与安排不一致时拒绝；所有引用逐一校验同公司存在。
     */
    private SourceLink resolveSource(Long companyId, Long applicationId, Long bookingId, Long arrangementId) {
        Long resolvedApplicationId = applicationId;
        Long resolvedBookingId = bookingId;
        if (arrangementId != null) {
            MeetingArrangement arrangement = arrangementMapper.selectById(arrangementId);
            if (arrangement == null || !companyId.equals(arrangement.getCompanyId())) {
                throw new ServiceException("来源会议安排不存在或无权访问");
            }
            if (!MeetingBookingConstants.ARRANGEMENT_STATUS_CONFIRMED.equals(arrangement.getConfirmStatus())) {
                throw new ServiceException("来源会议安排未确认，不能创建正式会议");
            }
            if (resolvedApplicationId != null && arrangement.getApplicationId() != null
                    && !resolvedApplicationId.equals(arrangement.getApplicationId())) {
                throw new ServiceException("来源会议申请与来源会议安排不一致");
            }
            if (resolvedBookingId != null && arrangement.getBookingId() != null
                    && !resolvedBookingId.equals(arrangement.getBookingId())) {
                throw new ServiceException("来源会议预约与来源会议安排不一致");
            }
            if (resolvedApplicationId == null) {
                resolvedApplicationId = arrangement.getApplicationId();
            }
            if (resolvedBookingId == null) {
                resolvedBookingId = arrangement.getBookingId();
            }
        }
        if (resolvedApplicationId != null) {
            MeetingApplication application = applicationMapper.selectById(resolvedApplicationId);
            if (application == null || !companyId.equals(application.getCompanyId())) {
                throw new ServiceException("来源会议申请不存在或无权访问");
            }
        }
        if (resolvedBookingId != null) {
            MeetingBooking booking = bookingMapper.selectById(resolvedBookingId);
            if (booking == null || !companyId.equals(booking.getCompanyId())) {
                throw new ServiceException("来源会议预约不存在或无权访问");
            }
        }
        return new SourceLink(resolvedApplicationId, resolvedBookingId, arrangementId);
    }

    private static MeetingFields normalizeFields(MeetingInfoUpsertRequest request) {
        MeetingFields fields = new MeetingFields();
        fields.meetingSubject = MeetingCoreSupport.requireText(request.getMeetingSubject(), "会议主题",
                MeetingCoreConstants.SUBJECT_MAX_LEN);
        fields.meetingType = MeetingCoreSupport.normalizeRequired(request.getMeetingType(),
                MeetingCoreConstants.MEETING_TYPES, "会议类型");
        fields.meetingMode = MeetingCoreSupport.normalizeRequired(request.getMeetingMode(),
                MeetingCoreConstants.MEETING_MODES, "会议方式");
        fields.organizerId = MeetingCoreSupport.requireId(request.getOrganizerId(), "组织人");
        fields.organizerDeptId = MeetingCoreSupport.optionalId(request.getOrganizerDeptId(), "组织部门ID");
        fields.hostEmployeeId = MeetingCoreSupport.optionalId(request.getHostEmployeeId(), "主持人ID");
        fields.secretaryEmployeeId = MeetingCoreSupport.optionalId(request.getSecretaryEmployeeId(), "会议秘书ID");
        MeetingCoreSupport.requireTimeRange(request.getPlannedStartAt(), request.getPlannedEndAt(),
                "计划开始时间", "计划结束时间");
        fields.plannedStartAt = request.getPlannedStartAt();
        fields.plannedEndAt = request.getPlannedEndAt();
        fields.onlinePlatform = ValueFormats.trimToNull(request.getOnlinePlatform(),
                MeetingCoreConstants.ONLINE_PLATFORM_MAX_LEN, "线上平台");
        fields.onlineMeetingUrl = ValueFormats.trimToNull(request.getOnlineMeetingUrl(),
                MeetingCoreConstants.ONLINE_URL_MAX_LEN, "线上会议地址");
        fields.meetingPassword = ValueFormats.trimToNull(request.getMeetingPassword(),
                MeetingCoreConstants.MEETING_PASSWORD_MAX_LEN, "会议密码");
        fields.agenda = MeetingCoreSupport.normalizeJsonOrNull(request.getAgenda(), "会议议程",
                MeetingCoreConstants.AGENDA_MAX_LEN);
        fields.attendeeCount = MeetingCoreSupport.optionalPositive(request.getAttendeeCount(), "预计参会人数");
        fields.remark = ValueFormats.trimToNull(request.getRemark(), MeetingCoreConstants.REMARK_MAX_LEN,
                "会议备注");
        return fields;
    }

    private static void applyFields(MeetingInfo meeting, MeetingFields fields) {
        meeting.setMeetingSubject(fields.meetingSubject);
        meeting.setMeetingType(fields.meetingType);
        meeting.setMeetingMode(fields.meetingMode);
        meeting.setOrganizerId(fields.organizerId);
        meeting.setOrganizerDeptId(fields.organizerDeptId);
        meeting.setHostEmployeeId(fields.hostEmployeeId);
        meeting.setSecretaryEmployeeId(fields.secretaryEmployeeId);
        meeting.setPlannedStartAt(fields.plannedStartAt);
        meeting.setPlannedEndAt(fields.plannedEndAt);
        meeting.setOnlinePlatform(fields.onlinePlatform);
        meeting.setOnlineMeetingUrl(fields.onlineMeetingUrl);
        meeting.setMeetingPassword(fields.meetingPassword);
        meeting.setAgenda(fields.agenda);
        meeting.setAttendeeCount(fields.attendeeCount);
        meeting.setRemark(fields.remark);
    }

    // ------------------------------------------------------------ 内部：指纹

    private static List<String> fieldsFingerprintParts(String action, Long companyId, Long meetingId,
                                                       MeetingFields fields) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingCoreSupport.str(companyId));
        parts.add(MeetingCoreSupport.str(meetingId));
        parts.add(fields.meetingSubject);
        parts.add(fields.meetingType);
        parts.add(fields.meetingMode);
        parts.add(MeetingCoreSupport.str(fields.organizerId));
        parts.add(MeetingCoreSupport.str(fields.organizerDeptId));
        parts.add(MeetingCoreSupport.str(fields.hostEmployeeId));
        parts.add(MeetingCoreSupport.str(fields.secretaryEmployeeId));
        parts.add(MeetingCoreSupport.fp(fields.plannedStartAt));
        parts.add(MeetingCoreSupport.fp(fields.plannedEndAt));
        parts.add(fields.onlinePlatform);
        parts.add(fields.onlineMeetingUrl);
        parts.add(fields.meetingPassword);
        parts.add(fields.agenda);
        parts.add(MeetingCoreSupport.str(fields.attendeeCount));
        parts.add(fields.remark);
        return parts;
    }

    private static String fingerprintOf(String action, Long companyId, Long meetingId, Integer dataVersion,
                                        MeetingFields fields, SourceLink source) {
        List<String> parts = fieldsFingerprintParts(action, companyId, meetingId, fields);
        parts.add(MeetingCoreSupport.str(dataVersion));
        parts.add(MeetingCoreSupport.str(source.applicationId));
        parts.add(MeetingCoreSupport.str(source.bookingId));
        parts.add(MeetingCoreSupport.str(source.arrangementId));
        return RequestFingerprint.of(parts);
    }

    private static String actionFingerprint(String action, Long companyId, Long meetingId, Integer dataVersion,
                                            String reason, LocalDateTime plannedStartAt,
                                            LocalDateTime plannedEndAt) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingCoreSupport.str(companyId));
        parts.add(MeetingCoreSupport.str(meetingId));
        parts.add(MeetingCoreSupport.str(dataVersion));
        parts.add(reason);
        parts.add(MeetingCoreSupport.fp(plannedStartAt));
        parts.add(MeetingCoreSupport.fp(plannedEndAt));
        return RequestFingerprint.of(parts);
    }

    // ------------------------------------------------------------ 内部：VO

    private MeetingInfoVO toVO(MeetingInfo meeting) {
        MeetingInfoVO vo = new MeetingInfoVO();
        vo.setId(ValueFormats.id(meeting.getId()));
        vo.setCompanyId(ValueFormats.id(meeting.getCompanyId()));
        vo.setMeetingNo(meeting.getMeetingNo());
        vo.setApplicationId(ValueFormats.id(meeting.getApplicationId()));
        vo.setBookingId(ValueFormats.id(meeting.getBookingId()));
        vo.setArrangementId(ValueFormats.id(meeting.getArrangementId()));
        vo.setMeetingSubject(meeting.getMeetingSubject());
        vo.setMeetingType(meeting.getMeetingType());
        vo.setMeetingMode(meeting.getMeetingMode());
        vo.setOrganizerId(ValueFormats.id(meeting.getOrganizerId()));
        vo.setOrganizerDeptId(ValueFormats.id(meeting.getOrganizerDeptId()));
        vo.setHostEmployeeId(ValueFormats.id(meeting.getHostEmployeeId()));
        vo.setSecretaryEmployeeId(ValueFormats.id(meeting.getSecretaryEmployeeId()));
        vo.setPlannedStartAt(ValueFormats.dateTime(meeting.getPlannedStartAt()));
        vo.setPlannedEndAt(ValueFormats.dateTime(meeting.getPlannedEndAt()));
        vo.setActualStartAt(ValueFormats.dateTime(meeting.getActualStartAt()));
        vo.setActualEndAt(ValueFormats.dateTime(meeting.getActualEndAt()));
        vo.setOnlinePlatform(meeting.getOnlinePlatform());
        vo.setOnlineMeetingUrl(meeting.getOnlineMeetingUrl());
        vo.setMeetingPassword(meeting.getMeetingPassword());
        vo.setAgenda(meeting.getAgenda());
        vo.setAttendeeCount(meeting.getAttendeeCount());
        vo.setActualAttendeeCount(meeting.getActualAttendeeCount());
        vo.setStatus(meeting.getStatus());
        vo.setPostponeReason(meeting.getPostponeReason());
        vo.setCancelReason(meeting.getCancelReason());
        vo.setDataVersion(meeting.getDataVersion());
        vo.setRemark(meeting.getRemark());
        vo.setCreatedBy(ValueFormats.id(meeting.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(meeting.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(meeting.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(meeting.getUpdatedAt()));
        return vo;
    }

    // ------------------------------------------------------------ 内部：载体

    private static final class MeetingFields {
        private String meetingSubject;
        private String meetingType;
        private String meetingMode;
        private Long organizerId;
        private Long organizerDeptId;
        private Long hostEmployeeId;
        private Long secretaryEmployeeId;
        private LocalDateTime plannedStartAt;
        private LocalDateTime plannedEndAt;
        private String onlinePlatform;
        private String onlineMeetingUrl;
        private String meetingPassword;
        private String agenda;
        private Integer attendeeCount;
        private String remark;
    }

    private static final class SourceLink {
        private final Long applicationId;
        private final Long bookingId;
        private final Long arrangementId;

        private SourceLink(Long applicationId, Long bookingId, Long arrangementId) {
            this.applicationId = applicationId;
            this.bookingId = bookingId;
            this.arrangementId = arrangementId;
        }
    }
}
