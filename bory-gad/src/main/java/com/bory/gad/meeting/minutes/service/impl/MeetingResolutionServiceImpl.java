package com.bory.gad.meeting.minutes.service.impl;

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
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingMinutes;
import com.bory.gad.meeting.minutes.domain.MeetingResolution;
import com.bory.gad.meeting.minutes.domain.MeetingResolutionTracking;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionCompleteRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionQuery;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionTrackRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionUpsertRequest;
import com.bory.gad.meeting.minutes.mapper.MeetingMinutesMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingResolutionMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingResolutionTrackingMapper;
import com.bory.gad.meeting.minutes.service.IMeetingResolutionService;
import com.bory.gad.meeting.minutes.vo.MeetingResolutionTrackingVO;
import com.bory.gad.meeting.minutes.vo.MeetingResolutionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5E 会议决议事项编排（gad_meeting_resolution / gad_meeting_resolution_tracking）。
 *
 * <p>决议编号由 {@code BusinessNumberGenerator.next("GAD_MEETING_RESOLUTION", null)} 自动发放（GAD-MRS 前缀），
 * 手工传入 resolutionNo 直接拒绝；所属会议须存在且同公司；来源纪要可空，非空时须属于同一会议。
 *
 * <p>任务跟踪语义（05.7 #7，不等同审批流）：
 * 新建 OPEN（进度 0）→ 进度跟踪（0&lt;p&lt;100 进入 IN_PROGRESS，p=0 保持原状态；100% 仅走完成确认）→
 * 完成确认（必填完成说明，写 completion_note/progress=100/completed_at/confirmed_by/confirmed_at，
 * 完成确认人不得为建立人或责任人，同事务追加 100% 跟踪记录）→ COMPLETED；
 * OPEN/IN_PROGRESS →(due_date 已过) OVERDUE，OVERDUE 可继续跟踪/完成/取消；
 * OPEN/IN_PROGRESS/OVERDUE →(必填原因) CANCELLED。
 */
@Service
public class MeetingResolutionServiceImpl implements IMeetingResolutionService {

    private static final String BIZ = MeetingMinutesConstants.BIZ_RESOLUTION;

    private static final String RESOLUTION_LABEL = "GAD会议决议事项";

    private static final BigDecimal PROGRESS_MAX = new BigDecimal("100");

    private final MeetingResolutionTxService txService;

    private final MeetingResolutionMapper resolutionMapper;

    private final MeetingResolutionTrackingMapper trackingMapper;

    private final MeetingMinutesMapper minutesMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingResolutionServiceImpl(MeetingResolutionTxService txService,
                                        MeetingResolutionMapper resolutionMapper,
                                        MeetingResolutionTrackingMapper trackingMapper,
                                        MeetingMinutesMapper minutesMapper,
                                        MeetingInfoMapper meetingInfoMapper,
                                        BusinessNumberGenerator numberGenerator,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.resolutionMapper = resolutionMapper;
        this.trackingMapper = trackingMapper;
        this.minutesMapper = minutesMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingResolutionVO> page(MeetingResolutionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MinutesSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingResolution> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingResolution>lambdaQuery()
                .eq(MeetingResolution::getCompanyId, companyId)
                .eq(query.getMeetingId() != null, MeetingResolution::getMeetingId,
                        MinutesSupport.optionalId(query.getMeetingId(), "正式会议ID"))
                .eq(StringUtils.hasText(query.getStatus()), MeetingResolution::getStatus,
                        MinutesSupport.normalizeOptional(query.getStatus(),
                                MeetingMinutesConstants.RESOLUTION_STATUSES, "决议状态", null))
                .eq(StringUtils.hasText(query.getPriority()), MeetingResolution::getPriority,
                        MinutesSupport.normalizeOptional(query.getPriority(),
                                MeetingMinutesConstants.RESOLUTION_PRIORITIES, "优先级", null))
                .eq(query.getResponsibleEmployeeId() != null, MeetingResolution::getResponsibleEmployeeId,
                        MinutesSupport.optionalId(query.getResponsibleEmployeeId(), "责任员工ID"))
                .eq(query.getResponsibleDeptId() != null, MeetingResolution::getResponsibleDeptId,
                        MinutesSupport.optionalId(query.getResponsibleDeptId(), "责任部门ID"))
                .orderByDesc(MeetingResolution::getCreatedAt)
                .orderByDesc(MeetingResolution::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingResolution::getResolutionNo, kw)
                    .or().like(MeetingResolution::getResolutionTitle, kw)
                    .or().like(MeetingResolution::getResolutionContent, kw));
        }
        IPage<MeetingResolution> source = resolutionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingResolutionVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingResolutionVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    @Override
    public List<MeetingResolutionTrackingVO> tracking(Long companyId, Long id) {
        MeetingResolution current = requireAccessible(companyId, id);
        List<MeetingResolutionTracking> rows = trackingMapper.selectList(
                Wrappers.<MeetingResolutionTracking>lambdaQuery()
                        .eq(MeetingResolutionTracking::getResolutionId, current.getId())
                        .orderByDesc(MeetingResolutionTracking::getOperatedAt)
                        .orderByDesc(MeetingResolutionTracking::getId));
        List<MeetingResolutionTrackingVO> result = new ArrayList<>();
        if (rows != null) {
            for (MeetingResolutionTracking row : rows) {
                result.add(toTrackingVO(row));
            }
        }
        return result;
    }

    // ------------------------------------------------------------ 新建 / 编辑

    @Override
    public String create(MeetingResolutionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MinutesSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        MinutesSupport.rejectManualNumber(request.getResolutionNo(), "决议编号");
        ResolutionFields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingMinutesConstants.ACTION_CREATE, companyId, null, fields);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireMeeting(companyId, fields.meetingId);
        if (fields.minutesId != null) {
            requireMinutesOfMeeting(companyId, fields.minutesId, fields.meetingId);
        }
        String resolutionNo = numberGenerator.next(MeetingMinutesConstants.NUMBER_RESOLUTION, null);
        if (!StringUtils.hasText(resolutionNo)) {
            throw new ServiceException("决议编号生成失败");
        }
        MeetingResolution entity = new MeetingResolution();
        entity.setCompanyId(companyId);
        entity.setResolutionNo(resolutionNo.trim());
        applyFields(entity, fields, fields.priority == null
                ? MeetingMinutesConstants.PRIORITY_NORMAL : fields.priority);
        entity.setCreatedBy(operator.getOperatorId());
        return String.valueOf(txService.create(entity, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingResolutionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MinutesSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long resolutionId = ValueFormats.requireId(id, "会议决议ID");
        MinutesSupport.rejectManualNumber(request.getResolutionNo(), "决议编号");
        ResolutionFields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingMinutesConstants.ACTION_UPDATE, companyId,
                resolutionId, fields);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingResolution current = requireAccessible(companyId, resolutionId);
        if (!fields.meetingId.equals(current.getMeetingId())) {
            throw new ServiceException("会议决议不允许变更所属会议");
        }
        requireStatus(current.getStatus(), MeetingMinutesConstants.RESOLUTION_EDITABLE_STATUSES, "编辑");
        if (fields.minutesId != null) {
            requireMinutesOfMeeting(companyId, fields.minutesId, current.getMeetingId());
        }
        MeetingResolution patch = new MeetingResolution();
        applyFields(patch, fields, fields.priority == null ? current.getPriority() : fields.priority);
        txService.update(current, patch, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 进度跟踪

    @Override
    public void track(Long companyId, Long id, MeetingResolutionTrackRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolutionId = ValueFormats.requireId(id, "会议决议ID");
        BigDecimal progress = normalizeProgress(request.getProgressPercent());
        String progressNote = MinutesSupport.requireText(request.getProgressNote(), "进度说明",
                MeetingMinutesConstants.PROGRESS_NOTE_MAX_LEN);
        String issueDescription = MinutesSupport.textOrNull(request.getIssueDescription(),
                MeetingMinutesConstants.ISSUE_MAX_LEN, "遇到的问题");
        String nextAction = MinutesSupport.textOrNull(request.getNextAction(),
                MeetingMinutesConstants.NEXT_ACTION_MAX_LEN, "下一步行动");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = trackFingerprint(resolvedCompanyId, resolutionId, progress, progressNote,
                issueDescription, nextAction);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingResolution current = requireAccessible(resolvedCompanyId, resolutionId);
        requireStatus(current.getStatus(), MeetingMinutesConstants.RESOLUTION_TRACKABLE_FROM, "更新进度");
        String newStatus = progress.compareTo(BigDecimal.ZERO) > 0
                ? MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS : current.getStatus();
        MeetingResolutionTracking tracking = new MeetingResolutionTracking();
        tracking.setProgressPercent(progress);
        tracking.setProgressNote(progressNote);
        tracking.setIssueDescription(issueDescription);
        tracking.setNextAction(nextAction);
        txService.track(current, tracking, progress, newStatus, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 完成确认

    @Override
    public void complete(Long companyId, Long id, MeetingResolutionCompleteRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolutionId = ValueFormats.requireId(id, "会议决议ID");
        String completionNote = MinutesSupport.requireText(request.getCompletionNote(), "完成说明",
                MeetingMinutesConstants.COMPLETION_NOTE_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingMinutesConstants.ACTION_COMPLETE,
                resolvedCompanyId, resolutionId, completionNote);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingResolution current = requireAccessible(resolvedCompanyId, resolutionId);
        requireStatus(current.getStatus(), MeetingMinutesConstants.RESOLUTION_COMPLETABLE_FROM, "完成");
        if (operator.getOperatorId().equals(current.getCreatedBy())) {
            throw new ServiceException("完成确认人不得为决议建立人");
        }
        if (current.getResponsibleEmployeeId() != null
                && operator.getOperatorId().equals(current.getResponsibleEmployeeId())) {
            throw new ServiceException("完成确认人不得为决议责任人");
        }
        txService.complete(current, completionNote, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 标记逾期

    @Override
    public void markOverdue(Long companyId, Long id, MeetingResolutionActionRequest request, String rawKey) {
        MeetingResolutionActionRequest req = request == null ? new MeetingResolutionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolutionId = ValueFormats.requireId(id, "会议决议ID");
        String reason = MinutesSupport.textOrNull(
                MinutesSupport.firstNonBlank(req.getReason(), req.getChangeReason()),
                MeetingMinutesConstants.REASON_MAX_LEN, "逾期说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingMinutesConstants.ACTION_OVERDUE,
                resolvedCompanyId, resolutionId, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingResolution current = requireAccessible(resolvedCompanyId, resolutionId);
        requireStatus(current.getStatus(), MeetingMinutesConstants.RESOLUTION_OVERDUE_MARKABLE_FROM, "标记逾期");
        if (current.getDueDate() == null) {
            throw new ServiceException("未设置要求完成日期，不能标记逾期");
        }
        if (!current.getDueDate().isBefore(LocalDate.now())) {
            throw new ServiceException("要求完成日期未到期，不能标记逾期");
        }
        txService.overdue(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 取消

    @Override
    public void cancel(Long companyId, Long id, MeetingResolutionActionRequest request, String rawKey) {
        MeetingResolutionActionRequest req = request == null ? new MeetingResolutionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resolutionId = ValueFormats.requireId(id, "会议决议ID");
        String reason = MinutesSupport.requireReason(
                MinutesSupport.firstNonBlank(req.getReason(), req.getChangeReason()), "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingMinutesConstants.ACTION_CANCEL,
                resolvedCompanyId, resolutionId, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingResolution current = requireAccessible(resolvedCompanyId, resolutionId);
        requireStatus(current.getStatus(), MeetingMinutesConstants.RESOLUTION_CANCELLABLE_FROM, "取消");
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：访问与校验

    private MeetingResolution requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        Long resolutionId = ValueFormats.requireId(id, "会议决议ID");
        MeetingResolution resolution = resolutionMapper.selectById(resolutionId);
        if (resolution == null || !resolvedCompanyId.equals(resolution.getCompanyId())) {
            throw new ServiceException("会议决议不存在或无权访问");
        }
        return resolution;
    }

    private void requireMeeting(Long companyId, Long meetingId) {
        Long resolvedMeetingId = MinutesSupport.requireId(meetingId, "正式会议");
        MeetingInfo meeting = meetingInfoMapper.selectById(resolvedMeetingId);
        if (meeting == null || !companyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
    }

    private void requireMinutesOfMeeting(Long companyId, Long minutesId, Long meetingId) {
        MeetingMinutes minutes = minutesMapper.selectById(minutesId);
        if (minutes == null || !companyId.equals(minutes.getCompanyId())) {
            throw new ServiceException("来源纪要不存在或无权访问");
        }
        if (!meetingId.equals(minutes.getMeetingId())) {
            throw new ServiceException("来源纪要不属于该会议");
        }
    }

    private static void requireStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException(RESOLUTION_LABEL + "当前状态不允许" + action + "：" + status);
        }
    }

    // ------------------------------------------------------------ 内部：字段归一

    private static ResolutionFields normalizeFields(MeetingResolutionUpsertRequest request) {
        ResolutionFields fields = new ResolutionFields();
        fields.meetingId = MinutesSupport.requireId(request.getMeetingId(), "正式会议");
        fields.minutesId = MinutesSupport.optionalId(request.getMinutesId(), "来源纪要");
        fields.resolutionTitle = MinutesSupport.requireText(request.getResolutionTitle(), "决议标题",
                MeetingMinutesConstants.TITLE_MAX_LEN);
        fields.resolutionContent = MinutesSupport.requireText(request.getResolutionContent(), "决议内容",
                MeetingMinutesConstants.RESOLUTION_CONTENT_MAX_LEN);
        fields.responsibleEmployeeId = MinutesSupport.optionalId(request.getResponsibleEmployeeId(),
                "责任员工ID");
        fields.responsibleDeptId = MinutesSupport.optionalId(request.getResponsibleDeptId(), "责任部门ID");
        fields.plannedStartDate = request.getPlannedStartDate();
        fields.dueDate = request.getDueDate();
        if (fields.plannedStartDate != null && fields.dueDate != null
                && fields.plannedStartDate.isAfter(fields.dueDate)) {
            throw new ServiceException("计划开始日期不能晚于要求完成日期");
        }
        fields.priority = MinutesSupport.normalizeOptional(request.getPriority(),
                MeetingMinutesConstants.RESOLUTION_PRIORITIES, "优先级", null);
        return fields;
    }

    private static void applyFields(MeetingResolution entity, ResolutionFields fields, String priority) {
        entity.setMeetingId(fields.meetingId);
        entity.setMinutesId(fields.minutesId);
        entity.setResolutionTitle(fields.resolutionTitle);
        entity.setResolutionContent(fields.resolutionContent);
        entity.setResponsibleEmployeeId(fields.responsibleEmployeeId);
        entity.setResponsibleDeptId(fields.responsibleDeptId);
        entity.setPlannedStartDate(fields.plannedStartDate);
        entity.setDueDate(fields.dueDate);
        entity.setPriority(priority);
    }

    private static BigDecimal normalizeProgress(BigDecimal progress) {
        if (progress == null) {
            throw new ServiceException("本次进度不能为空");
        }
        if (progress.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("进度百分比不能为负数");
        }
        if (progress.compareTo(PROGRESS_MAX) > 0) {
            throw new ServiceException("进度百分比不能超过 100");
        }
        if (progress.compareTo(PROGRESS_MAX) == 0) {
            throw new ServiceException("进度达到 100% 时请使用完成确认操作");
        }
        if (progress.stripTrailingZeros().scale() > 2) {
            throw new ServiceException("进度百分比最多保留 2 位小数");
        }
        return progress;
    }

    // ------------------------------------------------------------ 内部：指纹与映射

    private static String fingerprintOf(String action, Long companyId, Long resolutionId,
                                        ResolutionFields fields) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MinutesSupport.str(companyId));
        parts.add(MinutesSupport.str(resolutionId));
        parts.add(MinutesSupport.str(fields.meetingId));
        parts.add(MinutesSupport.str(fields.minutesId));
        parts.add(fields.resolutionTitle);
        parts.add(fields.resolutionContent);
        parts.add(MinutesSupport.str(fields.responsibleEmployeeId));
        parts.add(MinutesSupport.str(fields.responsibleDeptId));
        parts.add(MinutesSupport.fp(fields.plannedStartDate));
        parts.add(MinutesSupport.fp(fields.dueDate));
        parts.add(fields.priority);
        return RequestFingerprint.of(parts);
    }

    private static String trackFingerprint(Long companyId, Long resolutionId, BigDecimal progress,
                                           String progressNote, String issueDescription,
                                           String nextAction) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(MeetingMinutesConstants.ACTION_TRACK);
        parts.add(MinutesSupport.str(companyId));
        parts.add(MinutesSupport.str(resolutionId));
        parts.add(ValueFormats.decimal(progress));
        parts.add(progressNote);
        parts.add(issueDescription);
        parts.add(nextAction);
        return RequestFingerprint.of(parts);
    }

    private static String actionFingerprint(String action, Long companyId, Long resolutionId, String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MinutesSupport.str(companyId));
        parts.add(MinutesSupport.str(resolutionId));
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private MeetingResolutionVO toVO(MeetingResolution entity) {
        MeetingResolutionVO vo = new MeetingResolutionVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setResolutionNo(entity.getResolutionNo());
        vo.setMeetingId(ValueFormats.id(entity.getMeetingId()));
        vo.setMinutesId(ValueFormats.id(entity.getMinutesId()));
        vo.setResolutionTitle(entity.getResolutionTitle());
        vo.setResolutionContent(entity.getResolutionContent());
        vo.setResponsibleEmployeeId(ValueFormats.id(entity.getResponsibleEmployeeId()));
        vo.setResponsibleDeptId(ValueFormats.id(entity.getResponsibleDeptId()));
        vo.setPlannedStartDate(MinutesSupport.date(entity.getPlannedStartDate()));
        vo.setDueDate(MinutesSupport.date(entity.getDueDate()));
        vo.setPriority(entity.getPriority());
        vo.setStatus(entity.getStatus());
        vo.setProgressPercent(ValueFormats.decimal(entity.getProgressPercent()));
        vo.setCompletionNote(entity.getCompletionNote());
        vo.setCompletedAt(ValueFormats.dateTime(entity.getCompletedAt()));
        vo.setConfirmedBy(ValueFormats.id(entity.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(entity.getConfirmedAt()));
        vo.setCreatedBy(ValueFormats.id(entity.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(entity.getUpdatedAt()));
        return vo;
    }

    private static MeetingResolutionTrackingVO toTrackingVO(MeetingResolutionTracking entity) {
        MeetingResolutionTrackingVO vo = new MeetingResolutionTrackingVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setResolutionId(ValueFormats.id(entity.getResolutionId()));
        vo.setProgressPercent(ValueFormats.decimal(entity.getProgressPercent()));
        vo.setProgressNote(entity.getProgressNote());
        vo.setIssueDescription(entity.getIssueDescription());
        vo.setNextAction(entity.getNextAction());
        vo.setOperatorId(ValueFormats.id(entity.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(entity.getOperatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        return vo;
    }

    /** 主档归一字段载体（与幂等指纹共用同一组值）。 */
    private static final class ResolutionFields {
        private Long meetingId;
        private Long minutesId;
        private String resolutionTitle;
        private String resolutionContent;
        private Long responsibleEmployeeId;
        private Long responsibleDeptId;
        private LocalDate plannedStartDate;
        private LocalDate dueDate;
        private String priority;
    }
}
