package com.bory.gad.meeting.room.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomOpening;
import com.bory.gad.meeting.room.dto.MeetingRoomOpeningQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomOpeningUpsertRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomOpeningMapper;
import com.bory.gad.meeting.room.service.IMeetingRoomOpeningService;
import com.bory.gad.meeting.room.vo.MeetingRoomOpeningVO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 会议室常规开放时段编排（gad_meeting_room_opening）。
 *
 * <p>表无 company_id 列，读写均按所属会议室归属隔离。星期 1-7；start_time &lt; end_time；
 * effective_from &lt;= effective_to（空视为无界）；同一会议室同一星期内时间区间重叠且生效区间重叠的时段不允许重复。
 */
@Service
public class MeetingRoomOpeningServiceImpl implements IMeetingRoomOpeningService {

    private static final String BIZ = MeetingRoomOpeningTxService.BIZ;

    private final MeetingRoomOpeningTxService txService;

    private final MeetingRoomOpeningMapper openingMapper;

    private final MeetingRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingRoomOpeningServiceImpl(MeetingRoomOpeningTxService txService,
                                         MeetingRoomOpeningMapper openingMapper,
                                         MeetingRoomMapper roomMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.openingMapper = openingMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<MeetingRoomOpeningVO> page(MeetingRoomOpeningQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingRoomSupport.requireCompany(query.getCompanyId());
        if (query.getWeekday() != null && (query.getWeekday() < MeetingRoomConstants.WEEKDAY_MIN
                || query.getWeekday() > MeetingRoomConstants.WEEKDAY_MAX)) {
            throw new ServiceException("星期必须在 1-7 之间");
        }
        if (query.getIsOpen() != null) {
            MeetingRoomSupport.flag(query.getIsOpen(), 1, "是否开放");
        }
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingRoomOpening> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingRoomOpening>lambdaQuery()
                .eq(query.getWeekday() != null, MeetingRoomOpening::getWeekday, query.getWeekday())
                .eq(query.getIsOpen() != null, MeetingRoomOpening::getIsOpen, query.getIsOpen())
                .orderByAsc(MeetingRoomOpening::getWeekday)
                .orderByAsc(MeetingRoomOpening::getStartTime)
                .orderByAsc(MeetingRoomOpening::getId);
        if (query.getRoomId() != null) {
            requireRoom(companyId, query.getRoomId(), false);
            wrapper.eq(MeetingRoomOpening::getRoomId, query.getRoomId());
        } else {
            List<Long> roomIds = companyRoomIds(companyId);
            if (roomIds.isEmpty()) {
                return new Page<>(pageNum, pageSize, 0);
            }
            wrapper.in(MeetingRoomOpening::getRoomId, roomIds);
        }
        IPage<MeetingRoomOpening> source = openingMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingRoomOpeningVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public String create(MeetingRoomOpeningUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        Long roomId = ValueFormats.requireId(request.getRoomId(), "会议室ID");
        OpeningFields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_CREATE,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(roomId),
                MeetingRoomSupport.str(fields.weekday), MeetingRoomSupport.time(fields.startTime),
                MeetingRoomSupport.time(fields.endTime), MeetingRoomSupport.date(fields.effectiveFrom),
                MeetingRoomSupport.date(fields.effectiveTo), MeetingRoomSupport.str(fields.isOpen), fields.remark));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingRoom room = requireRoom(companyId, roomId, true);
        requireNoOverlap(roomId, fields.weekday, fields.startTime, fields.endTime,
                fields.effectiveFrom, fields.effectiveTo, null);
        MeetingRoomOpening opening = new MeetingRoomOpening();
        opening.setRoomId(roomId);
        opening.setWeekday(fields.weekday);
        opening.setStartTime(fields.startTime);
        opening.setEndTime(fields.endTime);
        opening.setEffectiveFrom(fields.effectiveFrom);
        opening.setEffectiveTo(fields.effectiveTo);
        opening.setIsOpen(fields.isOpen);
        opening.setRemark(fields.remark);
        return String.valueOf(txService.create(opening, room, operator, key, fingerprint));
    }

    @Override
    public void update(MeetingRoomOpeningUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        Long openingId = ValueFormats.requireId(request.getId(), "开放时段ID");
        if (request.getRoomId() != null) {
            ValueFormats.requireId(request.getRoomId(), "会议室ID");
        }
        OpeningFields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_UPDATE,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(openingId),
                MeetingRoomSupport.str(request.getRoomId()), MeetingRoomSupport.str(fields.weekday),
                MeetingRoomSupport.time(fields.startTime), MeetingRoomSupport.time(fields.endTime),
                MeetingRoomSupport.date(fields.effectiveFrom), MeetingRoomSupport.date(fields.effectiveTo),
                MeetingRoomSupport.str(fields.isOpen), fields.remark));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomOpening current = openingMapper.selectById(openingId);
        if (current == null) {
            throw new ServiceException("会议室开放时段不存在或无权访问");
        }
        MeetingRoom room = roomMapper.selectById(current.getRoomId());
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室开放时段不存在或无权访问");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        if (request.getRoomId() != null && !request.getRoomId().equals(current.getRoomId())) {
            throw new ServiceException("开放时段不允许跨会议室调整");
        }
        requireNoOverlap(current.getRoomId(), fields.weekday, fields.startTime, fields.endTime,
                fields.effectiveFrom, fields.effectiveTo, openingId);
        MeetingRoomOpening patch = new MeetingRoomOpening();
        patch.setWeekday(fields.weekday);
        patch.setStartTime(fields.startTime);
        patch.setEndTime(fields.endTime);
        patch.setEffectiveFrom(fields.effectiveFrom);
        patch.setEffectiveTo(fields.effectiveTo);
        patch.setIsOpen(fields.isOpen);
        patch.setRemark(fields.remark);
        txService.update(current, patch, room, operator, key, fingerprint);
    }

    @Override
    public void delete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long openingId = ValueFormats.requireId(id, "开放时段ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_DELETE,
                MeetingRoomSupport.str(resolvedCompanyId), MeetingRoomSupport.str(openingId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomOpening current = openingMapper.selectById(openingId);
        if (current == null) {
            throw new ServiceException("会议室开放时段不存在或无权访问");
        }
        MeetingRoom room = roomMapper.selectById(current.getRoomId());
        if (room == null || !resolvedCompanyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室开放时段不存在或无权访问");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        txService.delete(current, room, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private MeetingRoom requireRoom(Long companyId, Long roomId, boolean write) {
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long resolvedRoomId = ValueFormats.requireId(roomId, "会议室ID");
        MeetingRoom room = roomMapper.selectById(resolvedRoomId);
        if (room == null || !resolvedCompanyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return room;
    }

    private void requireNoOverlap(Long roomId, Integer weekday, LocalTime startTime, LocalTime endTime,
                                  LocalDate effectiveFrom, LocalDate effectiveTo, Long excludeId) {
        List<MeetingRoomOpening> existingList = openingMapper.selectList(Wrappers.<MeetingRoomOpening>lambdaQuery()
                .eq(MeetingRoomOpening::getRoomId, roomId)
                .eq(MeetingRoomOpening::getWeekday, weekday)
                .ne(excludeId != null, MeetingRoomOpening::getId, excludeId));
        if (existingList == null) {
            return;
        }
        for (MeetingRoomOpening existing : existingList) {
            if (existing == null) {
                continue;
            }
            if (!timeOverlap(existing.getStartTime(), existing.getEndTime(), startTime, endTime)) {
                continue;
            }
            if (!effectiveOverlap(existing.getEffectiveFrom(), existing.getEffectiveTo(), effectiveFrom, effectiveTo)) {
                continue;
            }
            throw new ServiceException("该会议室同一星期的开放时段存在重叠");
        }
    }

    private static boolean timeOverlap(LocalTime aStart, LocalTime aEnd, LocalTime bStart, LocalTime bEnd) {
        if (aStart == null || aEnd == null || bStart == null || bEnd == null) {
            return false;
        }
        return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
    }

    private static boolean effectiveOverlap(LocalDate aFrom, LocalDate aTo, LocalDate bFrom, LocalDate bTo) {
        boolean bStartsBeforeAEnds = aTo == null || bFrom == null || !bFrom.isAfter(aTo);
        boolean aStartsBeforeBEnds = bTo == null || aFrom == null || !aFrom.isAfter(bTo);
        return bStartsBeforeAEnds && aStartsBeforeBEnds;
    }

    private List<Long> companyRoomIds(Long companyId) {
        List<MeetingRoom> rooms = roomMapper.selectList(Wrappers.<MeetingRoom>lambdaQuery()
                .select(MeetingRoom::getId)
                .eq(MeetingRoom::getCompanyId, companyId));
        List<Long> ids = new ArrayList<>();
        if (rooms == null) {
            return ids;
        }
        for (MeetingRoom room : rooms) {
            if (room != null && room.getId() != null) {
                ids.add(room.getId());
            }
        }
        return ids;
    }

    private static OpeningFields normalizeFields(MeetingRoomOpeningUpsertRequest request) {
        OpeningFields fields = new OpeningFields();
        Integer weekday = request.getWeekday();
        if (weekday == null) {
            throw new ServiceException("星期不能为空");
        }
        if (weekday < MeetingRoomConstants.WEEKDAY_MIN || weekday > MeetingRoomConstants.WEEKDAY_MAX) {
            throw new ServiceException("星期必须在 1-7 之间");
        }
        fields.weekday = weekday;
        if (request.getStartTime() == null) {
            throw new ServiceException("开放开始时间不能为空");
        }
        if (request.getEndTime() == null) {
            throw new ServiceException("开放结束时间不能为空");
        }
        if (!request.getStartTime().isBefore(request.getEndTime())) {
            throw new ServiceException("开放开始时间必须早于结束时间");
        }
        fields.startTime = request.getStartTime();
        fields.endTime = request.getEndTime();
        if (request.getEffectiveFrom() != null && request.getEffectiveTo() != null
                && request.getEffectiveFrom().isAfter(request.getEffectiveTo())) {
            throw new ServiceException("生效开始日期不能晚于失效日期");
        }
        fields.effectiveFrom = request.getEffectiveFrom();
        fields.effectiveTo = request.getEffectiveTo();
        fields.isOpen = MeetingRoomSupport.flag(request.getIsOpen(), 1, "是否开放");
        fields.remark = ValueFormats.trimToNull(request.getRemark(), MeetingRoomConstants.REMARK_MAX_LEN, "备注");
        return fields;
    }

    private MeetingRoomOpeningVO toVO(MeetingRoomOpening opening) {
        MeetingRoomOpeningVO vo = new MeetingRoomOpeningVO();
        vo.setId(ValueFormats.id(opening.getId()));
        vo.setRoomId(ValueFormats.id(opening.getRoomId()));
        vo.setWeekday(opening.getWeekday());
        vo.setStartTime(MeetingRoomSupport.time(opening.getStartTime()));
        vo.setEndTime(MeetingRoomSupport.time(opening.getEndTime()));
        vo.setEffectiveFrom(MeetingRoomSupport.date(opening.getEffectiveFrom()));
        vo.setEffectiveTo(MeetingRoomSupport.date(opening.getEffectiveTo()));
        vo.setIsOpen(opening.getIsOpen());
        vo.setRemark(opening.getRemark());
        vo.setCreatedAt(MeetingRoomSupport.dateTime(opening.getCreatedAt()));
        return vo;
    }

    private static final class OpeningFields {
        private Integer weekday;
        private LocalTime startTime;
        private LocalTime endTime;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private Integer isOpen;
        private String remark;
    }
}
