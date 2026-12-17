package com.bory.gad.meeting.booking;

import com.bory.common.exception.ServiceException;
import com.bory.gad.meeting.booking.domain.MeetingReviewHistory;
import com.bory.gad.meeting.booking.dto.MeetingReviewHistoryQuery;
import com.bory.gad.meeting.booking.mapper.MeetingReviewHistoryMapper;
import com.bory.gad.meeting.booking.service.impl.MeetingReviewHistoryServiceImpl;
import com.bory.gad.meeting.booking.vo.MeetingReviewHistoryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 审核历史只读查询守卫：公司隔离、业务类型枚举、按业务ID查询必须指定业务类型、
 * 排序与出参字符串化映射。
 */
class MeetingReviewHistoryServiceImplGuardTest extends MeetingBookingGuardTestBase {

    private MeetingReviewHistoryMapper mapper;

    private MeetingReviewHistoryServiceImpl service;

    @BeforeEach
    void setUp() {
        mapper = mock(MeetingReviewHistoryMapper.class);
        service = new MeetingReviewHistoryServiceImpl(mapper);
    }

    private MeetingReviewHistory history() {
        MeetingReviewHistory history = new MeetingReviewHistory();
        history.setId(100L);
        history.setCompanyId(1L);
        history.setBusinessType("BOOKING");
        history.setBusinessId(9L);
        history.setReviewSequence(2);
        history.setReviewResult("APPROVED");
        history.setReviewerId(3L);
        history.setReviewComment("同意");
        history.setReviewedAt(LocalDateTime.of(2026, 12, 24, 10, 30));
        history.setAttachmentRelationId(50L);
        history.setCreatedAt(LocalDateTime.of(2026, 12, 24, 10, 31));
        return history;
    }

    @Test
    void list_mapsRowsToVOStrings() {
        when(mapper.selectList(any())).thenReturn(List.of(history()));
        MeetingReviewHistoryQuery query = new MeetingReviewHistoryQuery();
        query.setCompanyId(1L);
        query.setBusinessType("booking");
        query.setBusinessId(9L);

        List<MeetingReviewHistoryVO> result = service.list(query);

        assertEquals(1, result.size());
        MeetingReviewHistoryVO vo = result.get(0);
        assertEquals("100", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("BOOKING", vo.getBusinessType());
        assertEquals("9", vo.getBusinessId());
        assertEquals(2, vo.getReviewSequence());
        assertEquals("APPROVED", vo.getReviewResult());
        assertEquals("3", vo.getReviewerId());
        assertEquals("同意", vo.getReviewComment());
        assertEquals("2026-12-24 10:30:00", vo.getReviewedAt());
        assertEquals("50", vo.getAttachmentRelationId());
        assertEquals("2026-12-24 10:31:00", vo.getCreatedAt());
        verify(mapper).selectList(any());
    }

    @Test
    void list_nullRowsReturnEmptyList() {
        when(mapper.selectList(any())).thenReturn(null);
        MeetingReviewHistoryQuery query = new MeetingReviewHistoryQuery();
        query.setCompanyId(1L);
        List<MeetingReviewHistoryVO> result = service.list(query);
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void list_validatesCompanyTypeAndBusinessIdPairing() {
        assertTrue(assertThrows(ServiceException.class, () -> service.list(null))
                .getMessage().contains("查询条件不能为空"));

        MeetingReviewHistoryQuery noCompany = new MeetingReviewHistoryQuery();
        assertTrue(assertThrows(ServiceException.class, () -> service.list(noCompany))
                .getMessage().contains("缺少公司ID"));

        MeetingReviewHistoryQuery badType = new MeetingReviewHistoryQuery();
        badType.setCompanyId(1L);
        badType.setBusinessType("OTHER");
        assertTrue(assertThrows(ServiceException.class, () -> service.list(badType))
                .getMessage().contains("审核业务类型不正确：OTHER"));

        MeetingReviewHistoryQuery onlyId = new MeetingReviewHistoryQuery();
        onlyId.setCompanyId(1L);
        onlyId.setBusinessId(9L);
        assertTrue(assertThrows(ServiceException.class, () -> service.list(onlyId))
                .getMessage().contains("按业务ID查询审核历史时必须指定业务类型"));

        MeetingReviewHistoryQuery badId = new MeetingReviewHistoryQuery();
        badId.setCompanyId(1L);
        badId.setBusinessType("BOOKING");
        badId.setBusinessId(0L);
        assertTrue(assertThrows(ServiceException.class, () -> service.list(badId))
                .getMessage().contains("审核业务ID不能为空"));
    }
}
