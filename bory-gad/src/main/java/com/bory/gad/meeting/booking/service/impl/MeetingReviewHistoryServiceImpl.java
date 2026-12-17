package com.bory.gad.meeting.booking.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingReviewHistory;
import com.bory.gad.meeting.booking.dto.MeetingReviewHistoryQuery;
import com.bory.gad.meeting.booking.mapper.MeetingReviewHistoryMapper;
import com.bory.gad.meeting.booking.service.IMeetingReviewHistoryService;
import com.bory.gad.meeting.booking.vo.MeetingReviewHistoryVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 会议人工审核历史只读查询（gad_meeting_review_history）。
 */
@Service
public class MeetingReviewHistoryServiceImpl implements IMeetingReviewHistoryService {

    private final MeetingReviewHistoryMapper reviewHistoryMapper;

    public MeetingReviewHistoryServiceImpl(MeetingReviewHistoryMapper reviewHistoryMapper) {
        this.reviewHistoryMapper = reviewHistoryMapper;
    }

    @Override
    public List<MeetingReviewHistoryVO> list(MeetingReviewHistoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingBookingSupport.requireCompany(query.getCompanyId());
        if (operator == null) {
            throw new ServiceException("无法获取当前操作人，拒绝访问");
        }
        String businessType = MeetingBookingSupport.upperOrNull(query.getBusinessType());
        if (businessType != null
                && !MeetingBookingConstants.REVIEW_BUSINESS_TYPES.contains(businessType)) {
            throw new ServiceException("审核业务类型不正确：" + businessType);
        }
        Long businessId = query.getBusinessId() == null ? null
                : ValueFormats.requireId(query.getBusinessId(), "审核业务ID");
        if (businessId != null && businessType == null) {
            throw new ServiceException("按业务ID查询审核历史时必须指定业务类型");
        }
        List<MeetingReviewHistory> rows = reviewHistoryMapper.selectList(
                Wrappers.<MeetingReviewHistory>lambdaQuery()
                        .eq(MeetingReviewHistory::getCompanyId, companyId)
                        .eq(businessType != null, MeetingReviewHistory::getBusinessType, businessType)
                        .eq(businessId != null, MeetingReviewHistory::getBusinessId, businessId)
                        .orderByAsc(MeetingReviewHistory::getBusinessType)
                        .orderByAsc(MeetingReviewHistory::getBusinessId)
                        .orderByAsc(MeetingReviewHistory::getReviewSequence)
                        .orderByAsc(MeetingReviewHistory::getReviewedAt)
                        .orderByAsc(MeetingReviewHistory::getId));
        if (rows == null) {
            return new ArrayList<>();
        }
        return rows.stream().map(this::toVO).collect(Collectors.toList());
    }

    private MeetingReviewHistoryVO toVO(MeetingReviewHistory history) {
        MeetingReviewHistoryVO vo = new MeetingReviewHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setCompanyId(ValueFormats.id(history.getCompanyId()));
        vo.setBusinessType(history.getBusinessType());
        vo.setBusinessId(ValueFormats.id(history.getBusinessId()));
        vo.setReviewSequence(history.getReviewSequence());
        vo.setReviewResult(history.getReviewResult());
        vo.setReviewerId(ValueFormats.id(history.getReviewerId()));
        vo.setReviewComment(history.getReviewComment());
        vo.setReviewedAt(ValueFormats.dateTime(history.getReviewedAt()));
        vo.setAttachmentRelationId(ValueFormats.id(history.getAttachmentRelationId()));
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }
}
