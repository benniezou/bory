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
import com.bory.gad.meeting.minutes.domain.MeetingMinutesVersion;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesQuery;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesUpsertRequest;
import com.bory.gad.meeting.minutes.mapper.MeetingMinutesMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingMinutesVersionMapper;
import com.bory.gad.meeting.minutes.service.IMeetingMinutesService;
import com.bory.gad.meeting.minutes.vo.MeetingMinutesVO;
import com.bory.gad.meeting.minutes.vo.MeetingMinutesVersionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5E 会议纪要编排（gad_meeting_minutes / gad_meeting_minutes_version）。
 *
 * <p>纪要编号由 {@code BusinessNumberGenerator.next("GAD_MEETING_MINUTES", null)} 自动发放（GAD-MM 前缀），
 * 手工传入 minutesNo 直接拒绝；纪要所属会议须存在且同公司。
 *
 * <p>状态机：DRAFT →(confirm，确认人不得为记录人) CONFIRMED →(publish) PUBLISHED →(archive) ARCHIVED。
 * 05.7 #6：版本历史只追加——新建写 v1 全量快照，每次修订（含 CONFIRMED/PUBLISHED 修订）版本号 +1
 * 并插入新版本行，原版本行不更新不删除；修订后回到 DRAFT 并清空确认/发布字段，需重新确认发布；
 * ARCHIVED 终态禁止编辑。
 */
@Service
public class MeetingMinutesServiceImpl implements IMeetingMinutesService {

    private static final String BIZ = MeetingMinutesConstants.BIZ_MINUTES;

    private static final String MINUTES_LABEL = "GAD会议纪要";

    private static final int MINUTES_CONTENT_MAX_LEN = 20000;

    private final MeetingMinutesTxService txService;

    private final MeetingMinutesMapper minutesMapper;

    private final MeetingMinutesVersionMapper versionMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingMinutesServiceImpl(MeetingMinutesTxService txService,
                                     MeetingMinutesMapper minutesMapper,
                                     MeetingMinutesVersionMapper versionMapper,
                                     MeetingInfoMapper meetingInfoMapper,
                                     BusinessNumberGenerator numberGenerator,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.minutesMapper = minutesMapper;
        this.versionMapper = versionMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingMinutesVO> page(MeetingMinutesQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MinutesSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingMinutes> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingMinutes>lambdaQuery()
                .eq(MeetingMinutes::getCompanyId, companyId)
                .eq(query.getMeetingId() != null, MeetingMinutes::getMeetingId,
                        MinutesSupport.optionalId(query.getMeetingId(), "正式会议ID"))
                .eq(StringUtils.hasText(query.getStatus()), MeetingMinutes::getStatus,
                        MinutesSupport.normalizeOptional(query.getStatus(),
                                MeetingMinutesConstants.MINUTES_STATUSES, "纪要状态", null))
                .eq(query.getRecorderId() != null, MeetingMinutes::getRecorderId,
                        MinutesSupport.optionalId(query.getRecorderId(), "记录人ID"))
                .orderByDesc(MeetingMinutes::getCreatedAt)
                .orderByDesc(MeetingMinutes::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingMinutes::getMinutesNo, kw)
                    .or().like(MeetingMinutes::getMinutesTitle, kw));
        }
        IPage<MeetingMinutes> source = minutesMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingMinutesVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingMinutesVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    @Override
    public List<MeetingMinutesVersionVO> versions(Long companyId, Long id, Integer versionNo) {
        MeetingMinutes current = requireAccessible(companyId, id);
        Integer resolvedVersion = MinutesSupport.optionalPositive(versionNo, "版本号");
        List<MeetingMinutesVersion> versions = versionMapper.selectList(
                Wrappers.<MeetingMinutesVersion>lambdaQuery()
                        .eq(MeetingMinutesVersion::getMinutesId, current.getId())
                        .eq(resolvedVersion != null, MeetingMinutesVersion::getVersionNo, resolvedVersion)
                        .orderByDesc(MeetingMinutesVersion::getVersionNo)
                        .orderByDesc(MeetingMinutesVersion::getId));
        List<MeetingMinutesVersionVO> result = new ArrayList<>();
        if (versions != null) {
            for (MeetingMinutesVersion version : versions) {
                result.add(toVersionVO(version));
            }
        }
        return result;
    }

    // ------------------------------------------------------------ 新建 / 修订

    @Override
    public String create(MeetingMinutesUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MinutesSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        MinutesSupport.rejectManualNumber(request.getMinutesNo(), "纪要编号");
        MinutesFields fields = normalizeFields(request);
        String changeReason = MinutesSupport.textOrNull(request.getChangeReason(),
                MeetingMinutesConstants.CHANGE_REASON_MAX_LEN, "修改原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingMinutesConstants.ACTION_CREATE, companyId, null,
                fields, changeReason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireMeeting(companyId, fields.meetingId);
        String minutesNo = numberGenerator.next(MeetingMinutesConstants.NUMBER_MINUTES, null);
        if (!StringUtils.hasText(minutesNo)) {
            throw new ServiceException("纪要编号生成失败");
        }
        MeetingMinutes entity = new MeetingMinutes();
        entity.setCompanyId(companyId);
        entity.setMinutesNo(minutesNo.trim());
        entity.setMeetingId(fields.meetingId);
        entity.setMinutesTitle(fields.minutesTitle);
        entity.setMinutesContent(fields.minutesContent);
        entity.setRecorderId(fields.recorderId == null ? operator.getOperatorId() : fields.recorderId);
        entity.setRecordedAt(fields.recordedAt);
        return String.valueOf(txService.create(entity, changeReason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingMinutesUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MinutesSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long minutesId = ValueFormats.requireId(id, "会议纪要ID");
        MinutesSupport.rejectManualNumber(request.getMinutesNo(), "纪要编号");
        MinutesFields fields = normalizeFields(request);
        String changeReason = MinutesSupport.textOrNull(request.getChangeReason(),
                MeetingMinutesConstants.CHANGE_REASON_MAX_LEN, "修改原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingMinutesConstants.ACTION_UPDATE, companyId, minutesId,
                fields, changeReason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingMinutes current = requireAccessible(companyId, minutesId);
        if (!fields.meetingId.equals(current.getMeetingId())) {
            throw new ServiceException("会议纪要不允许变更所属会议");
        }
        requireStatus(current.getStatus(), MeetingMinutesConstants.MINUTES_EDITABLE_STATUSES, "编辑");
        MeetingMinutes patch = new MeetingMinutes();
        patch.setMinutesTitle(fields.minutesTitle);
        patch.setMinutesContent(fields.minutesContent);
        patch.setRecorderId(fields.recorderId == null ? current.getRecorderId() : fields.recorderId);
        patch.setRecordedAt(fields.recordedAt == null ? current.getRecordedAt() : fields.recordedAt);
        txService.update(current, patch, changeReason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void confirm(Long companyId, Long id, MeetingMinutesActionRequest request, String rawKey) {
        MeetingMinutesActionRequest req = request == null ? new MeetingMinutesActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long minutesId = ValueFormats.requireId(id, "会议纪要ID");
        String reason = MinutesSupport.textOrNull(req.getReason(),
                MeetingMinutesConstants.REASON_MAX_LEN, "确认说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingMinutesConstants.ACTION_CONFIRM,
                resolvedCompanyId, minutesId, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingMinutes current = requireAccessible(resolvedCompanyId, minutesId);
        requireStatus(current.getStatus(), MeetingMinutesConstants.MINUTES_CONFIRMABLE_FROM, "确认");
        if (operator.getOperatorId().equals(current.getRecorderId())) {
            throw new ServiceException("确认人不得为纪要记录人");
        }
        txService.confirm(current, reason, operator, key, fingerprint);
    }

    @Override
    public void publish(Long companyId, Long id, MeetingMinutesActionRequest request, String rawKey) {
        MeetingMinutesActionRequest req = request == null ? new MeetingMinutesActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long minutesId = ValueFormats.requireId(id, "会议纪要ID");
        String reason = MinutesSupport.textOrNull(req.getReason(),
                MeetingMinutesConstants.REASON_MAX_LEN, "发布说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingMinutesConstants.ACTION_PUBLISH,
                resolvedCompanyId, minutesId, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingMinutes current = requireAccessible(resolvedCompanyId, minutesId);
        requireStatus(current.getStatus(), MeetingMinutesConstants.MINUTES_PUBLISHABLE_FROM, "发布");
        txService.publish(current, reason, operator, key, fingerprint);
    }

    @Override
    public void archive(Long companyId, Long id, MeetingMinutesActionRequest request, String rawKey) {
        MeetingMinutesActionRequest req = request == null ? new MeetingMinutesActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long minutesId = ValueFormats.requireId(id, "会议纪要ID");
        String reason = MinutesSupport.textOrNull(req.getReason(),
                MeetingMinutesConstants.REASON_MAX_LEN, "归档说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingMinutesConstants.ACTION_ARCHIVE,
                resolvedCompanyId, minutesId, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingMinutes current = requireAccessible(resolvedCompanyId, minutesId);
        requireStatus(current.getStatus(), MeetingMinutesConstants.MINUTES_ARCHIVABLE_FROM, "归档");
        txService.archive(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：访问与校验

    private MeetingMinutes requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        Long minutesId = ValueFormats.requireId(id, "会议纪要ID");
        MeetingMinutes minutes = minutesMapper.selectById(minutesId);
        if (minutes == null || !resolvedCompanyId.equals(minutes.getCompanyId())) {
            throw new ServiceException("会议纪要不存在或无权访问");
        }
        return minutes;
    }

    private void requireMeeting(Long companyId, Long meetingId) {
        Long resolvedMeetingId = MinutesSupport.requireId(meetingId, "正式会议");
        MeetingInfo meeting = meetingInfoMapper.selectById(resolvedMeetingId);
        if (meeting == null || !companyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
    }

    private static void requireStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException(MINUTES_LABEL + "当前状态不允许" + action + "：" + status);
        }
    }

    // ------------------------------------------------------------ 内部：字段归一

    private static MinutesFields normalizeFields(MeetingMinutesUpsertRequest request) {
        MinutesFields fields = new MinutesFields();
        fields.meetingId = MinutesSupport.requireId(request.getMeetingId(), "正式会议");
        fields.minutesTitle = MinutesSupport.requireText(request.getMinutesTitle(), "纪要标题",
                MeetingMinutesConstants.TITLE_MAX_LEN);
        fields.minutesContent = MinutesSupport.textOrNull(request.getMinutesContent(),
                MINUTES_CONTENT_MAX_LEN, "纪要正文");
        fields.recorderId = MinutesSupport.optionalId(request.getRecorderId(), "记录人ID");
        fields.recordedAt = request.getRecordedAt();
        return fields;
    }

    // ------------------------------------------------------------ 内部：指纹与映射

    private static String fingerprintOf(String action, Long companyId, Long minutesId,
                                        MinutesFields fields, String changeReason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MinutesSupport.str(companyId));
        parts.add(MinutesSupport.str(minutesId));
        parts.add(MinutesSupport.str(fields.meetingId));
        parts.add(fields.minutesTitle);
        parts.add(fields.minutesContent);
        parts.add(MinutesSupport.str(fields.recorderId));
        parts.add(MinutesSupport.fp(fields.recordedAt));
        parts.add(changeReason);
        return RequestFingerprint.of(parts);
    }

    private static String actionFingerprint(String action, Long companyId, Long minutesId, String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MinutesSupport.str(companyId));
        parts.add(MinutesSupport.str(minutesId));
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private MeetingMinutesVO toVO(MeetingMinutes entity) {
        MeetingMinutesVO vo = new MeetingMinutesVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setMinutesNo(entity.getMinutesNo());
        vo.setMeetingId(ValueFormats.id(entity.getMeetingId()));
        vo.setMinutesTitle(entity.getMinutesTitle());
        vo.setMinutesContent(entity.getMinutesContent());
        vo.setRecorderId(ValueFormats.id(entity.getRecorderId()));
        vo.setRecordedAt(ValueFormats.dateTime(entity.getRecordedAt()));
        vo.setVersionNo(entity.getVersionNo());
        vo.setStatus(entity.getStatus());
        vo.setConfirmedBy(ValueFormats.id(entity.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(entity.getConfirmedAt()));
        vo.setPublishedAt(ValueFormats.dateTime(entity.getPublishedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(entity.getUpdatedAt()));
        return vo;
    }

    private static MeetingMinutesVersionVO toVersionVO(MeetingMinutesVersion version) {
        MeetingMinutesVersionVO vo = new MeetingMinutesVersionVO();
        vo.setId(ValueFormats.id(version.getId()));
        vo.setMinutesId(ValueFormats.id(version.getMinutesId()));
        vo.setVersionNo(version.getVersionNo());
        vo.setContentSnapshot(version.getContentSnapshot());
        vo.setChangeReason(version.getChangeReason());
        vo.setOperatorId(ValueFormats.id(version.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(version.getOperatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(version.getCreatedAt()));
        return vo;
    }

    /** 主档归一字段载体（与幂等指纹共用同一组值）。 */
    private static final class MinutesFields {
        private Long meetingId;
        private String minutesTitle;
        private String minutesContent;
        private Long recorderId;
        private LocalDateTime recordedAt;
    }
}
