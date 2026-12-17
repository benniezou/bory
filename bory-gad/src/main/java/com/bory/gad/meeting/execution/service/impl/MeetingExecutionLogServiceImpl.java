package com.bory.gad.meeting.execution.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingExecutionLog;
import com.bory.gad.meeting.execution.dto.MeetingExecutionActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingExecutionLogQuery;
import com.bory.gad.meeting.execution.mapper.MeetingExecutionLogMapper;
import com.bory.gad.meeting.execution.service.IMeetingExecutionLogService;
import com.bory.gad.meeting.execution.vo.MeetingExecutionLogVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5D 会议执行日志与正式会议执行动作编排（gad_meeting_execution_log，联动 5C gad_meeting）。
 *
 * <p>动作白名单（来源状态见 constants）：START(READY/PLANNED→IN_PROGRESS)、PAUSE(IN_PROGRESS→PAUSED)、
 * RESUME(PAUSED→IN_PROGRESS)、END(IN_PROGRESS/PAUSED→COMPLETED)、POSTPONE(PLANNED/READY→POSTPONED，必填原因)、
 * CANCEL(PLANNED/READY/POSTPONED/IN_PROGRESS/PAUSED→CANCELLED，必填原因)、
 * EXTEND(PLANNED/READY/IN_PROGRESS/PAUSED，延长 planned_end_at 且保证晚于开始时间，状态不变)。
 * 终态 COMPLETED/CANCELLED 禁止上述动作；EXCEPTION 与通用 record 仅登记日志不改动会议，终态亦允许。
 * 正式会议状态推进与 data_version CAS 在 {@link MeetingExecutionLogTxService} 内完成。
 */
@Service
public class MeetingExecutionLogServiceImpl implements IMeetingExecutionLogService {

    private static final String BIZ = MeetingExecutionConstants.BIZ_EXECUTION_LOG;

    private final MeetingExecutionLogTxService txService;

    private final MeetingExecutionLogMapper executionLogMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingExecutionLogServiceImpl(MeetingExecutionLogTxService txService,
                                          MeetingExecutionLogMapper executionLogMapper,
                                          MeetingInfoMapper meetingInfoMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.executionLogMapper = executionLogMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingExecutionLogVO> page(MeetingExecutionLogQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingExecutionSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Long meetingId = MeetingExecutionSupport.optionalId(query.getMeetingId(), "正式会议ID");
        Long operatorId = MeetingExecutionSupport.optionalId(query.getOperatorId(), "操作人ID");
        String actionType = MeetingExecutionSupport.normalizeOptional(query.getActionType(),
                MeetingExecutionConstants.EXECUTION_ACTION_TYPES, "动作类型", null);
        Page<MeetingExecutionLog> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingExecutionLog>lambdaQuery()
                .eq(MeetingExecutionLog::getCompanyId, companyId)
                .eq(meetingId != null, MeetingExecutionLog::getMeetingId, meetingId)
                .eq(operatorId != null, MeetingExecutionLog::getOperatorId, operatorId)
                .eq(actionType != null, MeetingExecutionLog::getActionType, actionType)
                .orderByDesc(MeetingExecutionLog::getActionAt)
                .orderByDesc(MeetingExecutionLog::getId);
        IPage<MeetingExecutionLog> source = executionLogMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingExecutionLogVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingExecutionLogVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        Long logId = ValueFormats.requireId(id, "执行日志ID");
        MeetingExecutionLog log = executionLogMapper.selectById(logId);
        if (log == null || !resolvedCompanyId.equals(log.getCompanyId())) {
            throw new ServiceException("会议执行日志不存在或无权访问");
        }
        return toVO(log);
    }

    // ------------------------------------------------------------ 执行动作：开始

    @Override
    public String start(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey) {
        MeetingExecutionActionRequest req = request == null ? new MeetingExecutionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "正式会议ID");
        LocalDateTime actionAt = req.getActionAt() == null ? LocalDateTime.now() : req.getActionAt();
        LocalDateTime actualStartAt = req.getActualStartAt() == null ? actionAt : req.getActualStartAt();
        String reason = MeetingExecutionSupport.textOrNull(req.getReason(),
                MeetingExecutionConstants.REASON_MAX_LEN, "开始说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.LOG_ACTION_START,
                resolvedCompanyId, resolvedMeetingId, MeetingExecutionSupport.fp(actionAt),
                MeetingExecutionSupport.fp(actualStartAt), reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireMeeting(resolvedCompanyId, resolvedMeetingId);
        requireNotTerminal(meeting, "开始会议");
        requireMeetingStatus(meeting.getStatus(), MeetingExecutionConstants.LOG_START_FROM, "开始会议");
        int expectedVersion = versionOf(meeting);
        return String.valueOf(txService.start(meeting, expectedVersion, actionAt, actualStartAt, reason,
                operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 执行动作：暂停

    @Override
    public String pause(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey) {
        MeetingExecutionActionRequest req = request == null ? new MeetingExecutionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "正式会议ID");
        LocalDateTime actionAt = req.getActionAt() == null ? LocalDateTime.now() : req.getActionAt();
        String reason = MeetingExecutionSupport.textOrNull(req.getReason(),
                MeetingExecutionConstants.REASON_MAX_LEN, "暂停说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.LOG_ACTION_PAUSE,
                resolvedCompanyId, resolvedMeetingId, MeetingExecutionSupport.fp(actionAt), null, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireMeeting(resolvedCompanyId, resolvedMeetingId);
        requireNotTerminal(meeting, "暂停会议");
        requireMeetingStatus(meeting.getStatus(), MeetingExecutionConstants.LOG_PAUSE_FROM, "暂停会议");
        int expectedVersion = versionOf(meeting);
        return String.valueOf(txService.pause(meeting, expectedVersion, actionAt, reason,
                operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 执行动作：恢复

    @Override
    public String resume(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey) {
        MeetingExecutionActionRequest req = request == null ? new MeetingExecutionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "正式会议ID");
        LocalDateTime actionAt = req.getActionAt() == null ? LocalDateTime.now() : req.getActionAt();
        String reason = MeetingExecutionSupport.textOrNull(req.getReason(),
                MeetingExecutionConstants.REASON_MAX_LEN, "恢复说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.LOG_ACTION_RESUME,
                resolvedCompanyId, resolvedMeetingId, MeetingExecutionSupport.fp(actionAt), null, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireMeeting(resolvedCompanyId, resolvedMeetingId);
        requireNotTerminal(meeting, "恢复会议");
        requireMeetingStatus(meeting.getStatus(), MeetingExecutionConstants.LOG_RESUME_FROM, "恢复会议");
        int expectedVersion = versionOf(meeting);
        return String.valueOf(txService.resume(meeting, expectedVersion, actionAt, reason,
                operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 执行动作：结束

    @Override
    public String end(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey) {
        MeetingExecutionActionRequest req = request == null ? new MeetingExecutionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "正式会议ID");
        LocalDateTime actionAt = req.getActionAt() == null ? LocalDateTime.now() : req.getActionAt();
        LocalDateTime actualEndAt = req.getActualEndAt() == null ? actionAt : req.getActualEndAt();
        String reason = MeetingExecutionSupport.textOrNull(req.getReason(),
                MeetingExecutionConstants.REASON_MAX_LEN, "结束说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.LOG_ACTION_END,
                resolvedCompanyId, resolvedMeetingId, MeetingExecutionSupport.fp(actionAt),
                MeetingExecutionSupport.fp(actualEndAt), reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireMeeting(resolvedCompanyId, resolvedMeetingId);
        if (meeting.getActualStartAt() != null && actualEndAt.isBefore(meeting.getActualStartAt())) {
            throw new ServiceException("实际结束时间不能早于实际开始时间");
        }
        requireNotTerminal(meeting, "结束会议");
        requireMeetingStatus(meeting.getStatus(), MeetingExecutionConstants.LOG_END_FROM, "结束会议");
        int expectedVersion = versionOf(meeting);
        return String.valueOf(txService.end(meeting, expectedVersion, actionAt, actualEndAt, reason,
                operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 执行动作：延期

    @Override
    public String postpone(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey) {
        MeetingExecutionActionRequest req = request == null ? new MeetingExecutionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "正式会议ID");
        LocalDateTime actionAt = req.getActionAt() == null ? LocalDateTime.now() : req.getActionAt();
        String reason = MeetingExecutionSupport.requireReason(req.getReason(), "延期原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.LOG_ACTION_POSTPONE,
                resolvedCompanyId, resolvedMeetingId, MeetingExecutionSupport.fp(actionAt), null, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireMeeting(resolvedCompanyId, resolvedMeetingId);
        requireNotTerminal(meeting, "延期会议");
        requireMeetingStatus(meeting.getStatus(), MeetingExecutionConstants.LOG_POSTPONE_FROM, "延期会议");
        int expectedVersion = versionOf(meeting);
        return String.valueOf(txService.postpone(meeting, expectedVersion, actionAt, reason,
                operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 执行动作：取消

    @Override
    public String cancel(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey) {
        MeetingExecutionActionRequest req = request == null ? new MeetingExecutionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "正式会议ID");
        LocalDateTime actionAt = req.getActionAt() == null ? LocalDateTime.now() : req.getActionAt();
        String reason = MeetingExecutionSupport.requireReason(req.getReason(), "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.LOG_ACTION_CANCEL,
                resolvedCompanyId, resolvedMeetingId, MeetingExecutionSupport.fp(actionAt), null, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireMeeting(resolvedCompanyId, resolvedMeetingId);
        requireNotTerminal(meeting, "取消会议");
        requireMeetingStatus(meeting.getStatus(), MeetingExecutionConstants.LOG_CANCEL_FROM, "取消会议");
        int expectedVersion = versionOf(meeting);
        return String.valueOf(txService.cancel(meeting, expectedVersion, actionAt, reason,
                operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 执行动作：延长

    @Override
    public String extend(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey) {
        MeetingExecutionActionRequest req = request == null ? new MeetingExecutionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "正式会议ID");
        LocalDateTime actionAt = req.getActionAt() == null ? LocalDateTime.now() : req.getActionAt();
        Integer extensionMinutes = MeetingExecutionSupport.requirePositive(
                req.getExtensionMinutes(), "延长分钟数");
        String reason = MeetingExecutionSupport.textOrNull(req.getReason(),
                MeetingExecutionConstants.REASON_MAX_LEN, "延长说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.LOG_ACTION_EXTEND,
                resolvedCompanyId, resolvedMeetingId, MeetingExecutionSupport.fp(actionAt),
                String.valueOf(extensionMinutes), reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireMeeting(resolvedCompanyId, resolvedMeetingId);
        requireNotTerminal(meeting, "延长会议");
        requireMeetingStatus(meeting.getStatus(), MeetingExecutionConstants.LOG_EXTEND_FROM, "延长会议");
        LocalDateTime base = meeting.getPlannedEndAt() != null ? meeting.getPlannedEndAt() : actionAt;
        LocalDateTime newPlannedEndAt = base.plusMinutes(extensionMinutes);
        if (meeting.getPlannedStartAt() != null
                && !newPlannedEndAt.isAfter(meeting.getPlannedStartAt())) {
            throw new ServiceException("延期后的计划结束时间必须晚于会议开始时间");
        }
        if (meeting.getActualStartAt() != null
                && !newPlannedEndAt.isAfter(meeting.getActualStartAt())) {
            throw new ServiceException("延期后的计划结束时间必须晚于会议开始时间");
        }
        int expectedVersion = versionOf(meeting);
        return String.valueOf(txService.extend(meeting, expectedVersion, actionAt, newPlannedEndAt,
                extensionMinutes, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 仅登记日志：现场异常

    @Override
    public String recordException(Long companyId, Long meetingId, MeetingExecutionActionRequest request,
                                  String rawKey) {
        MeetingExecutionActionRequest req = request == null ? new MeetingExecutionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "正式会议ID");
        LocalDateTime actionAt = req.getActionAt() == null ? LocalDateTime.now() : req.getActionAt();
        String reason = MeetingExecutionSupport.requireReason(req.getReason(), "异常说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.LOG_ACTION_EXCEPTION,
                resolvedCompanyId, resolvedMeetingId, MeetingExecutionSupport.fp(actionAt), null, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireMeeting(resolvedCompanyId, resolvedMeetingId);
        return String.valueOf(txService.recordLog(meeting, MeetingExecutionConstants.LOG_ACTION_EXCEPTION,
                actionAt, reason, null, null, null, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 仅登记日志：通用 record

    @Override
    public String record(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "正式会议ID");
        String actionType = MeetingExecutionSupport.normalizeRequired(request.getActionType(),
                MeetingExecutionConstants.EXECUTION_ACTION_TYPES, "动作类型");
        LocalDateTime actionAt = request.getActionAt() == null ? LocalDateTime.now() : request.getActionAt();
        String reason = MeetingExecutionSupport.requireReason(request.getReason(), "记录原因");
        Integer extensionMinutes = MeetingExecutionSupport.optionalPositive(
                request.getExtensionMinutes(), "延长分钟数");
        LocalDateTime actualStartAt = request.getActualStartAt();
        LocalDateTime actualEndAt = request.getActualEndAt();
        String key = idempotencyGuard.requireKey(rawKey);
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add("RECORD");
        parts.add(MeetingExecutionSupport.str(resolvedCompanyId));
        parts.add(MeetingExecutionSupport.str(resolvedMeetingId));
        parts.add(actionType);
        parts.add(MeetingExecutionSupport.fp(actionAt));
        parts.add(reason);
        parts.add(MeetingExecutionSupport.fp(actualStartAt));
        parts.add(MeetingExecutionSupport.fp(actualEndAt));
        parts.add(MeetingExecutionSupport.str(extensionMinutes));
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireMeeting(resolvedCompanyId, resolvedMeetingId);
        return String.valueOf(txService.recordLog(meeting, actionType, actionAt, reason,
                actualStartAt, actualEndAt, extensionMinutes, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 内部：校验

    private MeetingInfo requireMeeting(Long companyId, Long meetingId) {
        Long resolvedMeetingId = ValueFormats.requireId(meetingId, "正式会议ID");
        MeetingInfo meeting = meetingInfoMapper.selectById(resolvedMeetingId);
        if (meeting == null || !companyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
        return meeting;
    }

    private static int versionOf(MeetingInfo meeting) {
        return meeting.getDataVersion() == null ? 1 : meeting.getDataVersion();
    }

    private static void requireNotTerminal(MeetingInfo meeting, String action) {
        if (meeting.getStatus() != null
                && MeetingExecutionConstants.TERMINAL_MEETING_STATUSES.contains(meeting.getStatus())) {
            throw new ServiceException("正式会议已结束或已取消，不允许" + action);
        }
    }

    private static void requireMeetingStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException("正式会议当前状态不允许" + action + "：" + status);
        }
    }

    private static String actionFingerprint(String action, Long companyId, Long meetingId,
                                            String actionAt, String extra1, String extra2) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingExecutionSupport.str(companyId));
        parts.add(MeetingExecutionSupport.str(meetingId));
        parts.add(actionAt);
        parts.add(extra1);
        parts.add(extra2);
        return RequestFingerprint.of(parts);
    }

    // ------------------------------------------------------------ 内部：映射

    private MeetingExecutionLogVO toVO(MeetingExecutionLog entity) {
        MeetingExecutionLogVO vo = new MeetingExecutionLogVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setMeetingId(ValueFormats.id(entity.getMeetingId()));
        vo.setActionType(entity.getActionType());
        vo.setActionAt(ValueFormats.dateTime(entity.getActionAt()));
        vo.setBeforeStatus(entity.getBeforeStatus());
        vo.setAfterStatus(entity.getAfterStatus());
        vo.setOperatorId(ValueFormats.id(entity.getOperatorId()));
        vo.setReason(entity.getReason());
        vo.setActualStartAt(ValueFormats.dateTime(entity.getActualStartAt()));
        vo.setActualEndAt(ValueFormats.dateTime(entity.getActualEndAt()));
        vo.setExtensionMinutes(entity.getExtensionMinutes());
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        return vo;
    }
}
