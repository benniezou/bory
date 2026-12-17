package com.bory.gad.meeting.core.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.dto.MeetingAttendeeActionRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeAttendanceRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeQuery;
import com.bory.gad.meeting.core.dto.MeetingAttendeeRespondRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeUpsertRequest;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeMapper;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.service.IMeetingAttendeeService;
import com.bory.gad.meeting.core.vo.MeetingAttendeeVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5C 会议参会人员编排（gad_meeting_attendee）。
 *
 * <p>建档规则：
 * <ul>
 *   <li>INTERNAL：employee_id 必填、visitor_id 必须为空；EXTERNAL：employee_id 必须为空、visitor_id 可选；</li>
 *   <li>attendee_name/dept_id/mobile/email 为建档快照，不随 HRM/访客主档变更被覆盖；</li>
 *   <li>新建固定 invitation_status=PENDING、attendance_status=NOT_CHECKED；</li>
 *   <li>同会议同 INTERNAL employee_id / 同 EXTERNAL visitor_id 重复拒绝（写事务内应用层校验）；</li>
 *   <li>编辑仅允许修改快照字段与角色/是否必须参会/备注，attendee_type/employee_id/visitor_id/meeting_id 创建后不可变更。</li>
 * </ul>
 *
 * <p>状态白名单：
 * <ul>
 *   <li>invitation_status：PENDING/INVITED/ACCEPTED/DECLINED →(invite) INVITED；
 *       INVITED →(ACCEPT/DECLINE) ACCEPTED/DECLINED；PENDING/INVITED →(CANCEL) CANCELLED；</li>
 *   <li>attendance_status：NOT_CHECKED →(CHECK_IN/LATE) PRESENT/LATE；
 *       PRESENT/LATE →(CHECK_OUT) 原状态 + 写签退时间；NOT_CHECKED →(LEAVE/ABSENT) LEAVE/ABSENT。</li>
 * </ul>
 */
@Service
public class MeetingAttendeeServiceImpl implements IMeetingAttendeeService {

    private static final String BIZ = MeetingCoreConstants.BIZ_ATTENDEE;

    private final MeetingAttendeeTxService txService;

    private final MeetingAttendeeMapper attendeeMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingAttendeeServiceImpl(MeetingAttendeeTxService txService,
                                      MeetingAttendeeMapper attendeeMapper,
                                      MeetingInfoMapper meetingInfoMapper,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.attendeeMapper = attendeeMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingAttendeeVO> page(MeetingAttendeeQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingCoreSupport.requireCompany(query.getCompanyId());
        Long meetingId = ValueFormats.requireId(query.getMeetingId(), "会议ID");
        requireAccessibleMeeting(companyId, meetingId);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingAttendee> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingAttendee>lambdaQuery()
                .eq(MeetingAttendee::getCompanyId, companyId)
                .eq(MeetingAttendee::getMeetingId, meetingId)
                .eq(StringUtils.hasText(query.getAttendeeType()), MeetingAttendee::getAttendeeType,
                        MeetingCoreSupport.normalizeOptional(query.getAttendeeType(),
                                MeetingCoreConstants.ATTENDEE_TYPES, "参会人员类型", null))
                .eq(StringUtils.hasText(query.getAttendeeRole()), MeetingAttendee::getAttendeeRole,
                        MeetingCoreSupport.normalizeOptional(query.getAttendeeRole(),
                                MeetingCoreConstants.ATTENDEE_ROLES, "参会角色", null))
                .eq(StringUtils.hasText(query.getInvitationStatus()), MeetingAttendee::getInvitationStatus,
                        MeetingCoreSupport.normalizeOptional(query.getInvitationStatus(),
                                MeetingCoreConstants.INVITATION_STATUSES, "邀请状态", null))
                .eq(StringUtils.hasText(query.getAttendanceStatus()), MeetingAttendee::getAttendanceStatus,
                        MeetingCoreSupport.normalizeOptional(query.getAttendanceStatus(),
                                MeetingCoreConstants.ATTENDANCE_STATUSES, "出勤状态", null))
                .orderByAsc(MeetingAttendee::getCreatedAt)
                .orderByAsc(MeetingAttendee::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingAttendee::getAttendeeName, kw)
                    .or().like(MeetingAttendee::getMobile, kw)
                    .or().like(MeetingAttendee::getEmail, kw));
        }
        IPage<MeetingAttendee> source = attendeeMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingAttendeeVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingAttendeeVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    // ------------------------------------------------------------ 新增 / 编辑 / 移除

    @Override
    public String create(MeetingAttendeeUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingCoreSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long meetingId = ValueFormats.requireId(request.getMeetingId(), "会议ID");
        String attendeeType = MeetingCoreSupport.normalizeRequired(request.getAttendeeType(),
                MeetingCoreConstants.ATTENDEE_TYPES, "参会人员类型");
        Long employeeId;
        Long visitorId;
        if (MeetingCoreConstants.ATTENDEE_TYPE_INTERNAL.equals(attendeeType)) {
            employeeId = ValueFormats.requireId(request.getEmployeeId(), "内部员工ID");
            if (request.getVisitorId() != null) {
                throw new ServiceException("内部参会人员不允许关联外部访客ID");
            }
            visitorId = null;
        } else {
            if (request.getEmployeeId() != null) {
                throw new ServiceException("外部参会人员不允许关联内部员工ID");
            }
            employeeId = null;
            visitorId = MeetingCoreSupport.optionalId(request.getVisitorId(), "外部访客ID");
        }
        String attendeeName = ValueFormats.requireText(request.getAttendeeName(), "参会人姓名",
                MeetingCoreConstants.NAME_MAX_LEN);
        Long deptId = MeetingCoreSupport.optionalId(request.getDeptId(), "部门ID");
        String mobile = ValueFormats.trimToNull(request.getMobile(), MeetingCoreConstants.MOBILE_MAX_LEN, "联系方式");
        String email = ValueFormats.trimToNull(request.getEmail(), MeetingCoreConstants.EMAIL_MAX_LEN, "邮箱");
        String attendeeRole = MeetingCoreSupport.normalizeOptional(request.getAttendeeRole(),
                MeetingCoreConstants.ATTENDEE_ROLES, "参会角色", MeetingCoreConstants.ATTENDEE_ROLE_DEFAULT);
        Integer isRequired = MeetingCoreSupport.normalizeFlag(request.getIsRequired(), 1, "是否必须参会");
        String remark = ValueFormats.trimToNull(request.getRemark(), MeetingCoreConstants.ATTENDEE_REMARK_MAX_LEN,
                "备注");
        String changeReason = ValueFormats.trimToNull(request.getChangeReason(),
                MeetingCoreConstants.CHANGE_REASON_MAX_LEN, "变更原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_CREATE,
                MeetingCoreSupport.str(companyId), MeetingCoreSupport.str(meetingId), attendeeType,
                MeetingCoreSupport.str(employeeId), MeetingCoreSupport.str(visitorId), attendeeName,
                MeetingCoreSupport.str(deptId), mobile, email, attendeeRole,
                MeetingCoreSupport.str(isRequired), remark, changeReason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireAccessibleMeeting(companyId, meetingId);
        requireAddAllowed(meeting.getStatus());
        MeetingAttendee attendee = new MeetingAttendee();
        attendee.setCompanyId(companyId);
        attendee.setMeetingId(meetingId);
        attendee.setAttendeeType(attendeeType);
        attendee.setEmployeeId(employeeId);
        attendee.setVisitorId(visitorId);
        attendee.setAttendeeName(attendeeName);
        attendee.setDeptId(deptId);
        attendee.setMobile(mobile);
        attendee.setEmail(email);
        attendee.setAttendeeRole(attendeeRole);
        attendee.setIsRequired(isRequired);
        attendee.setRemark(remark);
        return String.valueOf(txService.create(meeting, attendee, changeReason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingAttendeeUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingCoreSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long attendeeId = ValueFormats.requireId(id, "参会人员ID");
        String requestAttendeeType = MeetingCoreSupport.normalizeOptional(request.getAttendeeType(),
                MeetingCoreConstants.ATTENDEE_TYPES, "参会人员类型", null);
        Long requestEmployeeId = MeetingCoreSupport.optionalId(request.getEmployeeId(), "内部员工ID");
        Long requestVisitorId = MeetingCoreSupport.optionalId(request.getVisitorId(), "外部访客ID");
        Long requestMeetingId = MeetingCoreSupport.optionalId(request.getMeetingId(), "会议ID");
        String attendeeName = ValueFormats.requireText(request.getAttendeeName(), "参会人姓名",
                MeetingCoreConstants.NAME_MAX_LEN);
        Long deptId = MeetingCoreSupport.optionalId(request.getDeptId(), "部门ID");
        String mobile = ValueFormats.trimToNull(request.getMobile(), MeetingCoreConstants.MOBILE_MAX_LEN, "联系方式");
        String email = ValueFormats.trimToNull(request.getEmail(), MeetingCoreConstants.EMAIL_MAX_LEN, "邮箱");
        String attendeeRole = MeetingCoreSupport.normalizeOptional(request.getAttendeeRole(),
                MeetingCoreConstants.ATTENDEE_ROLES, "参会角色", null);
        Integer isRequired = request.getIsRequired() == null ? null
                : MeetingCoreSupport.normalizeFlag(request.getIsRequired(), 1, "是否必须参会");
        String remark = ValueFormats.trimToNull(request.getRemark(), MeetingCoreConstants.ATTENDEE_REMARK_MAX_LEN,
                "备注");
        String changeReason = ValueFormats.trimToNull(request.getChangeReason(),
                MeetingCoreConstants.CHANGE_REASON_MAX_LEN, "变更原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_UPDATE,
                MeetingCoreSupport.str(companyId), MeetingCoreSupport.str(attendeeId),
                MeetingCoreSupport.str(requestMeetingId), requestAttendeeType,
                MeetingCoreSupport.str(requestEmployeeId), MeetingCoreSupport.str(requestVisitorId),
                attendeeName, MeetingCoreSupport.str(deptId), mobile, email, attendeeRole,
                MeetingCoreSupport.str(isRequired), remark, changeReason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingAttendee existing = requireAccessible(companyId, attendeeId);
        requireAccessibleMeeting(companyId, existing.getMeetingId());
        if (requestAttendeeType != null && !requestAttendeeType.equals(existing.getAttendeeType())) {
            throw new ServiceException("参会人员类型创建后不允许修改");
        }
        if (requestEmployeeId != null && !requestEmployeeId.equals(existing.getEmployeeId())) {
            throw new ServiceException("参会人员关联的内部员工创建后不允许修改");
        }
        if (requestVisitorId != null && !requestVisitorId.equals(existing.getVisitorId())) {
            throw new ServiceException("参会人员关联的外部访客创建后不允许修改");
        }
        if (requestMeetingId != null && !requestMeetingId.equals(existing.getMeetingId())) {
            throw new ServiceException("参会人员所属会议创建后不允许修改");
        }
        String effectiveRole = attendeeRole != null ? attendeeRole : existing.getAttendeeRole();
        Integer effectiveIsRequired = isRequired != null ? isRequired : existing.getIsRequired();
        boolean roleChanged = !Objects.equals(existing.getAttendeeRole(), effectiveRole);
        MeetingAttendee patch = new MeetingAttendee();
        patch.setAttendeeName(attendeeName);
        patch.setDeptId(deptId);
        patch.setMobile(mobile);
        patch.setEmail(email);
        patch.setAttendeeRole(effectiveRole);
        patch.setIsRequired(effectiveIsRequired);
        patch.setRemark(remark);
        txService.update(existing, patch, roleChanged, changeReason, operator, key, fingerprint);
    }

    @Override
    public void remove(Long companyId, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long attendeeId = ValueFormats.requireId(id, "参会人员ID");
        String removeReason = ValueFormats.trimToNull(reason, MeetingCoreConstants.CHANGE_REASON_MAX_LEN, "移除原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_REMOVE,
                MeetingCoreSupport.str(resolvedCompanyId), MeetingCoreSupport.str(attendeeId), removeReason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingAttendee existing = requireAccessible(resolvedCompanyId, attendeeId);
        requireAccessibleMeeting(resolvedCompanyId, existing.getMeetingId());
        txService.remove(existing, removeReason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 邀请 / 响应 / 出勤

    @Override
    public void invite(Long companyId, Long id, MeetingAttendeeActionRequest request, String rawKey) {
        MeetingAttendeeActionRequest req = request == null ? new MeetingAttendeeActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long attendeeId = ValueFormats.requireId(id, "参会人员ID");
        String rawReason = MeetingCoreSupport.firstNonBlank(req.getReason(), req.getChangeReason(), req.getRemark());
        String reason = rawReason == null ? MeetingCoreConstants.DEFAULT_INVITE_REASON
                : ValueFormats.trimToNull(rawReason, MeetingCoreConstants.CHANGE_REASON_MAX_LEN, "邀请说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_INVITE,
                MeetingCoreSupport.str(resolvedCompanyId), MeetingCoreSupport.str(attendeeId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingAttendee existing = requireAccessible(resolvedCompanyId, attendeeId);
        requireAccessibleMeeting(resolvedCompanyId, existing.getMeetingId());
        if (existing.getInvitationStatus() == null
                || !MeetingCoreConstants.INVITATION_INVITABLE_FROM.contains(existing.getInvitationStatus())) {
            throw new ServiceException("参会人员当前邀请状态不允许邀请：" + existing.getInvitationStatus());
        }
        txService.changeInvitationStatus(existing, MeetingCoreConstants.INVITATION_STATUS_INVITED,
                reason, MeetingCoreConstants.ACTION_INVITE, operator, key, fingerprint);
    }

    @Override
    public void respond(Long companyId, Long id, MeetingAttendeeRespondRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long attendeeId = ValueFormats.requireId(id, "参会人员ID");
        String targetStatus = resolveResponseTarget(request);
        String rawReason = MeetingCoreSupport.firstNonBlank(request.getReason(), request.getChangeReason(),
                request.getRemark());
        String reason = rawReason == null ? defaultRespondReason(targetStatus)
                : ValueFormats.trimToNull(rawReason, MeetingCoreConstants.CHANGE_REASON_MAX_LEN, "响应说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_RESPOND,
                MeetingCoreSupport.str(resolvedCompanyId), MeetingCoreSupport.str(attendeeId),
                targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingAttendee existing = requireAccessible(resolvedCompanyId, attendeeId);
        requireAccessibleMeeting(resolvedCompanyId, existing.getMeetingId());
        String currentStatus = existing.getInvitationStatus();
        if (MeetingCoreConstants.INVITATION_STATUS_ACCEPTED.equals(targetStatus)
                || MeetingCoreConstants.INVITATION_STATUS_DECLINED.equals(targetStatus)) {
            if (currentStatus == null
                    || !MeetingCoreConstants.INVITATION_RESPONDABLE_FROM.contains(currentStatus)) {
                throw new ServiceException("参会人员当前邀请状态不允许响应邀请：" + currentStatus);
            }
        } else if (currentStatus == null
                || !MeetingCoreConstants.INVITATION_CANCELLABLE_FROM.contains(currentStatus)) {
            throw new ServiceException("参会人员当前邀请状态不允许取消邀请：" + currentStatus);
        }
        txService.changeInvitationStatus(existing, targetStatus, reason,
                MeetingCoreConstants.ACTION_RESPOND, operator, key, fingerprint);
    }

    @Override
    public void markAttendance(Long companyId, Long id, MeetingAttendeeAttendanceRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long attendeeId = ValueFormats.requireId(id, "参会人员ID");
        String action = MeetingCoreSupport.normalizeRequired(request.getAction(),
                MeetingCoreConstants.ATTENDANCE_ACTIONS, "出勤动作");
        String rawReason = MeetingCoreSupport.firstNonBlank(request.getReason(), request.getChangeReason(),
                request.getRemark());
        String reason = rawReason == null ? defaultAttendanceReason(action)
                : ValueFormats.trimToNull(rawReason, MeetingCoreConstants.CHANGE_REASON_MAX_LEN, "出勤说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_ATTENDANCE,
                MeetingCoreSupport.str(resolvedCompanyId), MeetingCoreSupport.str(attendeeId), action,
                MeetingCoreSupport.fp(request.getCheckInAt()), MeetingCoreSupport.fp(request.getCheckOutAt()),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingAttendee existing = requireAccessible(resolvedCompanyId, attendeeId);
        requireAccessibleMeeting(resolvedCompanyId, existing.getMeetingId());
        String attendanceStatus = existing.getAttendanceStatus();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime checkInAt = null;
        LocalDateTime checkOutAt = null;
        String targetStatus;
        switch (action) {
            case MeetingCoreConstants.ATTENDANCE_ACTION_CHECK_IN:
            case MeetingCoreConstants.ATTENDANCE_ACTION_LATE:
                if (attendanceStatus == null
                        || !MeetingCoreConstants.ATTENDANCE_CHECKIN_FROM.contains(attendanceStatus)) {
                    throw new ServiceException("参会人员当前出勤状态不允许签到：" + attendanceStatus);
                }
                targetStatus = MeetingCoreConstants.ATTENDANCE_ACTION_CHECK_IN.equals(action)
                        ? MeetingCoreConstants.ATTENDANCE_STATUS_PRESENT
                        : MeetingCoreConstants.ATTENDANCE_STATUS_LATE;
                checkInAt = request.getCheckInAt() != null ? request.getCheckInAt() : now;
                break;
            case MeetingCoreConstants.ATTENDANCE_ACTION_CHECK_OUT:
                if (attendanceStatus == null
                        || !MeetingCoreConstants.ATTENDANCE_CHECKOUT_FROM.contains(attendanceStatus)) {
                    throw new ServiceException("参会人员当前出勤状态不允许签退：" + attendanceStatus);
                }
                checkOutAt = request.getCheckOutAt() != null ? request.getCheckOutAt() : now;
                if (existing.getCheckInAt() != null && checkOutAt.isBefore(existing.getCheckInAt())) {
                    throw new ServiceException("签退时间不能早于签到时间");
                }
                targetStatus = attendanceStatus;
                break;
            case MeetingCoreConstants.ATTENDANCE_ACTION_LEAVE:
            case MeetingCoreConstants.ATTENDANCE_ACTION_ABSENT:
                if (attendanceStatus == null
                        || !MeetingCoreConstants.ATTENDANCE_EXCUSE_FROM.contains(attendanceStatus)) {
                    throw new ServiceException("参会人员当前出勤状态不允许标记请假或缺席：" + attendanceStatus);
                }
                targetStatus = MeetingCoreConstants.ATTENDANCE_ACTION_LEAVE.equals(action)
                        ? MeetingCoreConstants.ATTENDANCE_STATUS_LEAVE
                        : MeetingCoreConstants.ATTENDANCE_STATUS_ABSENT;
                break;
            default:
                throw new ServiceException("出勤动作不正确：" + action);
        }
        txService.changeAttendanceStatus(existing, targetStatus, checkInAt, checkOutAt, reason,
                operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private MeetingInfo requireAccessibleMeeting(Long companyId, Long meetingId) {
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "会议ID");
        MeetingInfo meeting = meetingInfoMapper.selectById(resolvedMeetingId);
        if (meeting == null || !resolvedCompanyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
        return meeting;
    }

    private MeetingAttendee requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        Long attendeeId = ValueFormats.requireId(id, "参会人员ID");
        MeetingAttendee attendee = attendeeMapper.selectById(attendeeId);
        if (attendee == null || !resolvedCompanyId.equals(attendee.getCompanyId())) {
            throw new ServiceException("参会人员不存在或无权访问");
        }
        return attendee;
    }

    private static void requireAddAllowed(String meetingStatus) {
        if (meetingStatus != null
                && MeetingCoreConstants.ATTENDEE_ADD_BLOCKED_MEETING_STATUSES.contains(meetingStatus)) {
            throw new ServiceException("正式会议当前状态不允许新增参会人员：" + meetingStatus);
        }
    }

    private static String resolveResponseTarget(MeetingAttendeeRespondRequest request) {
        String raw = MeetingCoreSupport.upperOrNull(MeetingCoreSupport.firstNonBlank(
                request.getResponse(), request.getInvitationStatus()));
        if (raw == null) {
            throw new ServiceException("响应结果不能为空");
        }
        if (MeetingCoreConstants.RESPONSE_ACCEPT.equals(raw)
                || MeetingCoreConstants.INVITATION_STATUS_ACCEPTED.equals(raw)) {
            return MeetingCoreConstants.INVITATION_STATUS_ACCEPTED;
        }
        if (MeetingCoreConstants.RESPONSE_DECLINE.equals(raw)
                || MeetingCoreConstants.INVITATION_STATUS_DECLINED.equals(raw)) {
            return MeetingCoreConstants.INVITATION_STATUS_DECLINED;
        }
        if (MeetingCoreConstants.RESPONSE_CANCEL.equals(raw)
                || MeetingCoreConstants.INVITATION_STATUS_CANCELLED.equals(raw)) {
            return MeetingCoreConstants.INVITATION_STATUS_CANCELLED;
        }
        throw new ServiceException("响应结果不正确：" + raw + "，仅支持 ACCEPT/DECLINE/CANCEL");
    }

    private static String defaultRespondReason(String targetStatus) {
        if (MeetingCoreConstants.INVITATION_STATUS_ACCEPTED.equals(targetStatus)) {
            return MeetingCoreConstants.DEFAULT_ACCEPT_REASON;
        }
        if (MeetingCoreConstants.INVITATION_STATUS_DECLINED.equals(targetStatus)) {
            return MeetingCoreConstants.DEFAULT_DECLINE_REASON;
        }
        return MeetingCoreConstants.DEFAULT_CANCEL_INVITE_REASON;
    }

    private static String defaultAttendanceReason(String action) {
        switch (action) {
            case MeetingCoreConstants.ATTENDANCE_ACTION_CHECK_IN:
                return "参会签到";
            case MeetingCoreConstants.ATTENDANCE_ACTION_LATE:
                return "标记迟到";
            case MeetingCoreConstants.ATTENDANCE_ACTION_CHECK_OUT:
                return "参会签退";
            case MeetingCoreConstants.ATTENDANCE_ACTION_LEAVE:
                return "参会请假";
            case MeetingCoreConstants.ATTENDANCE_ACTION_ABSENT:
                return "标记缺席";
            default:
                return "出勤状态变更";
        }
    }

    private MeetingAttendeeVO toVO(MeetingAttendee attendee) {
        MeetingAttendeeVO vo = new MeetingAttendeeVO();
        vo.setId(ValueFormats.id(attendee.getId()));
        vo.setCompanyId(ValueFormats.id(attendee.getCompanyId()));
        vo.setMeetingId(ValueFormats.id(attendee.getMeetingId()));
        vo.setAttendeeType(attendee.getAttendeeType());
        vo.setEmployeeId(ValueFormats.id(attendee.getEmployeeId()));
        vo.setVisitorId(ValueFormats.id(attendee.getVisitorId()));
        vo.setAttendeeName(attendee.getAttendeeName());
        vo.setDeptId(ValueFormats.id(attendee.getDeptId()));
        vo.setMobile(attendee.getMobile());
        vo.setEmail(attendee.getEmail());
        vo.setAttendeeRole(attendee.getAttendeeRole());
        vo.setIsRequired(attendee.getIsRequired());
        vo.setInvitationStatus(attendee.getInvitationStatus());
        vo.setAttendanceStatus(attendee.getAttendanceStatus());
        vo.setCheckInAt(ValueFormats.dateTime(attendee.getCheckInAt()));
        vo.setCheckOutAt(ValueFormats.dateTime(attendee.getCheckOutAt()));
        vo.setRemark(attendee.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(attendee.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(attendee.getUpdatedAt()));
        return vo;
    }
}
