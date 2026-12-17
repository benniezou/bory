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
import com.bory.gad.meeting.core.domain.MeetingNotification;
import com.bory.gad.meeting.core.dto.MeetingNotificationActionRequest;
import com.bory.gad.meeting.core.dto.MeetingNotificationCreateRequest;
import com.bory.gad.meeting.core.dto.MeetingNotificationQuery;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeMapper;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.mapper.MeetingNotificationMapper;
import com.bory.gad.meeting.core.service.IMeetingNotificationService;
import com.bory.gad.meeting.core.vo.MeetingNotificationVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5C 会议通知记录编排（gad_meeting_notification）。
 *
 * <p>仅维护通知记录与发送状态（PENDING → SENT/FAILED/CANCELLED），不执行真实发送；
 * 新建要求所属会议存在且同公司，attendee_id 非空时必须属于该会议（同会议且同公司）；
 * 标记失败必填 failure_reason，标记已发送写 sent_at，取消仅允许 PENDING。
 */
@Service
public class MeetingNotificationServiceImpl implements IMeetingNotificationService {

    private static final String BIZ = MeetingCoreConstants.BIZ_NOTIFICATION;

    private final MeetingNotificationTxService txService;

    private final MeetingNotificationMapper notificationMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final MeetingAttendeeMapper attendeeMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingNotificationServiceImpl(MeetingNotificationTxService txService,
                                          MeetingNotificationMapper notificationMapper,
                                          MeetingInfoMapper meetingInfoMapper,
                                          MeetingAttendeeMapper attendeeMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.notificationMapper = notificationMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.attendeeMapper = attendeeMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingNotificationVO> page(MeetingNotificationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingCoreSupport.requireCompany(query.getCompanyId());
        Long meetingId = MeetingCoreSupport.optionalId(query.getMeetingId(), "会议ID");
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingNotification> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingNotification>lambdaQuery()
                .eq(MeetingNotification::getCompanyId, companyId)
                .eq(meetingId != null, MeetingNotification::getMeetingId, meetingId)
                .eq(StringUtils.hasText(query.getRecipientType()), MeetingNotification::getRecipientType,
                        MeetingCoreSupport.normalizeOptional(query.getRecipientType(),
                                MeetingCoreConstants.NOTIFICATION_RECIPIENT_TYPES, "接收人类型", null))
                .eq(StringUtils.hasText(query.getNotificationType()), MeetingNotification::getNotificationType,
                        MeetingCoreSupport.normalizeOptional(query.getNotificationType(),
                                MeetingCoreConstants.NOTIFICATION_TYPES, "通知类型", null))
                .eq(StringUtils.hasText(query.getChannel()), MeetingNotification::getChannel,
                        MeetingCoreSupport.normalizeOptional(query.getChannel(),
                                MeetingCoreConstants.NOTIFICATION_CHANNELS, "通知渠道", null))
                .eq(StringUtils.hasText(query.getSendStatus()), MeetingNotification::getSendStatus,
                        MeetingCoreSupport.normalizeOptional(query.getSendStatus(),
                                MeetingCoreConstants.NOTIFICATION_SEND_STATUSES, "发送状态", null))
                .orderByDesc(MeetingNotification::getCreatedAt)
                .orderByDesc(MeetingNotification::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingNotification::getRecipientName, kw)
                    .or().like(MeetingNotification::getContentSnapshot, kw));
        }
        IPage<MeetingNotification> source = notificationMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingNotificationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingNotificationVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    // ------------------------------------------------------------ 新增

    @Override
    public String create(MeetingNotificationCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingCoreSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long meetingId = ValueFormats.requireId(request.getMeetingId(), "会议ID");
        Long attendeeId = MeetingCoreSupport.optionalId(request.getAttendeeId(), "参会人员ID");
        String recipientType = MeetingCoreSupport.normalizeRequired(request.getRecipientType(),
                MeetingCoreConstants.NOTIFICATION_RECIPIENT_TYPES, "接收人类型");
        Long recipientId = MeetingCoreSupport.optionalId(request.getRecipientId(), "接收人ID");
        String recipientName = ValueFormats.requireText(request.getRecipientName(), "接收人姓名",
                MeetingCoreConstants.NAME_MAX_LEN);
        String notificationType = MeetingCoreSupport.normalizeRequired(request.getNotificationType(),
                MeetingCoreConstants.NOTIFICATION_TYPES, "通知类型");
        String channel = MeetingCoreSupport.normalizeRequired(request.getChannel(),
                MeetingCoreConstants.NOTIFICATION_CHANNELS, "通知渠道");
        String contentSnapshot = ValueFormats.trimToNull(request.getContentSnapshot(),
                MeetingCoreConstants.CONTENT_MAX_LEN, "通知内容");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_CREATE,
                MeetingCoreSupport.str(companyId), MeetingCoreSupport.str(meetingId),
                MeetingCoreSupport.str(attendeeId), recipientType, MeetingCoreSupport.str(recipientId),
                recipientName, notificationType, channel, contentSnapshot));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireAccessibleMeeting(companyId, meetingId);
        if (attendeeId != null) {
            MeetingAttendee attendee = attendeeMapper.selectById(attendeeId);
            if (attendee == null || !companyId.equals(attendee.getCompanyId())) {
                throw new ServiceException("参会人员不存在或无权访问");
            }
            if (!meetingId.equals(attendee.getMeetingId())) {
                throw new ServiceException("关联的参会人员不属于该会议");
            }
        }
        MeetingNotification notification = new MeetingNotification();
        notification.setCompanyId(companyId);
        notification.setMeetingId(meetingId);
        notification.setAttendeeId(attendeeId);
        notification.setRecipientType(recipientType);
        notification.setRecipientId(recipientId);
        notification.setRecipientName(recipientName);
        notification.setNotificationType(notificationType);
        notification.setChannel(channel);
        notification.setContentSnapshot(contentSnapshot);
        return String.valueOf(txService.create(notification, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void markSent(Long companyId, Long id, MeetingNotificationActionRequest request, String rawKey) {
        MeetingNotificationActionRequest req = request == null ? new MeetingNotificationActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long notificationId = ValueFormats.requireId(id, "会议通知ID");
        String rawReason = MeetingCoreSupport.firstNonBlank(req.getReason(), req.getChangeReason(), req.getRemark());
        String reason = rawReason == null ? MeetingCoreConstants.DEFAULT_NOTIFICATION_SEND_REASON
                : ValueFormats.trimToNull(rawReason, MeetingCoreConstants.CHANGE_REASON_MAX_LEN, "发送说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_SEND,
                MeetingCoreSupport.str(resolvedCompanyId), MeetingCoreSupport.str(notificationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingNotification current = requireAccessible(resolvedCompanyId, notificationId);
        if (!MeetingCoreConstants.SEND_STATUS_PENDING.equals(current.getSendStatus())) {
            throw new ServiceException("会议通知当前状态不允许标记已发送：" + current.getSendStatus());
        }
        txService.markSent(current, reason, operator, key, fingerprint);
    }

    @Override
    public void markFailed(Long companyId, Long id, MeetingNotificationActionRequest request, String rawKey) {
        MeetingNotificationActionRequest req = request == null ? new MeetingNotificationActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long notificationId = ValueFormats.requireId(id, "会议通知ID");
        String failureReason = MeetingCoreSupport.requireReason(MeetingCoreSupport.firstNonBlank(
                req.getFailureReason(), req.getReason(), req.getChangeReason(), req.getRemark()), "失败原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_FAIL,
                MeetingCoreSupport.str(resolvedCompanyId), MeetingCoreSupport.str(notificationId), failureReason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingNotification current = requireAccessible(resolvedCompanyId, notificationId);
        if (!MeetingCoreConstants.SEND_STATUS_PENDING.equals(current.getSendStatus())) {
            throw new ServiceException("会议通知当前状态不允许标记失败：" + current.getSendStatus());
        }
        txService.markFailed(current, failureReason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, MeetingNotificationActionRequest request, String rawKey) {
        MeetingNotificationActionRequest req = request == null ? new MeetingNotificationActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long notificationId = ValueFormats.requireId(id, "会议通知ID");
        String rawReason = MeetingCoreSupport.firstNonBlank(req.getReason(), req.getChangeReason(), req.getRemark());
        String reason = rawReason == null ? MeetingCoreConstants.DEFAULT_NOTIFICATION_CANCEL_REASON
                : ValueFormats.trimToNull(rawReason, MeetingCoreConstants.CHANGE_REASON_MAX_LEN, "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_CANCEL,
                MeetingCoreSupport.str(resolvedCompanyId), MeetingCoreSupport.str(notificationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingNotification current = requireAccessible(resolvedCompanyId, notificationId);
        if (!MeetingCoreConstants.SEND_STATUS_PENDING.equals(current.getSendStatus())) {
            throw new ServiceException("会议通知当前状态不允许取消：" + current.getSendStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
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

    private MeetingNotification requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        Long notificationId = ValueFormats.requireId(id, "会议通知ID");
        MeetingNotification notification = notificationMapper.selectById(notificationId);
        if (notification == null || !resolvedCompanyId.equals(notification.getCompanyId())) {
            throw new ServiceException("会议通知不存在或无权访问");
        }
        return notification;
    }

    private MeetingNotificationVO toVO(MeetingNotification notification) {
        MeetingNotificationVO vo = new MeetingNotificationVO();
        vo.setId(ValueFormats.id(notification.getId()));
        vo.setCompanyId(ValueFormats.id(notification.getCompanyId()));
        vo.setMeetingId(ValueFormats.id(notification.getMeetingId()));
        vo.setAttendeeId(ValueFormats.id(notification.getAttendeeId()));
        vo.setRecipientType(notification.getRecipientType());
        vo.setRecipientId(ValueFormats.id(notification.getRecipientId()));
        vo.setRecipientName(notification.getRecipientName());
        vo.setNotificationType(notification.getNotificationType());
        vo.setChannel(notification.getChannel());
        vo.setContentSnapshot(notification.getContentSnapshot());
        vo.setSendStatus(notification.getSendStatus());
        vo.setSentAt(ValueFormats.dateTime(notification.getSentAt()));
        vo.setFailureReason(notification.getFailureReason());
        vo.setCreatedBy(ValueFormats.id(notification.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(notification.getCreatedAt()));
        return vo;
    }
}
