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
import com.bory.gad.meeting.room.domain.MeetingRoomCategory;
import com.bory.gad.meeting.room.domain.MeetingRoomCategoryRel;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryRelQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryRelRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomCategoryMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomCategoryRelMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.service.IMeetingRoomCategoryRelService;
import com.bory.gad.meeting.room.vo.MeetingRoomCategoryRelVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 会议室分类关联编排（gad_meeting_room_category_rel）。
 *
 * <p>关联表无 company_id 列，读写均先按请求公司校验所属会议室归属；分类可为同公司分类或集团级分类。
 */
@Service
public class MeetingRoomCategoryRelServiceImpl implements IMeetingRoomCategoryRelService {

    private static final String BIZ = MeetingRoomCategoryRelTxService.BIZ;

    private final MeetingRoomCategoryRelTxService txService;

    private final MeetingRoomCategoryRelMapper relMapper;

    private final MeetingRoomCategoryMapper categoryMapper;

    private final MeetingRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingRoomCategoryRelServiceImpl(MeetingRoomCategoryRelTxService txService,
                                             MeetingRoomCategoryRelMapper relMapper,
                                             MeetingRoomCategoryMapper categoryMapper,
                                             MeetingRoomMapper roomMapper,
                                             IdempotencyGuard idempotencyGuard,
                                             CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.relMapper = relMapper;
        this.categoryMapper = categoryMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<MeetingRoomCategoryRelVO> page(MeetingRoomCategoryRelQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingRoomSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingRoomCategoryRel> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingRoomCategoryRel>lambdaQuery()
                .eq(query.getCategoryId() != null, MeetingRoomCategoryRel::getCategoryId, query.getCategoryId())
                .orderByDesc(MeetingRoomCategoryRel::getCreatedAt)
                .orderByDesc(MeetingRoomCategoryRel::getId);
        if (query.getRoomId() != null) {
            requireRoom(companyId, query.getRoomId(), false);
            wrapper.eq(MeetingRoomCategoryRel::getRoomId, query.getRoomId());
        } else {
            List<Long> roomIds = companyRoomIds(companyId);
            if (roomIds.isEmpty()) {
                return new Page<>(pageNum, pageSize, 0);
            }
            wrapper.in(MeetingRoomCategoryRel::getRoomId, roomIds);
        }
        IPage<MeetingRoomCategoryRel> source = relMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingRoomCategoryRelVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public String bind(MeetingRoomCategoryRelRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        Long roomId = ValueFormats.requireId(request.getRoomId(), "会议室ID");
        Long categoryId = ValueFormats.requireId(request.getCategoryId(), "分类ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_BIND,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(roomId),
                MeetingRoomSupport.str(categoryId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingRoom room = requireRoom(companyId, roomId, true);
        MeetingRoomCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("会议室分类不存在或无权访问");
        }
        if (category.getCompanyId() != null && !category.getCompanyId().equals(companyId)) {
            throw new ServiceException("会议室分类不存在或无权访问");
        }
        if (MeetingRoomConstants.STATUS_DISABLED.equals(category.getStatus())) {
            throw new ServiceException("会议室分类已停用，不允许绑定");
        }
        Long existing = relMapper.selectCount(Wrappers.<MeetingRoomCategoryRel>lambdaQuery()
                .eq(MeetingRoomCategoryRel::getRoomId, roomId)
                .eq(MeetingRoomCategoryRel::getCategoryId, categoryId));
        if (existing != null && existing > 0L) {
            throw new ServiceException("会议室分类关联已存在");
        }
        MeetingRoomCategoryRel rel = new MeetingRoomCategoryRel();
        rel.setRoomId(roomId);
        rel.setCategoryId(categoryId);
        return String.valueOf(txService.bind(rel, room, operator, key, fingerprint));
    }

    @Override
    public void unbind(Long companyId, Long roomId, Long categoryId, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long resolvedRoomId = ValueFormats.requireId(roomId, "会议室ID");
        Long resolvedCategoryId = ValueFormats.requireId(categoryId, "分类ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_UNBIND,
                MeetingRoomSupport.str(resolvedCompanyId), MeetingRoomSupport.str(resolvedRoomId),
                MeetingRoomSupport.str(resolvedCategoryId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoom room = requireRoom(resolvedCompanyId, resolvedRoomId, true);
        MeetingRoomCategoryRel rel = relMapper.selectOne(Wrappers.<MeetingRoomCategoryRel>lambdaQuery()
                .eq(MeetingRoomCategoryRel::getRoomId, resolvedRoomId)
                .eq(MeetingRoomCategoryRel::getCategoryId, resolvedCategoryId)
                .last("LIMIT 1"));
        if (rel == null) {
            throw new ServiceException("会议室分类关联不存在");
        }
        txService.unbind(rel, room, operator, key, fingerprint);
    }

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

    private MeetingRoomCategoryRelVO toVO(MeetingRoomCategoryRel rel) {
        MeetingRoomCategoryRelVO vo = new MeetingRoomCategoryRelVO();
        vo.setId(ValueFormats.id(rel.getId()));
        vo.setRoomId(ValueFormats.id(rel.getRoomId()));
        vo.setCategoryId(ValueFormats.id(rel.getCategoryId()));
        vo.setCreatedAt(ValueFormats.dateTime(rel.getCreatedAt()));
        return vo;
    }
}
