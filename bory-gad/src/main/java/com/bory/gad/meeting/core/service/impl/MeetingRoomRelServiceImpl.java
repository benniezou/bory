package com.bory.gad.meeting.core.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.domain.MeetingRoomRel;
import com.bory.gad.meeting.core.dto.MeetingRoomRelQuery;
import com.bory.gad.meeting.core.dto.MeetingRoomRelUpsertRequest;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.mapper.MeetingRoomRelMapper;
import com.bory.gad.meeting.core.service.IMeetingRoomRelService;
import com.bory.gad.meeting.core.vo.MeetingRoomRelVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5C 会议会议室关联编排（gad_meeting_room_rel）。
 *
 * <p>一场会议可关联多个会议室（usage_type=MAIN/BRANCH/WAITING/OTHER）；仅当所属会议状态不为
 * CANCELLED/COMPLETED 时允许新增/编辑/移除；会议室快照与时段冲突校验在写事务内完成。
 */
@Service
public class MeetingRoomRelServiceImpl implements IMeetingRoomRelService {

    private static final String BIZ = MeetingCoreConstants.BIZ_ROOM_REL;

    private final MeetingRoomRelTxService txService;

    private final MeetingRoomRelMapper roomRelMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingRoomRelServiceImpl(MeetingRoomRelTxService txService,
                                     MeetingRoomRelMapper roomRelMapper,
                                     MeetingInfoMapper meetingInfoMapper,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.roomRelMapper = roomRelMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public List<MeetingRoomRelVO> list(MeetingRoomRelQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingCoreSupport.requireCompany(query.getCompanyId());
        Long meetingId = ValueFormats.requireId(query.getMeetingId(), "会议ID");
        requireAccessibleMeeting(companyId, meetingId);
        String usageType = MeetingCoreSupport.normalizeOptional(query.getUsageType(),
                MeetingCoreConstants.ROOM_USAGE_TYPES, "会议室使用类型", null);
        Long roomId = MeetingCoreSupport.optionalId(query.getRoomId(), "会议室ID");
        List<MeetingRoomRel> rows = roomRelMapper.selectList(Wrappers.<MeetingRoomRel>lambdaQuery()
                .eq(MeetingRoomRel::getMeetingId, meetingId)
                .eq(usageType != null, MeetingRoomRel::getUsageType, usageType)
                .eq(roomId != null, MeetingRoomRel::getRoomId, roomId)
                .orderByAsc(MeetingRoomRel::getStartAt)
                .orderByAsc(MeetingRoomRel::getId));
        if (rows == null) {
            return new ArrayList<>();
        }
        return rows.stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public MeetingRoomRelVO detail(Long companyId, Long id) {
        return toVO(requireAccessibleRel(companyId, id));
    }

    // ------------------------------------------------------------ 新建 / 编辑 / 移除

    @Override
    public String create(MeetingRoomRelUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingCoreSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long meetingId = ValueFormats.requireId(request.getMeetingId(), "会议ID");
        MeetingRoomRel fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingCoreConstants.ACTION_CREATE, companyId, null, meetingId, fields);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingInfo meeting = requireAccessibleMeeting(companyId, meetingId);
        requireRelAllowed(meeting.getStatus(), "新增");
        MeetingRoomRel rel = new MeetingRoomRel();
        rel.setMeetingId(meetingId);
        rel.setRoomId(fields.getRoomId());
        rel.setLayoutId(fields.getLayoutId());
        rel.setUsageType(fields.getUsageType());
        rel.setStartAt(fields.getStartAt());
        rel.setEndAt(fields.getEndAt());
        return String.valueOf(txService.create(meeting, rel, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingRoomRelUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingCoreSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long relId = ValueFormats.requireId(id, "会议会议室关联ID");
        MeetingRoomRel fields = normalizeFields(request);
        Long requestMeetingId = MeetingCoreSupport.optionalId(request.getMeetingId(), "会议ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingCoreConstants.ACTION_UPDATE, companyId, relId,
                requestMeetingId, fields);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomRel existing = requireAccessibleRel(companyId, relId);
        if (requestMeetingId != null && !requestMeetingId.equals(existing.getMeetingId())) {
            throw new ServiceException("会议会议室关联不允许变更所属会议");
        }
        MeetingInfo meeting = requireAccessibleMeeting(companyId, existing.getMeetingId());
        requireRelAllowed(meeting.getStatus(), "编辑");
        MeetingRoomRel patch = new MeetingRoomRel();
        patch.setRoomId(fields.getRoomId());
        patch.setLayoutId(fields.getLayoutId());
        patch.setUsageType(fields.getUsageType());
        patch.setStartAt(fields.getStartAt());
        patch.setEndAt(fields.getEndAt());
        txService.update(meeting, existing, patch, operator, key, fingerprint);
    }

    @Override
    public void remove(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long relId = ValueFormats.requireId(id, "会议会议室关联ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingCoreConstants.ACTION_REMOVE,
                MeetingCoreSupport.str(resolvedCompanyId), MeetingCoreSupport.str(relId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomRel existing = requireAccessibleRel(resolvedCompanyId, relId);
        MeetingInfo meeting = requireAccessibleMeeting(resolvedCompanyId, existing.getMeetingId());
        requireRelAllowed(meeting.getStatus(), "移除");
        txService.remove(meeting, existing, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private MeetingInfo requireAccessibleMeeting(Long companyId, Long meetingId) {
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        MeetingInfo meeting = meetingInfoMapper.selectById(meetingId);
        if (meeting == null || !resolvedCompanyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
        return meeting;
    }

    private MeetingRoomRel requireAccessibleRel(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingCoreSupport.requireCompany(companyId);
        Long relId = ValueFormats.requireId(id, "会议会议室关联ID");
        MeetingRoomRel rel = roomRelMapper.selectById(relId);
        if (rel == null) {
            throw new ServiceException("会议会议室关联不存在或无权访问");
        }
        MeetingInfo meeting = meetingInfoMapper.selectById(rel.getMeetingId());
        if (meeting == null || !resolvedCompanyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("会议会议室关联不存在或无权访问");
        }
        return rel;
    }

    private static void requireRelAllowed(String meetingStatus, String action) {
        if (meetingStatus != null
                && MeetingCoreConstants.ROOM_REL_LOCKED_MEETING_STATUSES.contains(meetingStatus)) {
            throw new ServiceException("正式会议当前状态不允许" + action + "会议室关联：" + meetingStatus);
        }
    }

    private static MeetingRoomRel normalizeFields(MeetingRoomRelUpsertRequest request) {
        MeetingRoomRel fields = new MeetingRoomRel();
        fields.setRoomId(ValueFormats.requireId(request.getRoomId(), "会议室ID"));
        fields.setLayoutId(MeetingCoreSupport.optionalId(request.getLayoutId(), "布局ID"));
        fields.setUsageType(MeetingCoreSupport.normalizeOptional(request.getUsageType(),
                MeetingCoreConstants.ROOM_USAGE_TYPES, "会议室使用类型",
                MeetingCoreConstants.ROOM_USAGE_TYPE_MAIN));
        MeetingCoreSupport.requireTimeRange(request.getStartAt(), request.getEndAt(),
                "会议室使用开始时间", "会议室使用结束时间");
        fields.setStartAt(request.getStartAt());
        fields.setEndAt(request.getEndAt());
        return fields;
    }

    private static String fingerprintOf(String action, Long companyId, Long relId, Long meetingId,
                                        MeetingRoomRel fields) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, MeetingCoreSupport.str(companyId),
                MeetingCoreSupport.str(relId), MeetingCoreSupport.str(meetingId),
                MeetingCoreSupport.str(fields.getRoomId()), MeetingCoreSupport.str(fields.getLayoutId()),
                fields.getUsageType(), MeetingCoreSupport.fp(fields.getStartAt()),
                MeetingCoreSupport.fp(fields.getEndAt())));
    }

    private MeetingRoomRelVO toVO(MeetingRoomRel rel) {
        MeetingRoomRelVO vo = new MeetingRoomRelVO();
        vo.setId(ValueFormats.id(rel.getId()));
        vo.setMeetingId(ValueFormats.id(rel.getMeetingId()));
        vo.setRoomId(ValueFormats.id(rel.getRoomId()));
        vo.setLayoutId(ValueFormats.id(rel.getLayoutId()));
        vo.setUsageType(rel.getUsageType());
        vo.setStartAt(ValueFormats.dateTime(rel.getStartAt()));
        vo.setEndAt(ValueFormats.dateTime(rel.getEndAt()));
        vo.setRoomNameSnapshot(rel.getRoomNameSnapshot());
        vo.setLocationSnapshot(ValueFormats.id(rel.getLocationSnapshot()));
        vo.setCapacitySnapshot(rel.getCapacitySnapshot());
        vo.setCreatedAt(ValueFormats.dateTime(rel.getCreatedAt()));
        return vo;
    }
}
