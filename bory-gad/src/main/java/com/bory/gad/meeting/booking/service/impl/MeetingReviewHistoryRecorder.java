package com.bory.gad.meeting.booking.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingReviewHistory;
import com.bory.gad.meeting.booking.mapper.MeetingReviewHistoryMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 会议人工审核历史追加器：在审核/确认/驳回动作的同一事务内追加一条审核历史，
 * 审核序号按（公司 + 业务类型 + 业务ID）递增（主表 CAS 已串行化同一业务的审核）。
 */
@Component
public class MeetingReviewHistoryRecorder {

    private final MeetingReviewHistoryMapper reviewHistoryMapper;

    public MeetingReviewHistoryRecorder(MeetingReviewHistoryMapper reviewHistoryMapper) {
        this.reviewHistoryMapper = reviewHistoryMapper;
    }

    public MeetingReviewHistory append(Long companyId, String businessType, Long businessId,
                                       String reviewResult, OperatorContext operator,
                                       String reviewComment, Long attachmentRelationId,
                                       LocalDateTime reviewedAt) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        if (!MeetingBookingConstants.REVIEW_BUSINESS_TYPES.contains(businessType)) {
            throw new ServiceException("审核业务类型不正确：" + businessType);
        }
        if (businessId == null || businessId <= 0L) {
            throw new ServiceException("审核业务ID不能为空");
        }
        if (!MeetingBookingConstants.REVIEW_RESULTS.contains(reviewResult)) {
            throw new ServiceException("审核结果不正确：" + reviewResult);
        }
        if (operator == null || operator.getOperatorId() == null || operator.getOperatorId() <= 0L) {
            throw new ServiceException("无法获取当前审核人，拒绝写入");
        }
        if (attachmentRelationId != null && attachmentRelationId <= 0L) {
            throw new ServiceException("审核附件关系ID格式不正确");
        }
        String comment = ValueFormats.trimToNull(reviewComment,
                MeetingBookingConstants.REVIEW_COMMENT_MAX_LEN, "审核意见");
        Long count = reviewHistoryMapper.selectCount(Wrappers.<MeetingReviewHistory>lambdaQuery()
                .eq(MeetingReviewHistory::getCompanyId, companyId)
                .eq(MeetingReviewHistory::getBusinessType, businessType)
                .eq(MeetingReviewHistory::getBusinessId, businessId));
        int sequence = count == null ? 1 : count.intValue() + 1;
        LocalDateTime now = LocalDateTime.now();
        MeetingReviewHistory history = new MeetingReviewHistory();
        history.setCompanyId(companyId);
        history.setBusinessType(businessType);
        history.setBusinessId(businessId);
        history.setReviewSequence(sequence);
        history.setReviewResult(reviewResult);
        history.setReviewerId(operator.getOperatorId());
        history.setReviewComment(comment);
        history.setReviewedAt(reviewedAt == null ? now : reviewedAt);
        history.setAttachmentRelationId(attachmentRelationId);
        history.setCreatedAt(now);
        reviewHistoryMapper.insert(history);
        return history;
    }
}
