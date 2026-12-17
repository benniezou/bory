package com.bory.gad.meeting.execution.service.impl;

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
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingException;
import com.bory.gad.meeting.execution.dto.MeetingExceptionActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingExceptionQuery;
import com.bory.gad.meeting.execution.dto.MeetingExceptionUpsertRequest;
import com.bory.gad.meeting.execution.mapper.MeetingExceptionMapper;
import com.bory.gad.meeting.execution.service.IMeetingExceptionService;
import com.bory.gad.meeting.execution.vo.MeetingExceptionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5D 会议现场异常编排（gad_meeting_exception）。
 *
 * <p>异常编号由 {@code BusinessNumberGenerator.next("GAD_MEETING_EXCEPTION", null)} 自动发放，
 * 手工传入 exceptionNo 直接拒绝；状态机：OPEN →(assign) PROCESSING →(resolve，必填处理结果) RESOLVED
 * →(verify，复核关闭) CLOSED；仅 OPEN/PROCESSING 可编辑与指派；复核人不得为解决人（职责分离）。
 */
@Service
public class MeetingExceptionServiceImpl implements IMeetingExceptionService {

    private static final String BIZ = MeetingExecutionConstants.BIZ_EXCEPTION;

    private final MeetingExceptionTxService txService;

    private final MeetingExceptionMapper exceptionMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingExceptionServiceImpl(MeetingExceptionTxService txService,
                                       MeetingExceptionMapper exceptionMapper,
                                       MeetingInfoMapper meetingInfoMapper,
                                       BusinessNumberGenerator numberGenerator,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.exceptionMapper = exceptionMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingExceptionVO> page(MeetingExceptionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingExecutionSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Long meetingId = MeetingExecutionSupport.optionalId(query.getMeetingId(), "正式会议ID");
        Long assignedTo = MeetingExecutionSupport.optionalId(query.getAssignedTo(), "处理责任人ID");
        String status = MeetingExecutionSupport.normalizeOptional(query.getStatus(),
                MeetingExecutionConstants.EXCEPTION_STATUSES, "异常状态", null);
        String severity = MeetingExecutionSupport.normalizeOptional(query.getSeverity(),
                MeetingExecutionConstants.EXCEPTION_SEVERITIES, "严重程度", null);
        String exceptionType = MeetingExecutionSupport.normalizeOptional(query.getExceptionType(),
                MeetingExecutionConstants.EXCEPTION_TYPES, "异常类型", null);
        Page<MeetingException> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingException>lambdaQuery()
                .eq(MeetingException::getCompanyId, companyId)
                .eq(meetingId != null, MeetingException::getMeetingId, meetingId)
                .eq(assignedTo != null, MeetingException::getAssignedTo, assignedTo)
                .eq(status != null, MeetingException::getStatus, status)
                .eq(severity != null, MeetingException::getSeverity, severity)
                .eq(exceptionType != null, MeetingException::getExceptionType, exceptionType)
                .orderByDesc(MeetingException::getOccurredAt)
                .orderByDesc(MeetingException::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingException::getExceptionNo, kw)
                    .or().like(MeetingException::getDescription, kw));
        }
        IPage<MeetingException> source = exceptionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingExceptionVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingExceptionVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    // ------------------------------------------------------------ 新建 / 编辑

    @Override
    public String create(MeetingExceptionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingExecutionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        MeetingExecutionSupport.rejectManualNumber(request.getExceptionNo(), "异常编号");
        ExceptionFields fields = normalizeFields(request, operator);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingExecutionConstants.ACTION_CREATE, companyId, null, fields);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireMeeting(companyId, fields.meetingId);
        String exceptionNo = numberGenerator.next(MeetingExecutionConstants.NUMBER_EXCEPTION, null);
        if (!StringUtils.hasText(exceptionNo)) {
            throw new ServiceException("异常编号生成失败");
        }
        MeetingException entity = new MeetingException();
        entity.setCompanyId(companyId);
        entity.setExceptionNo(exceptionNo.trim());
        entity.setMeetingId(fields.meetingId);
        entity.setExceptionType(fields.exceptionType);
        entity.setSeverity(fields.severity);
        entity.setDescription(fields.description);
        entity.setOccurredAt(fields.occurredAt);
        entity.setReportedBy(fields.reportedBy);
        entity.setAssignedTo(fields.assignedTo);
        return String.valueOf(txService.create(entity, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingExceptionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingExecutionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long exceptionId = ValueFormats.requireId(id, "会议现场异常ID");
        MeetingExecutionSupport.rejectManualNumber(request.getExceptionNo(), "异常编号");
        Long requestedMeetingId = MeetingExecutionSupport.optionalId(request.getMeetingId(), "正式会议");
        String exceptionType = MeetingExecutionSupport.normalizeRequired(request.getExceptionType(),
                MeetingExecutionConstants.EXCEPTION_TYPES, "异常类型");
        String severity = MeetingExecutionSupport.normalizeOptional(request.getSeverity(),
                MeetingExecutionConstants.EXCEPTION_SEVERITIES, "严重程度", null);
        String description = MeetingExecutionSupport.requireText(request.getDescription(), "异常描述",
                MeetingExecutionConstants.DESCRIPTION_MAX_LEN);
        LocalDateTime requestedOccurredAt = request.getOccurredAt();
        String key = idempotencyGuard.requireKey(rawKey);
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(MeetingExecutionConstants.ACTION_UPDATE);
        parts.add(MeetingExecutionSupport.str(companyId));
        parts.add(MeetingExecutionSupport.str(exceptionId));
        parts.add(MeetingExecutionSupport.str(requestedMeetingId));
        parts.add(exceptionType);
        parts.add(severity);
        parts.add(description);
        parts.add(MeetingExecutionSupport.fp(requestedOccurredAt));
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingException current = requireAccessible(companyId, exceptionId);
        if (requestedMeetingId != null && !requestedMeetingId.equals(current.getMeetingId())) {
            throw new ServiceException("会议现场异常不允许变更所属会议");
        }
        requireStatus(current.getStatus(), MeetingExecutionConstants.EXCEPTION_EDITABLE_STATUSES, "编辑");
        MeetingException patch = new MeetingException();
        patch.setExceptionType(exceptionType);
        patch.setSeverity(severity == null
                ? (current.getSeverity() == null ? MeetingExecutionConstants.SEVERITY_MEDIUM
                        : current.getSeverity())
                : severity);
        patch.setDescription(description);
        patch.setOccurredAt(requestedOccurredAt == null ? current.getOccurredAt() : requestedOccurredAt);
        txService.update(current, patch, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void assign(Long companyId, Long id, MeetingExceptionActionRequest request, String rawKey) {
        MeetingExceptionActionRequest req = request == null ? new MeetingExceptionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "会议现场异常ID");
        Long assignedTo = MeetingExecutionSupport.requireId(req.getAssignedTo(), "处理责任人");
        String reason = MeetingExecutionSupport.textOrNull(req.getReason(),
                MeetingExecutionConstants.REASON_MAX_LEN, "指派说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.ACTION_ASSIGN,
                resolvedCompanyId, exceptionId, String.valueOf(assignedTo), reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingException current = requireAccessible(resolvedCompanyId, exceptionId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.EXCEPTION_ASSIGNABLE_FROM, "指派");
        txService.assign(current, assignedTo, reason, operator, key, fingerprint);
    }

    @Override
    public void resolve(Long companyId, Long id, MeetingExceptionActionRequest request, String rawKey) {
        MeetingExceptionActionRequest req = request == null ? new MeetingExceptionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "会议现场异常ID");
        String resolution = MeetingExecutionSupport.requireText(req.getResolution(), "处理结果",
                MeetingExecutionConstants.RESOLUTION_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.ACTION_RESOLVE,
                resolvedCompanyId, exceptionId, resolution, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingException current = requireAccessible(resolvedCompanyId, exceptionId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.EXCEPTION_RESOLVABLE_FROM, "解决");
        txService.resolve(current, resolution, operator, key, fingerprint);
    }

    @Override
    public void verify(Long companyId, Long id, MeetingExceptionActionRequest request, String rawKey) {
        MeetingExceptionActionRequest req = request == null ? new MeetingExceptionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "会议现场异常ID");
        String reason = MeetingExecutionSupport.textOrNull(req.getReason(),
                MeetingExecutionConstants.REASON_MAX_LEN, "复核说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.ACTION_VERIFY,
                resolvedCompanyId, exceptionId, reason, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingException current = requireAccessible(resolvedCompanyId, exceptionId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.EXCEPTION_VERIFIABLE_FROM, "复核关闭");
        if (current.getResolvedBy() != null
                && current.getResolvedBy().equals(operator.getOperatorId())) {
            throw new ServiceException("复核人不得为解决人");
        }
        txService.verify(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：访问与校验

    private MeetingException requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        Long exceptionId = ValueFormats.requireId(id, "会议现场异常ID");
        MeetingException exception = exceptionMapper.selectById(exceptionId);
        if (exception == null || !resolvedCompanyId.equals(exception.getCompanyId())) {
            throw new ServiceException("会议现场异常不存在或无权访问");
        }
        return exception;
    }

    private void requireMeeting(Long companyId, Long meetingId) {
        Long resolvedMeetingId = MeetingExecutionSupport.requireId(meetingId, "正式会议");
        MeetingInfo meeting = meetingInfoMapper.selectById(resolvedMeetingId);
        if (meeting == null || !companyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
    }

    private static void requireStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException("会议现场异常当前状态不允许" + action + "：" + status);
        }
    }

    // ------------------------------------------------------------ 内部：字段归一

    private static ExceptionFields normalizeFields(MeetingExceptionUpsertRequest request,
                                                   OperatorContext operator) {
        ExceptionFields fields = new ExceptionFields();
        fields.meetingId = MeetingExecutionSupport.requireId(request.getMeetingId(), "正式会议");
        fields.exceptionType = MeetingExecutionSupport.normalizeRequired(request.getExceptionType(),
                MeetingExecutionConstants.EXCEPTION_TYPES, "异常类型");
        fields.severity = MeetingExecutionSupport.normalizeOptional(request.getSeverity(),
                MeetingExecutionConstants.EXCEPTION_SEVERITIES, "严重程度",
                MeetingExecutionConstants.SEVERITY_MEDIUM);
        fields.description = MeetingExecutionSupport.requireText(request.getDescription(), "异常描述",
                MeetingExecutionConstants.DESCRIPTION_MAX_LEN);
        fields.occurredAt = request.getOccurredAt() == null ? LocalDateTime.now() : request.getOccurredAt();
        fields.reportedBy = request.getReportedBy() == null
                ? operator.getOperatorId()
                : MeetingExecutionSupport.requireId(request.getReportedBy(), "报告人");
        fields.assignedTo = MeetingExecutionSupport.optionalId(request.getAssignedTo(), "处理责任人ID");
        return fields;
    }

    // ------------------------------------------------------------ 内部：指纹与映射

    private static String fingerprintOf(String action, Long companyId, Long exceptionId,
                                        ExceptionFields fields) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingExecutionSupport.str(companyId));
        parts.add(MeetingExecutionSupport.str(exceptionId));
        parts.add(MeetingExecutionSupport.str(fields.meetingId));
        parts.add(fields.exceptionType);
        parts.add(fields.severity);
        parts.add(fields.description);
        parts.add(MeetingExecutionSupport.fp(fields.occurredAt));
        parts.add(MeetingExecutionSupport.str(fields.reportedBy));
        parts.add(MeetingExecutionSupport.str(fields.assignedTo));
        return RequestFingerprint.of(parts);
    }

    private static String actionFingerprint(String action, Long companyId, Long exceptionId,
                                            String text, String extra) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingExecutionSupport.str(companyId));
        parts.add(MeetingExecutionSupport.str(exceptionId));
        parts.add(text);
        parts.add(extra);
        return RequestFingerprint.of(parts);
    }

    private MeetingExceptionVO toVO(MeetingException entity) {
        MeetingExceptionVO vo = new MeetingExceptionVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setExceptionNo(entity.getExceptionNo());
        vo.setMeetingId(ValueFormats.id(entity.getMeetingId()));
        vo.setExceptionType(entity.getExceptionType());
        vo.setSeverity(entity.getSeverity());
        vo.setDescription(entity.getDescription());
        vo.setOccurredAt(ValueFormats.dateTime(entity.getOccurredAt()));
        vo.setReportedBy(ValueFormats.id(entity.getReportedBy()));
        vo.setAssignedTo(ValueFormats.id(entity.getAssignedTo()));
        vo.setStatus(entity.getStatus());
        vo.setResolution(entity.getResolution());
        vo.setResolvedBy(ValueFormats.id(entity.getResolvedBy()));
        vo.setResolvedAt(ValueFormats.dateTime(entity.getResolvedAt()));
        vo.setVerifiedBy(ValueFormats.id(entity.getVerifiedBy()));
        vo.setVerifiedAt(ValueFormats.dateTime(entity.getVerifiedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        return vo;
    }

    /** 主档归一字段载体（与幂等指纹共用同一组值）。 */
    private static final class ExceptionFields {
        private Long meetingId;
        private String exceptionType;
        private String severity;
        private String description;
        private LocalDateTime occurredAt;
        private Long reportedBy;
        private Long assignedTo;
    }
}
