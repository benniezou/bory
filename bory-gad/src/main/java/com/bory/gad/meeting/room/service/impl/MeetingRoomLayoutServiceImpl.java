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
import com.bory.gad.meeting.room.domain.MeetingRoomLayout;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomLayoutQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomLayoutUpsertRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomLayoutMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.service.IMeetingRoomLayoutService;
import com.bory.gad.meeting.room.vo.MeetingRoomLayoutVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 会议室座位布局编排（gad_meeting_room_layout）。
 *
 * <p>布局表无 company_id 列，读写均先按请求公司校验所属会议室归属；布局编码同会议室唯一，
 * 默认布局互斥；layout_type 取 THEATER/CLASSROOM/U_SHAPE/BOARDROOM/ROUND/OTHER，layout_config 需为合法 JSON。
 */
@Service
public class MeetingRoomLayoutServiceImpl implements IMeetingRoomLayoutService {

    private static final String BIZ = MeetingRoomLayoutTxService.BIZ;

    private final MeetingRoomLayoutTxService txService;

    private final MeetingRoomLayoutMapper layoutMapper;

    private final MeetingRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingRoomLayoutServiceImpl(MeetingRoomLayoutTxService txService,
                                        MeetingRoomLayoutMapper layoutMapper,
                                        MeetingRoomMapper roomMapper,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.layoutMapper = layoutMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<MeetingRoomLayoutVO> page(MeetingRoomLayoutQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingRoomSupport.requireCompany(query.getCompanyId());
        String layoutType = MeetingRoomSupport.normalizeOptionalOrNull(query.getLayoutType(),
                MeetingRoomConstants.LAYOUT_TYPES, "布局类型");
        String status = MeetingRoomSupport.normalizeOptionalOrNull(query.getStatus(),
                MeetingRoomConstants.CONFIG_STATUSES, "布局状态");
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingRoomLayout> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingRoomLayout>lambdaQuery()
                .eq(layoutType != null, MeetingRoomLayout::getLayoutType, layoutType)
                .eq(status != null, MeetingRoomLayout::getStatus, status)
                .orderByDesc(MeetingRoomLayout::getCreatedAt)
                .orderByDesc(MeetingRoomLayout::getId);
        if (query.getRoomId() != null) {
            requireRoom(companyId, query.getRoomId(), false);
            wrapper.eq(MeetingRoomLayout::getRoomId, query.getRoomId());
        } else {
            List<Long> roomIds = companyRoomIds(companyId);
            if (roomIds.isEmpty()) {
                return new Page<>(pageNum, pageSize, 0);
            }
            wrapper.in(MeetingRoomLayout::getRoomId, roomIds);
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingRoomLayout::getLayoutCode, kw)
                    .or().like(MeetingRoomLayout::getLayoutName, kw));
        }
        IPage<MeetingRoomLayout> source = layoutMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingRoomLayoutVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingRoomLayoutVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long layoutId = ValueFormats.requireId(id, "布局ID");
        MeetingRoomLayout layout = layoutMapper.selectById(layoutId);
        if (layout == null) {
            throw new ServiceException("会议室布局不存在或无权访问");
        }
        MeetingRoom room = roomMapper.selectById(layout.getRoomId());
        if (room == null || !resolvedCompanyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室布局不存在或无权访问");
        }
        return toVO(layout);
    }

    @Override
    public String create(MeetingRoomLayoutUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        Long roomId = ValueFormats.requireId(request.getRoomId(), "会议室ID");
        LayoutFields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_CREATE,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(roomId), fields.layoutCode,
                fields.layoutName, fields.layoutType, MeetingRoomSupport.str(fields.seatCount),
                MeetingRoomSupport.str(fields.layoutConfig), MeetingRoomSupport.str(fields.isDefault)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingRoom room = requireRoom(companyId, roomId, true);
        requireCodeUnique(roomId, fields.layoutCode, null);
        MeetingRoomLayout layout = new MeetingRoomLayout();
        layout.setRoomId(roomId);
        layout.setLayoutCode(fields.layoutCode);
        layout.setLayoutName(fields.layoutName);
        layout.setLayoutType(fields.layoutType);
        layout.setSeatCount(fields.seatCount);
        layout.setLayoutConfig(fields.layoutConfig);
        layout.setIsDefault(fields.isDefault);
        layout.setStatus(MeetingRoomConstants.STATUS_ACTIVE);
        return String.valueOf(txService.create(layout, room, operator, key, fingerprint));
    }

    @Override
    public void update(MeetingRoomLayoutUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        Long layoutId = ValueFormats.requireId(request.getId(), "布局ID");
        if (request.getRoomId() != null) {
            ValueFormats.requireId(request.getRoomId(), "会议室ID");
        }
        LayoutFields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_UPDATE,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(layoutId),
                MeetingRoomSupport.str(request.getRoomId()), fields.layoutCode, fields.layoutName,
                fields.layoutType, MeetingRoomSupport.str(fields.seatCount),
                MeetingRoomSupport.str(fields.layoutConfig), MeetingRoomSupport.str(fields.isDefault)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomLayout current = layoutMapper.selectById(layoutId);
        if (current == null) {
            throw new ServiceException("会议室布局不存在或无权访问");
        }
        MeetingRoom room = roomMapper.selectById(current.getRoomId());
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室布局不存在或无权访问");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        if (request.getRoomId() != null && !request.getRoomId().equals(current.getRoomId())) {
            throw new ServiceException("会议室布局不允许跨会议室调整");
        }
        requireCodeUnique(current.getRoomId(), fields.layoutCode, layoutId);
        MeetingRoomLayout patch = new MeetingRoomLayout();
        patch.setLayoutCode(fields.layoutCode);
        patch.setLayoutName(fields.layoutName);
        patch.setLayoutType(fields.layoutType);
        patch.setSeatCount(fields.seatCount);
        patch.setLayoutConfig(fields.layoutConfig);
        patch.setIsDefault(fields.isDefault);
        txService.update(current, patch, room, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, MeetingRoomConfigStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long layoutId = ValueFormats.requireId(id, "布局ID");
        String target = MeetingRoomSupport.normalizeRequired(
                MeetingRoomSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                MeetingRoomConstants.CONFIG_STATUSES, "目标状态");
        String reason = ValueFormats.trimToNull(
                MeetingRoomSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                MeetingRoomConstants.REMARK_MAX_LEN, "变更原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_STATUS,
                MeetingRoomSupport.str(resolvedCompanyId), MeetingRoomSupport.str(layoutId), target,
                MeetingRoomSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomLayout current = layoutMapper.selectById(layoutId);
        if (current == null) {
            throw new ServiceException("会议室布局不存在或无权访问");
        }
        MeetingRoom room = roomMapper.selectById(current.getRoomId());
        if (room == null || !resolvedCompanyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室布局不存在或无权访问");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        if (!MeetingRoomConstants.CONFIG_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("会议室布局当前状态异常");
        }
        if (target.equals(current.getStatus())) {
            throw new ServiceException("会议室布局状态不能从 " + current.getStatus() + " 变更为 " + target);
        }
        txService.transition(current, target, reason, room, operator, key, fingerprint);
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

    private void requireCodeUnique(Long roomId, String layoutCode, Long excludeId) {
        Long count = layoutMapper.selectCount(Wrappers.<MeetingRoomLayout>lambdaQuery()
                .eq(MeetingRoomLayout::getRoomId, roomId)
                .eq(MeetingRoomLayout::getLayoutCode, layoutCode)
                .ne(excludeId != null, MeetingRoomLayout::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("布局编码已存在");
        }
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

    private static LayoutFields normalizeFields(MeetingRoomLayoutUpsertRequest request) {
        LayoutFields fields = new LayoutFields();
        fields.layoutCode = ValueFormats.requireText(request.getLayoutCode(), "布局编码",
                MeetingRoomConstants.CODE_MAX_LEN);
        fields.layoutName = ValueFormats.requireText(request.getLayoutName(), "布局名称",
                MeetingRoomConstants.LAYOUT_NAME_MAX_LEN);
        fields.layoutType = MeetingRoomSupport.normalizeRequired(request.getLayoutType(),
                MeetingRoomConstants.LAYOUT_TYPES, "布局类型");
        if (request.getSeatCount() == null) {
            throw new ServiceException("座位数不能为空");
        }
        if (request.getSeatCount() < 0) {
            throw new ServiceException("座位数不能小于 0");
        }
        fields.seatCount = request.getSeatCount();
        fields.layoutConfig = MeetingRoomSupport.normalizeJsonOrNull(request.getLayoutConfig(), "布局配置");
        fields.isDefault = MeetingRoomSupport.flag(request.getIsDefault(), 0, "是否默认布局");
        return fields;
    }

    private MeetingRoomLayoutVO toVO(MeetingRoomLayout layout) {
        MeetingRoomLayoutVO vo = new MeetingRoomLayoutVO();
        vo.setId(ValueFormats.id(layout.getId()));
        vo.setRoomId(ValueFormats.id(layout.getRoomId()));
        vo.setLayoutCode(layout.getLayoutCode());
        vo.setLayoutName(layout.getLayoutName());
        vo.setLayoutType(layout.getLayoutType());
        vo.setSeatCount(layout.getSeatCount());
        vo.setLayoutConfig(layout.getLayoutConfig());
        vo.setIsDefault(layout.getIsDefault());
        vo.setStatus(layout.getStatus());
        vo.setCreatedAt(ValueFormats.dateTime(layout.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(layout.getUpdatedAt()));
        return vo;
    }

    private static final class LayoutFields {
        private String layoutCode;
        private String layoutName;
        private String layoutType;
        private Integer seatCount;
        private String layoutConfig;
        private Integer isDefault;
    }
}
