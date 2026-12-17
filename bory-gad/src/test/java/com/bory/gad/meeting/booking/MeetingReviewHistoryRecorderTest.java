package com.bory.gad.meeting.booking;

import com.bory.common.exception.ServiceException;
import com.bory.gad.meeting.booking.domain.MeetingReviewHistory;
import com.bory.gad.meeting.booking.mapper.MeetingReviewHistoryMapper;
import com.bory.gad.meeting.booking.service.impl.MeetingReviewHistoryRecorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 审核历史追加器守卫：审核序号按（公司+业务类型+业务ID）已有计数 +1、
 * 业务类型/结果枚举与操作人/附件ID/意见长度校验、审核时间缺省取当前时间。
 */
class MeetingReviewHistoryRecorderTest extends MeetingBookingGuardTestBase {

    private MeetingReviewHistoryMapper mapper;

    private MeetingReviewHistoryRecorder recorder;

    private final LocalDateTime reviewedAt = LocalDateTime.of(2026, 12, 24, 10, 30);

    @BeforeEach
    void setUp() {
        mapper = mock(MeetingReviewHistoryMapper.class);
        recorder = new MeetingReviewHistoryRecorder(mapper);
    }

    @Test
    void append_incrementsSequenceFromExistingCount() {
        when(mapper.selectCount(any())).thenReturn(2L);

        MeetingReviewHistory history = recorder.append(1L, "BOOKING", 9L, "APPROVED", operator,
                "  同意  ", 50L, reviewedAt);

        assertEquals(1L, history.getCompanyId());
        assertEquals("BOOKING", history.getBusinessType());
        assertEquals(9L, history.getBusinessId());
        assertEquals(3, history.getReviewSequence());
        assertEquals("APPROVED", history.getReviewResult());
        assertEquals(2L, history.getReviewerId());
        assertEquals("同意", history.getReviewComment());
        assertEquals(reviewedAt, history.getReviewedAt());
        assertEquals(50L, history.getAttachmentRelationId());
        assertNotNull(history.getCreatedAt());
        verify(mapper).insert(history);
    }

    @Test
    void append_startsAtOneWhenNoHistoryAndDefaultsReviewedAt() {
        when(mapper.selectCount(any())).thenReturn(null);
        LocalDateTime before = LocalDateTime.now();

        MeetingReviewHistory history = recorder.append(1L, "APPLICATION", 30L, "RETURNED", operator,
                null, null, null);

        assertEquals(1, history.getReviewSequence());
        assertEquals("RETURNED", history.getReviewResult());
        assertNull(history.getReviewComment());
        assertNull(history.getAttachmentRelationId());
        assertNotNull(history.getReviewedAt());
        assertTrue(!history.getReviewedAt().isBefore(before));
        verify(mapper).insert(history);
    }

    @Test
    void append_acceptsAllThreeBusinessTypesAndResults() {
        when(mapper.selectCount(any())).thenReturn(0L);
        ArgumentCaptor<MeetingReviewHistory> captor = ArgumentCaptor.forClass(MeetingReviewHistory.class);

        recorder.append(1L, "APPLICATION", 30L, "APPROVED", operator, null, null, reviewedAt);
        recorder.append(1L, "ARRANGEMENT", 70L, "REJECTED", operator, null, null, reviewedAt);

        verify(mapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        assertEquals("APPLICATION", captor.getAllValues().get(0).getBusinessType());
        assertEquals("ARRANGEMENT", captor.getAllValues().get(1).getBusinessType());
        assertEquals(1, captor.getAllValues().get(0).getReviewSequence());
        assertEquals(1, captor.getAllValues().get(1).getReviewSequence());
    }

    @Test
    void append_rejectsInvalidInputs() {
        assertTrue(assertThrows(ServiceException.class,
                () -> recorder.append(null, "BOOKING", 9L, "APPROVED", operator, null, null, reviewedAt))
                .getMessage().contains("缺少公司ID"));

        assertTrue(assertThrows(ServiceException.class,
                () -> recorder.append(1L, "OTHER", 9L, "APPROVED", operator, null, null, reviewedAt))
                .getMessage().contains("审核业务类型不正确：OTHER"));

        assertTrue(assertThrows(ServiceException.class,
                () -> recorder.append(1L, "BOOKING", null, "APPROVED", operator, null, null, reviewedAt))
                .getMessage().contains("审核业务ID不能为空"));

        assertTrue(assertThrows(ServiceException.class,
                () -> recorder.append(1L, "BOOKING", 9L, "OK", operator, null, null, reviewedAt))
                .getMessage().contains("审核结果不正确：OK"));

        assertTrue(assertThrows(ServiceException.class,
                () -> recorder.append(1L, "BOOKING", 9L, "APPROVED", null, null, null, reviewedAt))
                .getMessage().contains("无法获取当前审核人，拒绝写入"));

        assertTrue(assertThrows(ServiceException.class,
                () -> recorder.append(1L, "BOOKING", 9L, "APPROVED", operator, null, 0L, reviewedAt))
                .getMessage().contains("审核附件关系ID格式不正确"));

        assertTrue(assertThrows(ServiceException.class,
                () -> recorder.append(1L, "BOOKING", 9L, "APPROVED", operator, "x".repeat(1001), null, reviewedAt))
                .getMessage().contains("审核意见超长，最多 1000 字符"));

        verify(mapper, never()).insert(any(MeetingReviewHistory.class));
    }
}
